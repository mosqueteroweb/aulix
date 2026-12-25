package com.seguimiento.clases.ui.screens.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.ui.screens.subjects.components.AddEditLogDialog
import com.seguimiento.clases.ui.screens.subjects.components.ClassLogSaver
import com.seguimiento.clases.util.DateUtils.formatShortDate

/** Última anotación del módulo, con las 3 más recientes desplegables. */
@Composable
internal fun PriorNotesSection(
    priorLogs: List<ClassLogEntity>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onEditLog: (ClassLogEntity, String, String) -> Unit,
    onDeleteLog: (ClassLogEntity) -> Unit
) {
    if (priorLogs.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ) {
            Text(
                text = "Sin anotaciones anteriores registradas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }
        return
    }

    val latest = priorLogs.first()
    var editingLog by rememberSaveable(stateSaver = ClassLogSaver) { mutableStateOf<ClassLogEntity?>(null) }
    var logToDelete by remember { mutableStateOf<ClassLogEntity?>(null) }
    var viewingFullLog by remember { mutableStateOf<ClassLogEntity?>(null) }

    viewingFullLog?.let { log -> LogViewerDialog(log = log, onDismiss = { viewingFullLog = null }) }

    if (editingLog != null) {
        AddEditLogDialog(
            initialLog = editingLog,
            onDismiss = { editingLog = null },
            onSave = { date, content ->
                editingLog?.let { onEditLog(it, date, content) }
                editingLog = null
            }
        )
    }

    logToDelete?.let { log ->
        DeleteLogDialog(
            log = log,
            onDismiss = { logToDelete = null },
            onConfirm = {
                onDeleteLog(log)
                logToDelete = null
            }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { viewingFullLog = latest },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier.padding(
                start = 12.dp,
                top = 2.dp,
                bottom = if (priorLogs.size > 1) 0.dp else 12.dp
            )
        ) {
            // Última anotación visible
            LogTitleRow(
                title = "Última clase (${formatShortDate(latest.date)}):",
                onEdit = { editingLog = latest },
                onDelete = { logToDelete = latest }
            )
            Text(
                text = latest.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isExpanded) 10 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp)
            )

            // Desplegable de las 3 últimas
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    priorLogs.drop(1).forEach { log ->
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        LogTitleRow(
                            title = "Sesión ${formatShortDate(log.date)}:",
                            onEdit = { editingLog = log },
                            onDelete = { logToDelete = log },
                            modifier = Modifier.clickable { viewingFullLog = log }
                        )
                        Text(
                            text = log.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingFullLog = log }
                                .padding(end = 12.dp)
                        )
                    }
                }
            }

            if (priorLogs.size > 1) {
                TextButton(
                    onClick = onToggleExpand,
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Text(
                        text = if (isExpanded) "Ocultar" else "Ver 3 últimas",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** Fecha de una anotación con sus botones de editar y eliminar, de 48 dp para no confundirlos. */
@Composable
private fun LogTitleRow(
    title: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.OpenInFull,
                contentDescription = "Ver en grande",
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
            )
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Editar anotación",
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Eliminar anotación",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
