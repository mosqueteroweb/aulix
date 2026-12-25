package com.seguimiento.clases.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null
) {
    object Today : Screen(
        route = "today",
        title = "Hoy",
        selectedIcon = Icons.Filled.CalendarToday,
        unselectedIcon = Icons.Outlined.CalendarToday
    )

    object Subjects : Screen(
        route = "subjects",
        title = "Módulos",
        selectedIcon = Icons.Filled.School,
        unselectedIcon = Icons.Outlined.School
    )

    object Alarm : Screen(
        route = "alarm",
        title = "Alarma",
        selectedIcon = Icons.Filled.Alarm,
        unselectedIcon = Icons.Outlined.Alarm
    )

    object Settings : Screen(
        route = "settings",
        title = "Ajustes",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )

    object SubjectDetail : Screen(
        route = "subject_detail/{subjectId}",
        title = "Detalle del Módulo"
    ) {
        fun createRoute(subjectId: Long): String = "subject_detail/$subjectId"
    }

    object Search : Screen(
        route = "search",
        title = "Búsqueda"
    )

    object NewCourse : Screen(
        route = "new_course",
        title = "Nuevo curso"
    )

    companion object {
        // Perezosa a propósito: si una pestaña es lo primero que se usa de esta clase, la lista se
        // crearía antes que ella y contendría un null (la app se cerraba al abrirse)
        val bottomNavItems by lazy { listOf(Today, Subjects, Alarm, Settings) }
    }
}
