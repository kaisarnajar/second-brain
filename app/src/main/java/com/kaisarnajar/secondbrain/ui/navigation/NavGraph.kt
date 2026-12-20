package com.kaisarnajar.secondbrain.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.components.DockHeight
import com.kaisarnajar.secondbrain.ui.components.DockItem
import com.kaisarnajar.secondbrain.ui.components.FloatingDock
import com.kaisarnajar.secondbrain.ui.components.LocalDockInset
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kaisarnajar.secondbrain.ui.screens.AskScreen
import com.kaisarnajar.secondbrain.ui.theme.Motion
import com.kaisarnajar.secondbrain.ui.screens.NoteEditorScreen
import com.kaisarnajar.secondbrain.ui.screens.NotesScreen
import com.kaisarnajar.secondbrain.ui.screens.SettingsScreen
import com.kaisarnajar.secondbrain.ui.screens.ModelSetupScreen
import com.kaisarnajar.secondbrain.ui.screens.WelcomeScreen
import com.kaisarnajar.secondbrain.viewmodel.ModelSetupViewModel
import com.kaisarnajar.secondbrain.viewmodel.NotesViewModel

object Screen {
    const val NotesList = "notes_list"
    const val NoteEditor = "note_editor"
    const val Ask = "ask"
    const val Settings = "settings"
    const val Welcome = "welcome"
    const val ModelSetup = "model_setup"
}

private val tabs = listOf(
    DockItem(Screen.NotesList, "Notes", Icons.Outlined.Description, Icons.Filled.Description),
    DockItem(Screen.Ask, "Ask", Icons.AutoMirrored.Outlined.Chat, Icons.AutoMirrored.Filled.Chat),
    DockItem(Screen.Settings, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecondBrainNavGraph(
    navController: NavHostController = rememberNavController(),
    notesViewModel: NotesViewModel = hiltViewModel(),
    showWelcome: Boolean = false,
    quickAction: QuickAction? = null,
    onQuickActionDone: () -> Unit = {}
) {
    // Decided once: finishing the welcome changes showWelcome, and a new start screen would reset navigation.
    val startDestination = remember { if (showWelcome) Screen.Welcome else Screen.NotesList }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // Hidden while typing, so text fields sit right above the keyboard.
    val showBottomBar = tabs.any { it.route == currentDestination?.route } && !WindowInsets.isImeVisible

    val dockInset = if (showBottomBar) {
        DockHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }

    // From the widget or a long-press shortcut. Waits while the welcome screen is up.
    LaunchedEffect(quickAction, currentDestination?.route) {
        val action = quickAction ?: return@LaunchedEffect
        val route = currentDestination?.route ?: return@LaunchedEffect
        if (route == Screen.Welcome) return@LaunchedEffect
        val goToTab: (String) -> Unit = { tab ->
            navController.navigate(tab) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        when (action) {
            QuickAction.NEW_NOTE -> {
                goToTab(Screen.NotesList)
                navController.navigate("${Screen.NoteEditor}?isEdit=true")
            }
            QuickAction.VOICE_NOTE -> {
                goToTab(Screen.NotesList)
                notesViewModel.requestVoiceNote()
            }
            QuickAction.ASK -> goToTab(Screen.Ask)
        }
        onQuickActionDone()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
      Box(Modifier.fillMaxSize()) {
       CompositionLocalProvider(LocalDockInset provides dockInset) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            // Tabs cross-fade; a note slides in from the right and back out.
            // Compose scales these with the system "animation speed" setting, so they turn off with "Remove animations".
            enterTransition = { Motion.tabEnter },
            exitTransition = { Motion.tabExit },
            popEnterTransition = { Motion.popEnter },
            popExitTransition = { Motion.tabExit },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.NotesList) {
                NotesScreen(
                    viewModel = notesViewModel,
                    onNavigateToEditor = { noteId, isEdit ->
                        if (noteId != null && noteId > 0) {
                            navController.navigate("${Screen.NoteEditor}?noteId=$noteId&isEdit=$isEdit")
                        } else {
                            navController.navigate("${Screen.NoteEditor}?isEdit=true")
                        }
                    }
                )
            }

            composable(Screen.Welcome) {
                WelcomeScreen(
                    onContinue = { setUpAi ->
                        navController.navigate(Screen.NotesList) {
                            popUpTo(Screen.Welcome) { inclusive = true }
                        }
                        if (setUpAi) navController.navigate(Screen.ModelSetup)
                    }
                )
            }

            composable(
                route = "${Screen.ModelSetup}?${ModelSetupViewModel.ARG_MODEL_ID}={${ModelSetupViewModel.ARG_MODEL_ID}}",
                arguments = listOf(
                    navArgument(ModelSetupViewModel.ARG_MODEL_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                ),
                enterTransition = { Motion.pushEnter },
                exitTransition = { Motion.pushExit },
                popExitTransition = { Motion.popExit }
            ) {
                ModelSetupScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.Ask) {
                AskScreen(
                    onOpenModelSetup = { navController.navigate(Screen.ModelSetup) },
                    onOpenNote = { id -> navController.navigate("${Screen.NoteEditor}?noteId=$id&isEdit=false") }
                )
            }

            composable(Screen.Settings) {
                SettingsScreen(
                    onOpenModelSetup = { id ->
                        navController.navigate("${Screen.ModelSetup}?${ModelSetupViewModel.ARG_MODEL_ID}=$id")
                    }
                )
            }

            composable(
                route = "${Screen.NoteEditor}?noteId={noteId}&isEdit={isEdit}",
                enterTransition = { Motion.pushEnter },
                exitTransition = { Motion.pushExit },
                popExitTransition = { Motion.popExit },
                arguments = listOf(
                    navArgument("noteId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("isEdit") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                val noteIdArg = entry.arguments?.getLong("noteId")
                val isEditArg = entry.arguments?.getBoolean("isEdit") ?: false
                val noteId = if (noteIdArg != null && noteIdArg > 0) noteIdArg else null

                NoteEditorScreen(
                    noteId = noteId,
                    initialIsEditing = isEditArg,
                    viewModel = notesViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNote = { id -> navController.navigate("${Screen.NoteEditor}?noteId=$id&isEdit=false") },
                    onAskAbout = { note ->
                        notesViewModel.askAbout(note)
                        navController.navigate(Screen.Ask) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
       }
        AnimatedVisibility(
            visible = showBottomBar,
            enter = Motion.dockEnter,
            exit = Motion.dockExit,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            FloatingDock(
                items = tabs,
                selectedRoute = tabs.firstOrNull { tab ->
                    currentDestination?.hierarchy?.any { it.route == tab.route } == true
                }?.route,
                onSelect = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNewNote = { navController.navigate("${Screen.NoteEditor}?isEdit=true") }
            )
        }
      }
    }
}
