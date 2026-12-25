package com.seguimiento.clases.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.seguimiento.clases.data.local.dao.SessionWithSubjectInfo
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.data.local.entity.IdeaEntity
import com.seguimiento.clases.data.repository.ClassRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SessionCardUiState(
    val session: SessionWithSubjectInfo,
    val currentLogContent: String = "",
    val recentPriorLogs: List<ClassLogEntity> = emptyList(),
    val pendingIdeas: List<IdeaEntity> = emptyList(),
    val isExpandedPriorLogs: Boolean = false,
    val isCompleted: Boolean = false
)

data class TodayUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val dayOfWeek: Int = 1,
    val isToday: Boolean = true,
    val dayName: String = "",
    val dateSubtitle: String = "",
    val formattedDate: String = "",
    val sessions: List<SessionCardUiState> = emptyList(),
    val isLoading: Boolean = true,
    val activeBottomSheetSubjectId: Long? = null, // Para el BottomSheet de ideas
    val pinnedNote: String = "",
    // false cuando aún no hay ningún módulo (instalación nueva): hay que configurar el curso
    val hasSubjects: Boolean = true
)

private data class DayData(
    val date: LocalDate,
    val dbSessions: List<SessionDbData>,
    val expandedIds: Set<Long>,
    val hasSubjects: Boolean
)

private data class SessionDbData(
    val session: SessionWithSubjectInfo,
    val savedLog: ClassLogEntity?,
    val recentPriorLogs: List<ClassLogEntity>,
    val pendingIdeas: List<IdeaEntity>
)

class TodayViewModel(
    private val repository: ClassRepository
) : ViewModel() {

    // Día lectivo que corresponde a «hoy»; se recalcula al cruzar la medianoche
    private val _schoolToday = MutableStateFlow(adjustToWeekday(LocalDate.now()))

    private val _selectedDate = MutableStateFlow(_schoolToday.value)
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _activeBottomSheetSubjectId = MutableStateFlow<Long?>(null)
    val activeBottomSheetSubjectId: StateFlow<Long?> = _activeBottomSheetSubjectId.asStateFlow()

    // Map para controlar expansión de las 3 últimas notas por subjectId
    private val _expandedSubjectIds = MutableStateFlow<Set<Long>>(emptySet())

    // Mapa temporal de textos editados para debouncing
    private val _draftLogs = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val saveDebounceJobs = mutableMapOf<Long, Job>()

    private val spanishLocale = Locale.forLanguageTag("es-ES")

    // Flujo de datos persistentes (sesiones, logs guardados, logs previos e ideas)
    // Solo reacciona a cambios de fecha seleccionada o cambios en la base de datos Room,
    // NUNCA se reinicia ni re-consulta Room al escribir en las cajas de texto.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val _dbDataFlow: Flow<List<SessionDbData>> = _selectedDate.flatMapLatest { date ->
        val dayOfWeek = date.dayOfWeek.value
        val dateString = date.toString()
        repository.getSessionsForDay(dayOfWeek).flatMapLatest { daySessions ->
            // Un módulo archivado conserva sus horas (vuelven al desarchivarlo), pero no se imparte
            val sessionsList = daySessions.filterNot { it.subject.isArchived }
            if (sessionsList.isEmpty()) {
                flowOf(emptyList())
            } else {
                val sessionFlows = sessionsList.map { sessionInfo ->
                    val subjectId = sessionInfo.subject.id
                    combine(
                        repository.getLogForSubjectAndDate(subjectId, dateString),
                        repository.getRecentLogsPriorToDate(subjectId, dateString, limit = 3),
                        repository.getPendingIdeasForSubject(subjectId)
                    ) { currentLog, priorLogs, pendingIdeas ->
                        SessionDbData(
                            session = sessionInfo,
                            savedLog = currentLog,
                            recentPriorLogs = priorLogs,
                            pendingIdeas = pendingIdeas
                        )
                    }
                }
                combine(sessionFlows) { it.toList() }
            }
        }
    }

    val pinnedNote: StateFlow<String> = repository.getPinnedNote()

    fun onUpdatePinnedNote(newNote: String) {
        repository.savePinnedNote(newNote)
    }

    val uiState: StateFlow<TodayUiState> = combine(
        combine(
            _selectedDate,
            _dbDataFlow,
            _expandedSubjectIds,
            repository.getAllSubjects().map { it.isNotEmpty() }
        ) { date, dbSessions, expandedIds, hasSubjects ->
            DayData(date, dbSessions, expandedIds, hasSubjects)
        },
        _draftLogs,
        _activeBottomSheetSubjectId,
        repository.getPinnedNote(),
        _schoolToday
    ) { (date, dbSessions, expandedIds, hasSubjects), drafts, bottomSheetId, pinnedNoteText, currentSchoolToday ->
        val dayOfWeek = date.dayOfWeek.value // 1 = Lunes, 5 = Viernes
        val isToday = date.isEqual(currentSchoolToday)

        val dayName = date.format(DateTimeFormatter.ofPattern("EEEE", spanishLocale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(spanishLocale) else it.toString() }
        val dateSubtitle = date.format(DateTimeFormatter.ofPattern("d 'de' MMMM", spanishLocale))
        val formattedDate = "$dayName, $dateSubtitle"

        val cardStates = dbSessions.map { dbItem ->
            val subjectId = dbItem.session.subject.id
            // Si hay un borrador activo escrito por el usuario en memoria, se usa de inmediato;
            // si no, se muestra el contenido guardado en Room.
            val text = drafts[subjectId] ?: dbItem.savedLog?.content ?: ""
            val isCompleted = dbItem.savedLog?.isCompleted ?: false
            SessionCardUiState(
                session = dbItem.session,
                currentLogContent = text,
                recentPriorLogs = dbItem.recentPriorLogs,
                pendingIdeas = dbItem.pendingIdeas,
                isExpandedPriorLogs = expandedIds.contains(subjectId),
                isCompleted = isCompleted
            )
        }.sortedWith(
            compareBy<SessionCardUiState> { it.isCompleted } // false primero, true al final
                .thenBy { it.session.session.orderIndex }
        )

        TodayUiState(
            selectedDate = date,
            dayOfWeek = dayOfWeek,
            isToday = isToday,
            dayName = dayName,
            dateSubtitle = dateSubtitle,
            formattedDate = formattedDate,
            sessions = cardStates,
            isLoading = false,
            activeBottomSheetSubjectId = bottomSheetId,
            pinnedNote = pinnedNoteText,
            hasSubjects = hasSubjects
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TodayUiState()
    )

    init {
        // Si los datos se sustituyen por completo (curso nuevo o copia restaurada), lo que hubiera
        // a medio guardar pertenece al curso anterior: se descarta y se vuelve a hoy
        viewModelScope.launch {
            repository.dataResets.drop(1).collect {
                saveDebounceJobs.values.forEach { job -> job.cancel() }
                saveDebounceJobs.clear()
                _draftLogs.value = emptyMap()
                _expandedSubjectIds.value = emptySet()
                _activeBottomSheetSubjectId.value = null
                val today = adjustToWeekday(LocalDate.now())
                _schoolToday.value = today
                _selectedDate.value = today
            }
        }
        // Con la app abierta en primer plano, actualizar «hoy» justo después de la medianoche
        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
                delay(Duration.between(now, nextMidnight).toMillis() + 1_000L)
                refreshToday()
            }
        }
    }

    /**
     * Recalcula el día lectivo actual (al volver a primer plano o tras la medianoche). Si el
     * usuario estaba viendo el «hoy» anterior, pasa al nuevo; si navegaba por otra fecha, se respeta.
     */
    fun refreshToday() {
        val previousToday = _schoolToday.value
        val newToday = adjustToWeekday(LocalDate.now())
        if (newToday == previousToday) return
        val newSelected = selectedDateAfterDayChange(_selectedDate.value, previousToday, newToday)
        if (newSelected != _selectedDate.value) {
            flushPendingDrafts()
            _selectedDate.value = newSelected
        }
        _schoolToday.value = newToday
    }

    private fun flushPendingDrafts() {
        val currentDateString = _selectedDate.value.toString()
        val draftsToSave = _draftLogs.value
        // Cancelar todos los jobs de debounce pendientes
        saveDebounceJobs.values.forEach { it.cancel() }
        saveDebounceJobs.clear()
        _draftLogs.value = emptyMap()

        if (draftsToSave.isNotEmpty()) {
            viewModelScope.launch(NonCancellable) {
                draftsToSave.forEach { (subjectId, content) ->
                    repository.saveClassLog(subjectId, currentDateString, content)
                }
            }
        }
    }

    /**
     * Guarda de inmediato los borradores que aún esperan al debounce, por ejemplo cuando la app
     * pasa a segundo plano y el sistema podría cerrarla antes de que venza el retardo.
     */
    fun savePendingDraftsNow() {
        val dateString = _selectedDate.value.toString()
        val draftsToSave = _draftLogs.value
        if (draftsToSave.isEmpty()) return
        draftsToSave.keys.forEach { subjectId -> saveDebounceJobs.remove(subjectId)?.cancel() }
        viewModelScope.launch(NonCancellable) {
            draftsToSave.forEach { (subjectId, content) ->
                saveLogToDb(subjectId, dateString, content)
            }
        }
    }

    override fun onCleared() {
        savePendingDraftsNow()
        super.onCleared()
    }

    fun onPreviousDay() {
        flushPendingDrafts()
        _selectedDate.update { current ->
            var prev = current.minusDays(1)
            while (prev.dayOfWeek == DayOfWeek.SATURDAY || prev.dayOfWeek == DayOfWeek.SUNDAY) {
                prev = prev.minusDays(1)
            }
            prev
        }
    }

    fun onNextDay() {
        flushPendingDrafts()
        _selectedDate.update { current ->
            var next = current.plusDays(1)
            while (next.dayOfWeek == DayOfWeek.SATURDAY || next.dayOfWeek == DayOfWeek.SUNDAY) {
                next = next.plusDays(1)
            }
            next
        }
    }

    fun onGoToToday() {
        flushPendingDrafts()
        val today = adjustToWeekday(LocalDate.now())
        _schoolToday.value = today
        _selectedDate.value = today
    }

    fun onSelectDate(dateString: String) {
        flushPendingDrafts()
        try {
            val parsed = LocalDate.parse(dateString)
            _selectedDate.value = parsed
        } catch (_: Exception) {}
    }

    fun toggleExpandPriorLogs(subjectId: Long) {
        _expandedSubjectIds.update { current ->
            if (current.contains(subjectId)) current - subjectId else current + subjectId
        }
    }

    fun onLogContentChanged(subjectId: Long, newText: String) {
        _draftLogs.update { current ->
            current + (subjectId to newText)
        }

        // Debounce de guardado automático (500 ms) asegurando la fecha de origen
        val targetDateString = _selectedDate.value.toString()
        saveDebounceJobs[subjectId]?.cancel()
        saveDebounceJobs[subjectId] = viewModelScope.launch {
            delay(500)
            saveLogToDb(subjectId, targetDateString, newText)
        }
    }

    fun forceSaveCurrentLog(subjectId: Long) {
        val currentText = _draftLogs.value[subjectId] ?: return
        val targetDateString = _selectedDate.value.toString()
        saveDebounceJobs[subjectId]?.cancel()
        viewModelScope.launch {
            saveLogToDb(subjectId, targetDateString, currentText)
        }
    }

    private suspend fun saveLogToDb(subjectId: Long, dateString: String, content: String) {
        // Un guardado ya iniciado termina aunque llegue otra pulsación o se cierre el ViewModel
        withContext(NonCancellable) {
            repository.saveClassLog(subjectId, dateString, content)
        }
        // Retirar el borrador cuando Room ya refleja ese mismo texto, para que los cambios
        // hechos desde otras pantallas (Historial, restaurar copia) vuelvan a verse en Hoy.
        // Se espera a la emisión de Room para que la caja de texto no parpadee al texto anterior.
        val confirmed = withTimeoutOrNull(2_000L) {
            repository.getLogForSubjectAndDate(subjectId, dateString).first { it?.content == content }
        }
        if (confirmed != null && _selectedDate.value.toString() == dateString) {
            _draftLogs.update { current ->
                if (current[subjectId] == content) current - subjectId else current
            }
        }
    }

    fun clearCurrentLog(subjectId: Long) {
        saveDebounceJobs[subjectId]?.cancel()
        _draftLogs.update { current -> current - subjectId }
        val dateString = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.deleteLogForSubjectAndDate(subjectId, dateString)
        }
    }

    fun toggleSessionCompleted(subjectId: Long) {
        val dateString = _selectedDate.value.toString()
        val currentDraft = _draftLogs.value[subjectId]
        viewModelScope.launch {
            repository.toggleLogCompleted(subjectId, dateString, currentDraft)
        }
    }

    fun saveOrUpdatePriorLog(initialLog: ClassLogEntity?, newDate: String, newContent: String, subjectId: Long) {
        if (newContent.isBlank()) return
        viewModelScope.launch {
            repository.saveLogFromDialog(subjectId, newDate, newContent.trim(), initialLog)
        }
    }

    fun deletePriorLog(log: ClassLogEntity) {
        viewModelScope.launch {
            repository.deleteClassLog(log)
        }
    }

    fun openBottomSheetForSubject(subjectId: Long) {
        _activeBottomSheetSubjectId.value = subjectId
    }

    fun closeBottomSheet() {
        _activeBottomSheetSubjectId.value = null
    }

    fun markIdeaAsUsed(ideaId: Long) {
        viewModelScope.launch {
            repository.setIdeaUsedState(ideaId, true)
        }
    }

    fun updateIdeaText(ideaId: Long, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            repository.updateIdeaText(ideaId, newText.trim())
        }
    }

    fun deleteIdea(ideaId: Long) {
        viewModelScope.launch {
            repository.deleteIdeaById(ideaId)
        }
    }

    fun addQuickIdea(subjectId: Long, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addIdea(subjectId, text)
        }
    }

    companion object {
        /** Los fines de semana no hay clase: sábado y domingo se muestran como el lunes siguiente. */
        fun adjustToWeekday(date: LocalDate): LocalDate {
            return when (date.dayOfWeek) {
                DayOfWeek.SATURDAY -> date.plusDays(2)
                DayOfWeek.SUNDAY -> date.plusDays(1)
                else -> date
            }
        }

        /** Fecha a mostrar cuando cambia el día lectivo actual de [previousToday] a [newToday]. */
        fun selectedDateAfterDayChange(selected: LocalDate, previousToday: LocalDate, newToday: LocalDate): LocalDate {
            return if (selected == previousToday) newToday else selected
        }

        fun provideFactory(repository: ClassRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TodayViewModel(repository) as T
                }
            }
    }
}
