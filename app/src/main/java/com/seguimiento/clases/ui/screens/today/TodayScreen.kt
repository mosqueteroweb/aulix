package com.seguimiento.clases.ui.screens.today

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.ui.components.TwoPaneLayout
import com.seguimiento.clases.ui.screens.today.components.ClassSessionCard
import com.seguimiento.clases.ui.screens.today.components.DateNavigationHeader
import com.seguimiento.clases.ui.screens.today.components.PendingIdeasBottomSheet
import com.seguimiento.clases.ui.screens.today.components.PinnedNoteBottomSheet

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onNavigateToSubjectDetail: (Long) -> Unit,
    onNavigateToSubjectsList: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToNewCourse: () -> Unit = {},
    /** Registro e ideas de un módulo al lado de las clases; null si la pantalla no es lo bastante ancha. */
    detailPane: (@Composable (subjectId: Long, tab: Int, onSelectTab: (Int) -> Unit, modifier: Modifier) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var paneSubjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var paneTab by rememberSaveable { mutableIntStateOf(TAB_LOGS) }

    // El módulo elegido, si se imparte ese día; si no, el de la primera clase pendiente
    val shownSubjectId = if (detailPane == null) null else {
        uiState.sessions.map { it.session.subject.id }.let { ids -> ids.find { it == paneSubjectId } ?: ids.firstOrNull() }
    }
    val openLogs: (Long) -> Unit = { subjectId ->
        if (detailPane == null) {
            onNavigateToSubjectDetail(subjectId)
        } else {
            paneSubjectId = subjectId
            paneTab = TAB_LOGS
        }
    }
    val openIdeas: (Long) -> Unit = { subjectId ->
        if (detailPane == null) {
            viewModel.openBottomSheetForSubject(subjectId)
        } else {
            paneSubjectId = subjectId
            paneTab = TAB_IDEAS
        }
    }

    TwoPaneLayout(
        modifier = modifier,
        detail = if (detailPane != null && shownSubjectId != null) {
            { paneModifier -> detailPane(shownSubjectId, paneTab, { paneTab = it }, paneModifier) }
        } else null
    ) { mainModifier ->
        DayClasses(
            uiState = uiState,
            viewModel = viewModel,
            selectedSubjectId = shownSubjectId,
            onOpenLogs = openLogs,
            onOpenIdeas = openIdeas,
            onStartEditing = { paneSubjectId = it },
            onNavigateToSubjectDetail = onNavigateToSubjectDetail,
            onNavigateToSubjectsList = onNavigateToSubjectsList,
            onNavigateToNewCourse = onNavigateToNewCourse,
            modifier = mainModifier
        )
    }
}

private const val TAB_LOGS = 0
private const val TAB_IDEAS = 1

/** Las clases del día: cabecera con la fecha y una tarjeta por clase. */
@Composable
private fun DayClasses(
    uiState: TodayUiState,
    viewModel: TodayViewModel,
    selectedSubjectId: Long?,
    onOpenLogs: (Long) -> Unit,
    onOpenIdeas: (Long) -> Unit,
    onStartEditing: (Long) -> Unit,
    onNavigateToSubjectDetail: (Long) -> Unit,
    onNavigateToSubjectsList: () -> Unit,
    onNavigateToNewCourse: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPinnedNoteSheet by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            DateNavigationHeader(
                dayName = uiState.dayName,
                dateSubtitle = uiState.dateSubtitle,
                dayOfWeek = uiState.dayOfWeek,
                isToday = uiState.isToday,
                onPreviousDay = { viewModel.onPreviousDay() },
                onNextDay = { viewModel.onNextDay() },
                onGoToToday = { viewModel.onGoToToday() },
                hasPinnedNote = uiState.pinnedNote.isNotBlank(),
                onOpenPinnedNote = { showPinnedNoteSheet = true }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (!uiState.hasSubjects) {
                // Instalación nueva o curso sin configurar
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.School,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Configura tu curso",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Añade los módulos que vas a impartir y su horario de lunes a viernes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = onNavigateToNewCourse) {
                        Text("Configurar curso")
                    }
                }
            } else if (uiState.sessions.isEmpty()) {
                // Estado vacío cuando no hay clases programadas
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.EventBusy,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No hay clases programadas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No tienes módulos en el horario para este día.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = onNavigateToSubjectsList) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ver módulos")
                    }
                }
            } else {
                // Tarjetas de clase: una columna en el móvil, dos en la pantalla interior de un plegable o una tablet
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = uiState.sessions,
                        key = { "${uiState.selectedDate}_${it.session.session.id}" }
                    ) { cardState ->
                        val subjectId = cardState.session.subject.id
                        ClassSessionCard(
                            cardState = cardState,
                            dayOfWeek = uiState.dayOfWeek,
                            selectedDate = uiState.selectedDate.toString(),
                            onContentChange = { newText ->
                                viewModel.onLogContentChanged(subjectId, newText)
                            },
                            onClearCurrentLog = {
                                viewModel.clearCurrentLog(subjectId)
                            },
                            onToggleExpandPrior = {
                                viewModel.toggleExpandPriorLogs(subjectId)
                            },
                            onEditPriorLog = { log, newDate, newContent ->
                                viewModel.saveOrUpdatePriorLog(log, newDate, newContent, subjectId)
                            },
                            onDeletePriorLog = { log ->
                                viewModel.deletePriorLog(log)
                            },
                            onNavigateToHistory = {
                                onOpenLogs(subjectId)
                            },
                            onOpenIdeas = {
                                onOpenIdeas(subjectId)
                            },
                            onToggleCompleted = {
                                viewModel.toggleSessionCompleted(subjectId)
                            },
                            isSelected = subjectId == selectedSubjectId,
                            onStartEditing = { onStartEditing(subjectId) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

            // BottomSheet de ideas pendientes si hay una asignatura seleccionada
            val activeSubjectId = uiState.activeBottomSheetSubjectId
            if (activeSubjectId != null) {
                val activeSession = uiState.sessions.firstOrNull { it.session.subject.id == activeSubjectId }
                if (activeSession != null) {
                    PendingIdeasBottomSheet(
                        subject = activeSession.session.subject,
                        pendingIdeas = activeSession.pendingIdeas,
                        onDismiss = { viewModel.closeBottomSheet() },
                        onMarkIdeaUsed = { ideaId -> viewModel.markIdeaAsUsed(ideaId) },
                        onAddQuickIdea = { text -> viewModel.addQuickIdea(activeSubjectId, text) },
                        onEditIdea = { ideaId, newText -> viewModel.updateIdeaText(ideaId, newText) },
                        onDeleteIdea = { ideaId -> viewModel.deleteIdea(ideaId) },
                        onNavigateToSubjectDetail = { onNavigateToSubjectDetail(activeSubjectId) }
                    )
                }
            }

            // BottomSheet de la nota fija persistente
            if (showPinnedNoteSheet) {
                PinnedNoteBottomSheet(
                    pinnedNote = uiState.pinnedNote,
                    onNoteChange = { viewModel.onUpdatePinnedNote(it) },
                    onDismiss = { showPinnedNoteSheet = false }
                )
            }
        }
    }
}
