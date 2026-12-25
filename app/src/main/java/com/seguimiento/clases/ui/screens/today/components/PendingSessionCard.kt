package com.seguimiento.clases.ui.screens.today.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.ui.components.SubjectBadge
import com.seguimiento.clases.ui.components.isLargeFont
import com.seguimiento.clases.ui.screens.today.SessionCardUiState
import com.seguimiento.clases.ui.theme.DayThemes
import com.seguimiento.clases.util.DateUtils.formatShortDate

/** Clase pendiente de impartir: caja para anotar, última anotación e ideas. */
@Composable
internal fun PendingSessionCard(
    cardState: SessionCardUiState,
    hoursLabel: String,
    selectedDate: String,
    dayOfWeek: Int,
    isSelected: Boolean,
    onContentChange: (String) -> Unit,
    onClearCurrentLog: () -> Unit,
    onToggleExpandPrior: () -> Unit,
    onEditPriorLog: (log: ClassLogEntity, newDate: String, newContent: String) -> Unit,
    onDeletePriorLog: (log: ClassLogEntity) -> Unit,
    onNavigateToHistory: () -> Unit,
    onOpenIdeas: () -> Unit,
    onToggleCompleted: () -> Unit,
    onStartEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subject = cardState.session.subject
    val sessionId = cardState.session.session.id
    val subjectId = subject.id
    val haptic = LocalHapticFeedback.current
    val largeFont = isLargeFont()

    var showClearConfirmDialog by remember { mutableStateOf(false) }

    // Control preciso de cursor y selección mediante TextFieldValue
    var textFieldValue by remember(sessionId, subjectId, dayOfWeek) {
        mutableStateOf(
            TextFieldValue(
                text = cardState.currentLogContent,
                selection = TextRange(cardState.currentLogContent.length)
            )
        )
    }

    var isEditing by remember { mutableStateOf(false) }

    // Sincronizar solo cuando el texto cambie desde el exterior (ej. carga Room o borrado). Mientras se
    // escribe manda la caja: el texto del estado llega con retraso y al copiarlo se perdían letras.
    LaunchedEffect(cardState.currentLogContent, isEditing) {
        if (!isEditing && cardState.currentLogContent != textFieldValue.text) {
            textFieldValue = textFieldValue.copy(
                text = cardState.currentLogContent,
                selection = TextRange(cardState.currentLogContent.length)
            )
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("¿Borrar anotación de clase?") },
            text = { Text("Se borrará el texto anotado para la sesión del ${formatShortDate(selectedDate)}.") },
            confirmButton = {
                Button(
                    onClick = {
                        textFieldValue = TextFieldValue("", TextRange.Zero)
                        onClearCurrentLog()
                        showClearConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Borrar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val dayConfig = DayThemes.forDay(dayOfWeek)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(width = if (isSelected) 3.dp else 1.5.dp, color = dayConfig.currentBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Cabecera: Siglas, Nombre y Botón Historial
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Badge de color con las siglas
                SubjectBadge(
                    code = subject.code,
                    colorHex = subject.colorHex,
                    size = 46.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    // Las siglas ya van dentro de la insignia: aquí solo las horas, que necesitan el ancho
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hoursLabel.isEmpty()) {
                            Text(
                                text = subject.code,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = hoursLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (subject.name.isNotBlank() && subject.name != subject.code) {
                        Text(
                            text = subject.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Acceso directo a historial completo de la asignatura
                if (largeFont) {
                    // Con letra grande el texto no dejaba sitio a las horas
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "Historial",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    TextButton(
                        onClick = onNavigateToHistory,
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Historial",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Check para marcar como impartida / completada
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleCompleted()
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Marcar clase como completada",
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Campo de texto: «Lo visto en clase»
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lo visto en clase",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                if (cardState.currentLogContent.isNotBlank() || textFieldValue.text.isNotBlank()) {
                    TextButton(
                        onClick = { showClearConfirmDialog = true },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Borrar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = textFieldValue,
                onValueChange = { newValue ->
                    val textChanged = newValue.text != textFieldValue.text
                    textFieldValue = newValue
                    if (textChanged) {
                        onContentChange(newValue.text)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        isEditing = it.isFocused
                        if (it.isFocused) onStartEditing()
                    },
                placeholder = {
                    Text(
                        text = "Anotar temas tratados, ejercicios o estado de la sesión...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    selectionColors = TextSelectionColors(
                        handleColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    )
                ),
                minLines = 3,
                maxLines = 8,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Sección: Última(s) anotación(es) anterior(es) (debajo de la caja de texto)
            PriorNotesSection(
                priorLogs = cardState.recentPriorLogs,
                isExpanded = cardState.isExpandedPriorLogs,
                onToggleExpand = onToggleExpandPrior,
                onEditLog = onEditPriorLog,
                onDeleteLog = onDeletePriorLog
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Botón/Chip para acceder a las ideas pendientes de esta asignatura
            val ideasCount = cardState.pendingIdeas.size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = onOpenIdeas,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (ideasCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (ideasCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (ideasCount) {
                            0 -> "Ideas pendientes"
                            1 -> "1 idea pendiente"
                            else -> "$ideasCount ideas pendientes"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }}
