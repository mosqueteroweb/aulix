package com.seguimiento.clases.ui.screens.today.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.ui.components.SubjectBadge
import com.seguimiento.clases.ui.components.isLargeFont
import com.seguimiento.clases.ui.screens.subjects.components.AddEditLogDialog
import com.seguimiento.clases.ui.screens.today.SessionCardUiState
import com.seguimiento.clases.ui.theme.completedColor

/** Clase ya impartida: tarjeta compacta, como en el historial. */
@Composable
internal fun CompletedSessionCard(
    cardState: SessionCardUiState,
    hoursLabel: String,
    selectedDate: String,
    isSelected: Boolean,
    onContentChange: (String) -> Unit,
    onNavigateToHistory: () -> Unit,
    onToggleCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subject = cardState.session.subject
    val haptic = LocalHapticFeedback.current
    var showEditCompletedDialog by rememberSaveable { mutableStateOf(false) }

    if (showEditCompletedDialog) {
        // Solo se edita el texto del día que se está viendo en Hoy: la fecha se muestra fija
        AddEditLogDialog(
            initialLog = ClassLogEntity(
                subjectId = subject.id,
                date = selectedDate,
                content = cardState.currentLogContent
            ),
            onDismiss = { showEditCompletedDialog = false },
            onSave = { _, newContent ->
                onContentChange(newContent)
                showEditCompletedDialog = false
            },
            dateEditable = false
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            // Opaco: con un fondo translúcido la sombra se veía por dentro como un marco gris
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                .compositeOver(MaterialTheme.colorScheme.surface)
        ),
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isSelected) 0.8f else 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Cabecera: Siglas, Nombre, Insignia Impartida, Editar, Historial y Check verde
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubjectBadge(
                    code = subject.code,
                    colorHex = subject.colorHex,
                    size = 38.dp
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    // Las siglas ya van dentro de la insignia: aquí solo las horas, que necesitan el ancho
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = hoursLabel.ifEmpty { subject.code },
                            style = if (hoursLabel.isEmpty()) MaterialTheme.typography.titleMedium
                                    else MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = completedColor().copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Impartida",
                                style = MaterialTheme.typography.labelSmall,
                                color = completedColor(),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (subject.name.isNotBlank() && subject.name != subject.code) {
                        Text(
                            text = subject.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isLargeFont()) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { showEditCompletedDialog = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar anotación",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onNavigateToHistory,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = "Ver historial",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleCompleted()
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Desmarcar clase (volver a pendiente)",
                        tint = completedColor(),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SelectionContainer {
                Text(
                    text = cardState.currentLogContent.ifBlank { "Clase completada sin anotación." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (cardState.currentLogContent.isNotBlank())
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = if (cardState.currentLogContent.isBlank())
                        FontStyle.Italic
                    else
                        FontStyle.Normal
                )
            }
        }
    }
}
