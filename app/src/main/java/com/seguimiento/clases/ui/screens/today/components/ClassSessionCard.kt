package com.seguimiento.clases.ui.screens.today.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.ui.screens.today.SessionCardUiState
import com.seguimiento.clases.util.HourGrid

/** Tarjeta de una clase en «Hoy»: la compacta si ya está impartida o la de anotar si no. */
@Composable
fun ClassSessionCard(
    cardState: SessionCardUiState,
    onContentChange: (String) -> Unit,
    onClearCurrentLog: () -> Unit,
    onToggleExpandPrior: () -> Unit,
    onEditPriorLog: (log: ClassLogEntity, newDate: String, newContent: String) -> Unit,
    onDeletePriorLog: (log: ClassLogEntity) -> Unit,
    onNavigateToHistory: () -> Unit,
    onOpenIdeas: () -> Unit,
    onToggleCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    dayOfWeek: Int = 1,
    selectedDate: String = "",
    isSelected: Boolean = false,
    onStartEditing: () -> Unit = {}
) {
    // Sin la «h» final: en la tarjeta se entiende que son horas y así cabe mejor
    val session = cardState.session.session
    val hoursLabel = HourGrid.label(session.startHour, session.endHour).removeSuffix(" h")

    if (cardState.isCompleted) {
        CompletedSessionCard(
            cardState = cardState,
            hoursLabel = hoursLabel,
            selectedDate = selectedDate,
            isSelected = isSelected,
            onContentChange = onContentChange,
            onNavigateToHistory = onNavigateToHistory,
            onToggleCompleted = onToggleCompleted,
            modifier = modifier
        )
    } else {
        PendingSessionCard(
            cardState = cardState,
            hoursLabel = hoursLabel,
            selectedDate = selectedDate,
            dayOfWeek = dayOfWeek,
            isSelected = isSelected,
            onContentChange = onContentChange,
            onClearCurrentLog = onClearCurrentLog,
            onToggleExpandPrior = onToggleExpandPrior,
            onEditPriorLog = onEditPriorLog,
            onDeletePriorLog = onDeletePriorLog,
            onNavigateToHistory = onNavigateToHistory,
            onOpenIdeas = onOpenIdeas,
            onToggleCompleted = onToggleCompleted,
            onStartEditing = onStartEditing,
            modifier = modifier
        )
    }
}
