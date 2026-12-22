package com.seguimiento.clases.ui.screens.subjects.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.util.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Conserva la anotación que se está editando si Android recrea la pantalla (giro, plegado…). */
val ClassLogSaver: Saver<ClassLogEntity?, Any> = listSaver(
    save = { log ->
        if (log == null) emptyList()
        else listOf(log.id, log.subjectId, log.date, log.content, log.isCompleted, log.updatedAt)
    },
    restore = { values ->
        if (values.isEmpty()) null
        else ClassLogEntity(
            id = values[0] as Long,
            subjectId = values[1] as Long,
            date = values[2] as String,
            content = values[3] as String,
            isCompleted = values[4] as Boolean,
            updatedAt = values[5] as Long
        )
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditLogDialog(
    initialLog: ClassLogEntity? = null,
    onDismiss: () -> Unit,
    onSave: (date: String, content: String) -> Unit,
    dateEditable: Boolean = true
) {
    var dateString by rememberSaveable {
        mutableStateOf(initialLog?.date ?: LocalDate.now().toString())
    }
    var contentValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val initialText = initialLog?.content ?: ""
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = try {
            val localDate = LocalDate.parse(dateString)
            localDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        } catch (e: Exception) {
            System.currentTimeMillis()
        },
        // Las anotaciones son de lo ya visto en clase: no se permiten fechas futuras
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                DateUtils.isSelectableLogDate(utcTimeMillis)

            override fun isSelectableYear(year: Int): Boolean = year <= LocalDate.now().year
        }
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val localDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.of("UTC"))
                            .toLocalDate()
                        dateString = localDate.toString()
                    }
                    showDatePicker = false
                }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialLog == null) "Añadir anotación" else "Editar anotación")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                // Selector de fecha
                OutlinedCard(
                    onClick = { showDatePicker = true },
                    enabled = dateEditable,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Fecha de la sesión",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatShortDate(dateString),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        if (dateEditable) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "Elegir fecha",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Contenido de la clase
                OutlinedTextField(
                    value = contentValue,
                    onValueChange = { contentValue = it },
                    label = { Text("Lo visto en clase") },
                    placeholder = { Text("Detalla los temas tratados...") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (contentValue.text.isNotBlank()) {
                        onSave(dateString, contentValue.text.trim())
                        onDismiss()
                    }
                },
                enabled = contentValue.text.isNotBlank()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
