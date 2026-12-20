package com.example.diarytripeljump

import com.example.diarytripeljump.ui.components.CoachLayer
import androidx.compose.runtime.CompositionLocalProvider
import com.example.diarytripeljump.ui.components.coachTarget
import com.example.diarytripeljump.ui.components.LocalOpenSettings
import com.example.diarytripeljump.ui.components.LocalCoach
import com.example.diarytripeljump.ui.components.CoachController
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.diarytripeljump.data.RecordSummary
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/** Маршруты приложения. */
object Routes {
    const val HOME = "home"
    const val TRAININGS = "trainings"
    const val COMPETITIONS = "competitions"
    const val RECORDS = "records"
    const val CATALOG = "catalog"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ANALYTICS = "analytics"
    const val PERIOD_TOTALS = "analytics/period-totals"
    const val VISUALIZATION = "analytics/visualization"
    const val PREPARATION = "analytics/preparation"
    const val ASSISTANT = "analytics/assistant"
    const val RUNUP = "analytics/runup"
}

/** Пункты нижней навигации (вкладки верхнего уровня). */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    HOME(Routes.HOME, "Главная", Icons.Outlined.Home, Icons.Filled.Home),
    TRAININGS(Routes.TRAININGS, "Тренировки", Icons.Outlined.FitnessCenter, Icons.Filled.FitnessCenter),
    COMPETITIONS(Routes.COMPETITIONS, "Старты", Icons.Outlined.EmojiEvents, Icons.Filled.EmojiEvents),
    RECORDS(Routes.RECORDS, "Рекорды", Icons.Outlined.MilitaryTech, Icons.Filled.MilitaryTech),
    ANALYTICS(Routes.ANALYTICS, "Аналитика", Icons.Outlined.Insights, Icons.Filled.Insights),
    CATALOG(Routes.CATALOG, "Каталог", Icons.Outlined.Category, Icons.Filled.Category)
}

/** Переход между вкладками: одна запись в стеке, состояние вкладок сохраняется. */
fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

// Короткий перекрёстный fade без задержки и масштабирования: раньше переход занимал 330 мс
// (90 мс исчезновения + 240 мс появления после паузы), а scaleIn заставлял перерисовывать весь экран слоем.
private const val TAB_ENTER_MS = 150
private const val TAB_EXIT_MS = 100

@Composable
fun MainScreen(
    viewModel: DiaryViewModel,
    isDemo: Boolean,
    onSwitchDiary: (demo: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Раздел, который открыть сразу (нажатие на виджет); null — как обычно. */
    openRoute: String? = null,
    onRouteOpened: () -> Unit = {}
) {
    val navController = rememberNavController()
    LaunchedEffect(openRoute) {
        if (openRoute != null) {
            navController.navigateTopLevel(openRoute)
            onRouteOpened()
        }
    }
    // кнопка «Новая тренировка» на главной сразу открывает окно на вкладке тренировок
    var openNewTraining by remember { mutableStateOf(false) }

    // Новый рекорд празднуется один раз; первое обновление только запоминает текущие значения
    val records by viewModel.records.collectAsState()
    var celebrated by remember(viewModel) { mutableStateOf<RecordSummary?>(null) }
    LaunchedEffect(viewModel, records) {
        viewModel.detectPersonalBest(records)?.let { celebrated = it }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val currentTop = TopLevelDestination.entries.firstOrNull { top ->
        destination?.hierarchy?.any { it.route == top.route } == true
    }
    val showNavigation = currentTop != null
    val isWide = LocalConfiguration.current.screenWidthDp >= 600

    val onSelectTab: (TopLevelDestination) -> Unit = { navController.navigateTopLevel(it.route) }
    val onNavigate: (String) -> Unit = { route ->
        // разделы нижней панели открываются как вкладки, внутренние экраны (попадания на разбеге) — поверх
        if (TopLevelDestination.entries.any { it.route == route }) navController.navigateTopLevel(route)
        else navController.navigate(route) { launchSingleTop = true }
    }
    val onOpenProfile: () -> Unit = {
        navController.navigate(Routes.PROFILE) { launchSingleTop = true }
    }
    val onOpenSettings: () -> Unit = {
        navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
    }

    // подсказки: подсветка элементов; обучение идёт по разделам и само открывает нужный экран
    val coach = remember { CoachController() }
    val currentRoute = destination?.route
    LaunchedEffect(coach.current, coach.navigates) {
        val step = coach.current ?: return@LaunchedEffect
        if (coach.navigates && currentRoute != step.route) {
            if (TopLevelDestination.entries.any { it.route == step.route }) navController.navigateTopLevel(step.route)
            else navController.navigate(step.route) { launchSingleTop = true }
        }
    }
    val finishTour: () -> Unit = { if (viewModel.finishTutorial()) onSwitchDiary(false) }
    val showTour: (Int) -> Unit = { start ->
        coach.show(HelpTopic.tour, start, navigates = true, onStep = { viewModel.saveTutorialStep(it) }, onFinish = finishTour)
    }
    // обучение идёт на демо-дневнике: если открыт свой, сначала переключаемся, и обучение продолжится после перезапуска экрана
    val startTour: () -> Unit = { if (viewModel.beginTutorial(isDemo)) onSwitchDiary(true) else showTour(0) }
    LaunchedEffect(Unit) { if (viewModel.tutorialActive) showTour(viewModel.tutorialStep) }
    var showWelcome by remember { mutableStateOf(!viewModel.tutorialSeen && !viewModel.tutorialActive) }

    CompositionLocalProvider(LocalCoach provides coach, LocalOpenSettings provides onOpenSettings) {
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                // Полоса демо-режима всегда на виду, чтобы демо-записи не путали с настоящими
                if (isDemo && coach.current == null) DemoModeBar(onExit = { onSwitchDiary(false) })
                AnimatedVisibility(
                    visible = showNavigation && !isWide,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    AppNavigationBar(current = if (currentTop == TopLevelDestination.CATALOG) TopLevelDestination.HOME else currentTop, onSelect = onSelectTab)
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            if (showNavigation && isWide) {
                AppNavigationRail(current = if (currentTop == TopLevelDestination.CATALOG) TopLevelDestination.HOME else currentTop, onSelect = onSelectTab)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.TopCenter
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize(),
                    enterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                    exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                    popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                    popExitTransition = { fadeOut(tween(TAB_EXIT_MS)) }
                ) {
                    composable(Routes.HOME) {
                        DiaryScreen(
                            viewModel = viewModel,
                            onNavigate = onNavigate,
                            onOpenProfile = onOpenProfile,
                            onNewTraining = {
                                openNewTraining = true
                                navController.navigateTopLevel(Routes.TRAININGS)
                            }
                        )
                    }
                    composable(Routes.TRAININGS) {
                        TrainingsScreen(
                            viewModel = viewModel,
                            onOpenProfile = onOpenProfile,
                            openNewTraining = openNewTraining,
                            onNewTrainingOpened = { openNewTraining = false }
                        )
                    }
                    composable(Routes.COMPETITIONS) {
                        CompetitionsScreen(viewModel = viewModel, onOpenProfile = onOpenProfile)
                    }
                    composable(Routes.RECORDS) {
                        ResultsScreen(viewModel = viewModel, onOpenProfile = onOpenProfile)
                    }
                    composable(Routes.CATALOG) {
                        CatalogScreen(viewModel = viewModel, onOpenProfile = onOpenProfile)
                    }
                    composable(Routes.ANALYTICS) {
                        AnalyticsScreen(
                            viewModel = viewModel,
                            onOpenProfile = onOpenProfile,
                            onOpenPeriodTotals = { navController.navigate(Routes.PERIOD_TOTALS) { launchSingleTop = true } },
                            onOpenVisualization = { navController.navigate(Routes.VISUALIZATION) { launchSingleTop = true } },
                            onOpenPreparation = { navController.navigate(Routes.PREPARATION) { launchSingleTop = true } },
                            onOpenAssistant = { navController.navigate(Routes.ASSISTANT) { launchSingleTop = true } },
                            onOpenRunUp = { navController.navigate(Routes.RUNUP) { launchSingleTop = true } }
                        )
                    }
                    composable(Routes.PERIOD_TOTALS) {
                        PeriodTotalsScreen(viewModel, onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = Routes.RUNUP,
                        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(250)) + fadeIn(tween(250)) },
                        exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                        popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(250)) + fadeOut(tween(250)) }
                    ) {
                        RunUpScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = Routes.PREPARATION,
                        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(250)) + fadeIn(tween(250)) },
                        exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                        popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(250)) + fadeOut(tween(250)) }
                    ) {
                        PreparationScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = Routes.ASSISTANT,
                        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(250)) + fadeIn(tween(250)) },
                        exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                        popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(250)) + fadeOut(tween(250)) }
                    ) {
                        AssistantScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onNavigate = { route ->
                                if (TopLevelDestination.entries.any { it.route == route }) navController.navigateTopLevel(route)
                                else navController.navigate(route) { launchSingleTop = true }
                            }
                        )
                    }
                    composable(
                        route = Routes.VISUALIZATION,
                        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(250)) + fadeIn(tween(250)) },
                        exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                        popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(250)) + fadeOut(tween(250)) }
                    ) {
                        VisualizationScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                    }
                    composable(
                        route = Routes.PROFILE,
                        // Профиль — «push»-экран: въезжает справа, назад — уезжает вправо
                        enterTransition = {
                            slideIntoContainer(
                                AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = tween(250)
                            ) + fadeIn(tween(250))
                        },
                        exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                        popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                        popExitTransition = {
                            slideOutOfContainer(
                                AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = tween(250)
                            ) + fadeOut(tween(250))
                        }
                    ) {
                        ProfileScreen(
                            viewModel = viewModel,
                            isDemo = isDemo,
                            onSwitchDiary = onSwitchDiary,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = Routes.SETTINGS,
                        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(250)) + fadeIn(tween(250)) },
                        exitTransition = { fadeOut(tween(TAB_EXIT_MS)) },
                        popEnterTransition = { fadeIn(tween(TAB_ENTER_MS)) },
                        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(250)) + fadeOut(tween(250)) }
                    ) {
                        SettingsScreen(
                            viewModel = viewModel,
                            isDemo = isDemo,
                            onBack = { navController.popBackStack() },
                            onStartTutorial = startTour,
                            onOpenTopic = { topic -> coach.show(topic.tourSteps, navigates = true) },
                            onLeaveDemo = { onSwitchDiary(false) },
                            onOpenDemo = { onSwitchDiary(true) }
                        )
                    }
                }
            }
        }
    }
    CoachLayer(coach)
    }
    }

    celebrated?.let { record ->
        RecordCelebration(record = record, onDismiss = { celebrated = null })
    }

    // при первом входе предлагаем обучение; отказаться можно, пройти — позже в настройках
    if (showWelcome) {
        WelcomeDialog(
            onStart = {
                showWelcome = false
                startTour()
            },
            onSkip = {
                showWelcome = false
                viewModel.skipTutorial()
            }
        )
    }
}

/** Тонкая полоса над навигацией: открыт демо-дневник, одно нажатие — вернуться к своим данным. */
@Composable
private fun DemoModeBar(onExit: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = "Демо-режим: данные для примера",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )
            TextButton(onClick = onExit) { Text("Мои данные") }
        }
    }
}

/** Плавающая панель: цветная подложка перетекает к выбранной вкладке, нажатие отдаётся лёгкой вибрацией. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AppNavigationBar(
    current: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit
) {
    val items = TopLevelDestination.entries.filterNot { it == TopLevelDestination.CATALOG }
    androidx.compose.material3.NavigationBar(
        modifier = Modifier.fillMaxWidth().coachTarget("nav"),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        items.forEach { item ->
            val selected = item == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item) },
                icon = {
                    Icon(if (selected) item.selectedIcon else item.icon,
                        contentDescription = if (selected) null else item.label)
                },
                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                alwaysShowLabel = false
            )
        }
    }
}

/** На планшетах и в ландшафте нижняя панель заменяется боковой навигацией. */
@Composable
private fun AppNavigationRail(
    current: TopLevelDestination?,
    onSelect: (TopLevelDestination) -> Unit
) {
    NavigationRail(modifier = Modifier.coachTarget("nav"), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TopLevelDestination.entries.filterNot { it == TopLevelDestination.CATALOG }.forEach { item ->
                val selected = item == current
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelect(item) },
                    icon = {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.icon,
                            contentDescription = null
                        )
                    },
                    label = { Text(text = item.label, style = MaterialTheme.typography.labelMedium) },
                    alwaysShowLabel = true,
                    colors = NavigationRailItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
