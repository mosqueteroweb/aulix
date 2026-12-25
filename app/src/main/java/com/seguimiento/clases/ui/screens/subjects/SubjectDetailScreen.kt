package com.seguimiento.clases.ui.screens.subjects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.ui.components.SubjectBadge
import com.seguimiento.clases.ui.components.isLargeFont
import com.seguimiento.clases.ui.screens.subjects.components.AddEditLogDialog
import com.seguimiento.clases.ui.screens.subjects.components.ClassLogSaver
import com.seguimiento.clases.ui.screens.subjects.components.SubjectHistoryTab
import com.seguimiento.clases.ui.screens.subjects.components.SubjectIdeasTab
import com.seguimiento.clases.ui.theme.parseColor
import com.seguimiento.clases.util.DateUtils.formatShortDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    viewModel: SubjectDetailViewModel,
    /** null cuando se muestra como panel junto a otra pantalla: no hay a dónde volver. */
    onNavigateBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** Pestaña decidida desde fuera (panel de «Hoy»); null para que la lleve esta pantalla. */
    selectedTab: Int? = null,
    onSelectTab: (Int) -> Unit = { viewModel.selectTab(it) }
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentTab = selectedTab ?: uiState.selectedTab
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showAddEditDialog by rememberSaveable { mutableStateOf(false) }
    var editingLog by rememberSaveable(stateSaver = ClassLogSaver) { mutableStateOf<ClassLogEntity?>(null) }
    var showArchiveConfirmDialog by remember { mutableStateOf(false) }

    val subject = uiState.subject

    if (showAddEditDialog || editingLog != null) {
        AddEditLogDialog(
            initialLog = editingLog,
            onDismiss = {
                showAddEditDialog = false
                editingLog = null
            },
            onSave = { date, content ->
                viewModel.saveOrUpdateLog(editingLog, date, content)
            }
        )
    }

    if (showArchiveConfirmDialog && subject != null) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirmDialog = false },
            title = {
                Text(if (subject.isArchived) "¿Desarchivar módulo?" else "¿Archivar módulo?")
            },
            text = {
                Text(
                    if (subject.isArchived)
                        "El módulo volverá a estar disponible en el horario y listas activas."
                    else
                        "El módulo dejará de mostrarse en el horario activo, pero se conservarán intactas todas sus anotaciones e ideas."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.toggleArchived()
                    showArchiveConfirmDialog = false
                }) {
                    Text(if (subject.isArchived) "Desarchivar" else "Archivar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (subject != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SubjectBadge(
                                code = subject.code,
                                colorHex = subject.colorHex,
                                size = 36.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = subject.code,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (subject.name.isNotBlank() && subject.name != subject.code && !isLargeFont()) {
                                    Text(
                                        text = subject.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Atrás"
                            )
                        }
                    }
                },
                actions = {
                    if (subject != null) {
                        IconButton(onClick = { showArchiveConfirmDialog = true }) {
                            Icon(
                                imageVector = if (subject.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                contentDescription = if (subject.isArchived) "Desarchivar" else "Archivar"
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAddEditDialog = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Añadir al registro") }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Pestañas: Registro e Ideas
            PrimaryTabRow(selectedTabIndex = currentTab) {
                Tab(
                    selected = currentTab == 0,
                    onClick = { onSelectTab(0) },
                    text = { Text("Registro (${uiState.logs.size})") }
                )
                Tab(
                    selected = currentTab == 1,
                    onClick = { onSelectTab(1) },
                    text = { Text("Ideas (${uiState.pendingIdeas.size})") }
                )
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                when (currentTab) {
                    0 -> SubjectHistoryTab(
                        logs = uiState.logs,
                        onEditLog = { log -> editingLog = log },
                        onDeleteLog = { log ->
                            viewModel.deleteLog(log)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = "Anotación del ${formatShortDate(log.date)} eliminada",
                                    actionLabel = "Deshacer",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreLog(log)
                                }
                            }
                        }
                    )
                    1 -> SubjectIdeasTab(
                        pendingIdeas = uiState.pendingIdeas,
                        usedIdeas = uiState.usedIdeas,
                        showUsedIdeas = uiState.showUsedIdeas,
                        onToggleShowUsed = { viewModel.toggleShowUsedIdeas() },
                        onAddIdea = { text -> viewModel.addIdea(text) },
                        onUpdateIdea = { id, text -> viewModel.updateIdea(id, text) },
                        onSetIdeaUsed = { id, isUsed -> viewModel.setIdeaUsedState(id, isUsed) },
                        onDeleteIdea = { idea ->
                            viewModel.deleteIdea(idea)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = "Idea eliminada",
                                    actionLabel = "Deshacer",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreIdea(idea)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
