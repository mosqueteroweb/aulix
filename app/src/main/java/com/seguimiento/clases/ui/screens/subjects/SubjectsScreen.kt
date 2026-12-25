package com.seguimiento.clases.ui.screens.subjects

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.saveable.rememberSaveable
import com.seguimiento.clases.ui.components.TwoPaneLayout
import com.seguimiento.clases.ui.components.isLargeFont
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.data.local.entity.SubjectEntity
import com.seguimiento.clases.ui.components.SubjectBadge
import com.seguimiento.clases.ui.theme.SubjectColorPresets
import com.seguimiento.clases.ui.theme.parseColor
import com.seguimiento.clases.util.SubjectCodes

@Composable
fun SubjectsScreen(
    viewModel: SubjectsViewModel,
    onNavigateToDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** Registro e ideas del módulo elegido junto a la lista; null si la pantalla no es lo bastante ancha. */
    detailPane: (@Composable (subjectId: Long, modifier: Modifier) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var paneSubjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    val shownSubjectId = if (detailPane == null) null else {
        (uiState.activeSubjects + uiState.archivedSubjects).map { it.id }
            .let { ids -> ids.find { it == paneSubjectId } ?: ids.firstOrNull() }
    }

    TwoPaneLayout(
        modifier = modifier,
        detail = if (detailPane != null && shownSubjectId != null) {
            { paneModifier -> detailPane(shownSubjectId, paneModifier) }
        } else null
    ) { mainModifier ->
        SubjectList(
            uiState = uiState,
            viewModel = viewModel,
            selectedSubjectId = shownSubjectId,
            onOpenSubject = { subjectId ->
                if (detailPane == null) onNavigateToDetail(subjectId) else paneSubjectId = subjectId
            },
            modifier = mainModifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectList(
    uiState: SubjectsUiState,
    viewModel: SubjectsViewModel,
    selectedSubjectId: Long?,
    onOpenSubject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateSubjectDialog(
            existingSubjects = uiState.activeSubjects + uiState.archivedSubjects,
            onDismiss = { showCreateDialog = false },
            onCreate = { code, name, color ->
                viewModel.createSubject(code, name, color)
                showCreateDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Módulos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Añadir módulo")
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Activos (${uiState.activeSubjects.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                items(uiState.activeSubjects, key = { it.id }) { subject ->
                    SubjectCard(
                        subject = subject,
                        isSelected = subject.id == selectedSubjectId,
                        onClick = { onOpenSubject(subject.id) }
                    )
                }

                if (uiState.archivedSubjects.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Archivados (${uiState.archivedSubjects.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(uiState.archivedSubjects, key = { it.id }) { subject ->
                        SubjectCard(
                            subject = subject,
                            isArchived = true,
                            isSelected = subject.id == selectedSubjectId,
                            onClick = { onOpenSubject(subject.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectCard(
    subject: SubjectEntity,
    isArchived: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isArchived)
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.surface
        ),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isArchived) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubjectBadge(
                code = subject.code,
                colorHex = subject.colorHex,
                size = 48.dp,
                isArchived = isArchived
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subject.code,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                if (subject.name.isNotBlank()) {
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isLargeFont()) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
fun CreateSubjectDialog(
    onDismiss: () -> Unit,
    onCreate: (code: String, name: String, colorHex: String) -> Unit,
    existingSubjects: List<SubjectEntity> = emptyList()
) {
    var code by remember { mutableStateOf("") }
    val isDuplicateCode = SubjectCodes.isTaken(code, existingSubjects)
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf("#2563EB") }

    val presetColors = SubjectColorPresets

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo Módulo") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(8) },
                    label = { Text("Siglas (ej. DI, SI)") },
                    isError = isDuplicateCode,
                    supportingText = if (isDuplicateCode) {
                        { Text(SubjectCodes.DUPLICATE_MESSAGE) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre descriptivo (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Color identificativo:",
                    style = MaterialTheme.typography.labelMedium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    presetColors.forEach { hex ->
                        val isSelected = hex == selectedColor
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(parseColor(hex))
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(code, name, selectedColor) },
                enabled = code.isNotBlank() && !isDuplicateCode
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
