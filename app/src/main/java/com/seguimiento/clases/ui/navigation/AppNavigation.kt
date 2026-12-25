package com.seguimiento.clases.ui.navigation

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.seguimiento.clases.data.repository.ClassRepository
import android.app.Application
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.unit.dp
import com.seguimiento.clases.alarm.AlarmScheduler
import com.seguimiento.clases.ui.components.LimitedFontScale
import com.seguimiento.clases.ui.components.canShowTwoPanes
import com.seguimiento.clases.ui.screens.alarm.AlarmScreen
import com.seguimiento.clases.ui.screens.alarm.AlarmViewModel
import com.seguimiento.clases.ui.screens.newcourse.NewCourseScreen
import com.seguimiento.clases.ui.screens.newcourse.NewCourseViewModel
import com.seguimiento.clases.ui.screens.search.SearchScreen
import com.seguimiento.clases.ui.screens.search.SearchViewModel
import com.seguimiento.clases.ui.screens.settings.SettingsScreen
import com.seguimiento.clases.ui.screens.settings.SettingsViewModel
import com.seguimiento.clases.ui.screens.subjects.SubjectDetailScreen
import com.seguimiento.clases.ui.screens.subjects.SubjectDetailViewModel
import com.seguimiento.clases.ui.screens.subjects.SubjectsScreen
import com.seguimiento.clases.ui.screens.subjects.SubjectsViewModel
import com.seguimiento.clases.ui.screens.today.TodayScreen
import com.seguimiento.clases.ui.screens.today.TodayViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppNavigation(
    repository: ClassRepository,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val context = LocalContext.current
    val alarmScheduler = remember { AlarmScheduler(context.applicationContext) }
    val isAlarmActive by alarmScheduler.isAlarmActiveFlow().collectAsState(initial = alarmScheduler.isAlarmActive())

    val isImeVisible = WindowInsets.isImeVisible
    // Pantalla interior de un plegable, tablets y horizontal: raíl lateral en vez de barra inferior
    val isWide = LocalConfiguration.current.screenWidthDp >= 600
    // Con sitio de sobra, el registro y las ideas del módulo van al lado de «Hoy» y de «Módulos»
    val twoPanes = canShowTwoPanes()
    val usesFullWidth = currentRoute == Screen.Today.route || (twoPanes && currentRoute == Screen.Subjects.route)
    val isMainRoute = Screen.bottomNavItems.any { it.route == currentRoute }
    val shouldShowBottomBar = Screen.bottomNavItems.any { it.route == currentRoute } && !isImeVisible

    // Mismos destinos, iconos y etiquetas para la barra inferior (móvil) y el raíl lateral (pantallas anchas)
    val navigateTo: (Screen) -> Unit = { screen ->
        if (currentRoute != screen.route) {
            navController.navigate(screen.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val navIcon: @Composable (Screen, Boolean) -> Unit = { screen, selected ->
        val isAlarmScreen = screen == Screen.Alarm
        val icon = if (selected) screen.selectedIcon else screen.unselectedIcon
        icon?.let {
            if (isAlarmScreen && isAlarmActive) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(6.dp)
                        )
                    }
                ) {
                    Icon(
                        it,
                        contentDescription = screen.title,
                        tint = if (selected) MaterialTheme.colorScheme.error else Color(0xFFEF4444)
                    )
                }
            } else {
                Icon(it, contentDescription = screen.title)
            }
        }
    }
    val navLabel: @Composable (Screen, Boolean) -> Unit = { screen, selected ->
        val isAlarmScreen = screen == Screen.Alarm
        LimitedFontScale {
            Text(
                text = screen.title,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelSmall,
                color = if (isAlarmScreen && isAlarmActive && !selected) Color(0xFFEF4444) else Color.Unspecified
            )
        }
    }

    Scaffold(
        bottomBar = {
            if (shouldShowBottomBar && !isWide) {
                NavigationBar {
                    Screen.bottomNavItems.forEach { screen ->
                        val selected = currentRoute == screen.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTo(screen) },
                            icon = { navIcon(screen, selected) },
                            label = { navLabel(screen, selected) },
                            alwaysShowLabel = true
                        )
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets.systemBars,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        val todayViewModel: TodayViewModel = viewModel(
            factory = TodayViewModel.provideFactory(repository)
        )

        // Al volver a primer plano, recalcular «hoy» (puede haber pasado la medianoche);
        // al pasar a segundo plano, guardar sin esperar al debounce los textos aún no persistidos
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, todayViewModel) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> todayViewModel.refreshToday()
                    Lifecycle.Event.ON_STOP -> todayViewModel.savePendingDraftsNow()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            if (isWide && isMainRoute) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                    Spacer(modifier = Modifier.weight(1f))
                    Screen.bottomNavItems.forEach { screen ->
                        val selected = currentRoute == screen.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(screen) },
                            icon = { navIcon(screen, selected) },
                            label = { navLabel(screen, selected) },
                            alwaysShowLabel = true
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Screen.Today.route,
                    // «Hoy» y los dos paneles usan todo el ancho; el resto mantiene uno cómodo de leer
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = if (usesFullWidth) Dp.Unspecified else 640.dp)
                        .fillMaxWidth()
                ) {
                    // Pantalla Hoy
                    composable(Screen.Today.route) {
                        TodayScreen(
                            viewModel = todayViewModel,
                            onNavigateToSubjectDetail = { subjectId ->
                                navController.navigate(Screen.SubjectDetail.createRoute(subjectId))
                            },
                            onNavigateToSubjectsList = {
                                navController.navigate(Screen.Subjects.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToNewCourse = { navController.navigate(Screen.NewCourse.route) },
                            detailPane = if (twoPanes) {
                                { subjectId, tab, onSelectTab, paneModifier ->
                                    SubjectPane(repository, subjectId, paneModifier, tab, onSelectTab)
                                }
                            } else null
                        )
                    }

                    // Pantalla Listado Asignaturas
                    composable(Screen.Subjects.route) {
                        val subjectsViewModel: SubjectsViewModel = viewModel(
                            factory = SubjectsViewModel.provideFactory(repository)
                        )
                        SubjectsScreen(
                            viewModel = subjectsViewModel,
                            onNavigateToDetail = { subjectId ->
                                navController.navigate(Screen.SubjectDetail.createRoute(subjectId))
                            },
                            detailPane = if (twoPanes) {
                                { subjectId, paneModifier -> SubjectPane(repository, subjectId, paneModifier) }
                            } else null
                        )
                    }

                    // Pantalla Detalle Asignatura (Registro + Ideas)
                    composable(
                        route = Screen.SubjectDetail.route,
                        arguments = listOf(
                            navArgument("subjectId") { type = NavType.LongType }
                        )
                    ) { backStackEntry ->
                        val subjectId = backStackEntry.arguments?.getLong("subjectId") ?: return@composable
                        val detailViewModel: SubjectDetailViewModel = viewModel(
                            factory = SubjectDetailViewModel.provideFactory(subjectId, repository)
                        )
                        SubjectDetailScreen(
                            viewModel = detailViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    // Pantalla Alarma
                    composable(Screen.Alarm.route) {
                        val alarmViewModel: AlarmViewModel = viewModel(
                            factory = AlarmViewModel.provideFactory(context.applicationContext as Application)
                        )
                        AlarmScreen(
                            viewModel = alarmViewModel
                        )
                    }

                    // Pantalla Ajustes
                    composable(Screen.Settings.route) {
                        val settingsViewModel: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.provideFactory(repository)
                        )
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onNavigateToSearch = { navController.navigate(Screen.Search.route) },
                            onNavigateToNewCourse = { navController.navigate(Screen.NewCourse.route) }
                        )
                    }

                    // Asistente «Nuevo curso»
                    composable(Screen.NewCourse.route) {
                        val newCourseViewModel: NewCourseViewModel = viewModel(
                            factory = NewCourseViewModel.provideFactory(repository)
                        )
                        NewCourseScreen(
                            viewModel = newCourseViewModel,
                            onClose = { navController.popBackStack() },
                            onFinished = {
                                navController.navigate(Screen.Today.route) {
                                    popUpTo(navController.graph.findStartDestination().id)
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    // Pantalla Buscador
                    composable(Screen.Search.route) {
                        val searchViewModel: SearchViewModel = viewModel(
                            factory = SearchViewModel.provideFactory(repository)
                        )
                        SearchScreen(
                            viewModel = searchViewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onNavigateToTodayDate = { dateStr ->
                                todayViewModel.onSelectDate(dateStr)
                                navController.navigate(Screen.Today.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToSubject = { subjectId ->
                                navController.navigate(Screen.SubjectDetail.createRoute(subjectId))
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Registro e ideas de un módulo como panel, con un ViewModel por módulo. */
@Composable
private fun SubjectPane(
    repository: ClassRepository,
    subjectId: Long,
    modifier: Modifier,
    selectedTab: Int? = null,
    onSelectTab: ((Int) -> Unit)? = null
) {
    key(subjectId) {
        val paneViewModel: SubjectDetailViewModel = viewModel(
            key = "panel_$subjectId",
            factory = SubjectDetailViewModel.provideFactory(subjectId, repository)
        )
        SubjectDetailScreen(
            viewModel = paneViewModel,
            onNavigateBack = null,
            modifier = modifier,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab ?: { paneViewModel.selectTab(it) }
        )
    }
}
