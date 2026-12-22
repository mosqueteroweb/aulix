package com.seguimiento.clases.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.seguimiento.clases.MainActivity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Calendar

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "aulix_alarm_prefs"
        private const val KEY_IS_ACTIVE = "key_is_alarm_active"
        private const val KEY_TRIGGER_MILLIS = "key_trigger_millis"
        private const val KEY_HOUR = "key_alarm_hour"
        private const val KEY_MINUTE = "key_alarm_minute"

        const val ACTION_TRIGGER_ALARM = "com.seguimiento.clases.ACTION_TRIGGER_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.seguimiento.clases.ACTION_SNOOZE_ALARM"
        const val ACTION_CANCEL_ALARM = "com.seguimiento.clases.ACTION_CANCEL_ALARM"

        const val REQUEST_CODE_ALARM = 1001
        const val REQUEST_CODE_SHOW = 1002
        const val REQUEST_CODE_SNOOZE = 1003
        const val REQUEST_CODE_CANCEL = 1004
        const val REQUEST_CODE_FULL_SCREEN = 1005

        /**
         * Calcula el epoch timestamp para la próxima ocurrencia de una hora y minuto dados.
         * Si la hora ya pasó hoy, se programa para mañana.
         */
        fun calculateNextTriggerMillis(hour: Int, minute: Int, nowMillis: Long = System.currentTimeMillis()): Long {
            val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val target = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (target.timeInMillis <= now.timeInMillis) {
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
            return target.timeInMillis
        }

        /**
         * Indica si una alarma guardada debe volver a programarse (p. ej. tras reiniciar el móvil):
         * solo si estaba activa y su hora de disparo aún no ha pasado.
         */
        fun shouldRestoreAlarm(isActive: Boolean, triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
            return isActive && triggerMillis > nowMillis
        }

        /**
         * Formatea el tiempo restante de forma legible en español.
         */
        fun formatRemainingTime(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            val diffMillis = triggerMillis - nowMillis
            if (diffMillis <= 0) return "Sonará en unos instantes"

            val diffMinutes = (diffMillis / (1000 * 60)).toInt()
            val hours = diffMinutes / 60
            val minutes = diffMinutes % 60

            val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
            val targetHour = String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))

            // Comparar días en el calendario local (no en UTC) para decidir entre «hoy» y «mañana»
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val isSameDay = cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
            val dayPrefix = if (isSameDay) "hoy " else "mañana "

            return when {
                hours == 0 && minutes == 0 -> "Sonará en menos de 1 minuto"
                hours == 0 -> "Sonará en $minutes min (${dayPrefix}a las $targetHour)"
                minutes == 0 -> "Sonará en $hours h (${dayPrefix}a las $targetHour)"
                else -> "Sonará en $hours h y $minutes min (${dayPrefix}a las $targetHour)"
            }
        }
    }

    /**
     * Programa una alarma a una hora y minuto determinados.
     */
    fun scheduleAlarm(hour: Int, minute: Int): Long {
        val triggerMillis = calculateNextTriggerMillis(hour, minute)
        setAlarmExact(triggerMillis)
        saveState(isActive = true, triggerMillis = triggerMillis, hour = hour, minute = minute)
        return triggerMillis
    }

    /**
     * Pospone la alarma activa durante los minutos especificados (por defecto 5 minutos).
     */
    fun snoozeAlarm(minutes: Int = 5): Long {
        val triggerMillis = System.currentTimeMillis() + (minutes * 60 * 1000L)
        val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        setAlarmExact(triggerMillis)
        saveState(isActive = true, triggerMillis = triggerMillis, hour = hour, minute = minute)
        return triggerMillis
    }

    /**
     * Cancela cualquier alarma programada en el sistema y limpia el estado persistido.
     */
    fun cancelAlarm() {
        val pendingIntent = createAlarmPendingIntent()
        alarmManager.cancel(pendingIntent)
        saveState(isActive = false, triggerMillis = 0L, hour = getSavedHour(), minute = getSavedMinute())
    }

    /**
     * Vuelve a registrar en el sistema la alarma guardada. Android borra las alarmas al reiniciar,
     * así que se invoca desde [BootReceiver]. Si la hora ya pasó con el móvil apagado, se desactiva.
     */
    fun restoreScheduledAlarm() {
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        if (!isActive) return

        val triggerMillis = getTriggerMillis()
        if (shouldRestoreAlarm(isActive, triggerMillis)) {
            setAlarmExact(triggerMillis)
        } else {
            saveState(isActive = false, triggerMillis = 0L, hour = getSavedHour(), minute = getSavedMinute())
        }
    }

    /**
     * Aplica la configuración de alarma de una copia de seguridad: guarda la hora elegida y,
     * si la alarma estaba activa y su hora aún no ha pasado, la vuelve a programar.
     */
    fun restoreSettings(hour: Int, minute: Int, isActive: Boolean, triggerMillis: Long) {
        if (shouldRestoreAlarm(isActive, triggerMillis)) {
            setAlarmExact(triggerMillis)
            saveState(isActive = true, triggerMillis = triggerMillis, hour = hour, minute = minute)
        } else {
            alarmManager.cancel(createAlarmPendingIntent())
            saveState(isActive = false, triggerMillis = 0L, hour = hour, minute = minute)
        }
    }

    /**
     * Se invoca cuando la alarma expiró automáticamente (por ejemplo tras 1 minuto sin respuesta).
     */
    fun onAlarmAutoExpired() {
        saveState(isActive = false, triggerMillis = 0L, hour = getSavedHour(), minute = getSavedMinute())
    }

    private fun setAlarmExact(triggerMillis: Long) {
        val pendingIntent = createAlarmPendingIntent()

        val showIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_SHOW,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerMillis, showPendingIntent)
        alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
    }

    private fun createAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun saveState(isActive: Boolean, triggerMillis: Long, hour: Int, minute: Int) {
        prefs.edit()
            .putBoolean(KEY_IS_ACTIVE, isActive)
            .putLong(KEY_TRIGGER_MILLIS, triggerMillis)
            .putInt(KEY_HOUR, hour)
            .putInt(KEY_MINUTE, minute)
            .apply()
    }

    fun isAlarmActive(): Boolean {
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        val triggerMillis = prefs.getLong(KEY_TRIGGER_MILLIS, 0L)
        // Si el tiempo ya pasó hace más de 2 minutos y no se pospuso, limpiar estado
        if (isActive && triggerMillis > 0 && triggerMillis < (System.currentTimeMillis() - 120_000L)) {
            saveState(isActive = false, triggerMillis = 0L, hour = getSavedHour(), minute = getSavedMinute())
            return false
        }
        return isActive
    }

    fun isAlarmActiveFlow(): Flow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_IS_ACTIVE || key == KEY_TRIGGER_MILLIS) {
                trySend(isAlarmActive())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(isAlarmActive())
        awaitClose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun getTriggerMillis(): Long = prefs.getLong(KEY_TRIGGER_MILLIS, 0L)

    fun getSavedHour(): Int {
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return prefs.getInt(KEY_HOUR, currentHour)
    }

    fun getSavedMinute(): Int {
        val currentMinute = Calendar.getInstance().get(Calendar.MINUTE)
        return prefs.getInt(KEY_MINUTE, currentMinute)
    }
}
