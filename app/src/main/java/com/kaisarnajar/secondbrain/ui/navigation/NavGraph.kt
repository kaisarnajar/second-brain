package com.kaisarnajar.secondbrain.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector
)

private val tabs = listOf(
    TopLevelTab(Screen.NotesList, "Notes", Icons.Filled.Description, Icons.Outlined.Description),
    TopLevelTab(Screen.Ask, "Ask", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    TopLevelTab(Screen.Settings, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecondBrainNavGraph(
    navController: NavHostController = rememberNavController(),
    notesViewModel: NotesViewModel = hiltViewModel(),
    showWelcome: Boolean = false
) {
    // Decided once: finishing the welcome changes showWelcome, and a new start screen would reset navigation.
    val startDestination = remember { if (showWelcome) Screen.Welcome else Screen.NotesList }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // Hidden while typing, so text fields sit right above the keyboard.
    val showBottomBar = tabs.any { it.route == currentDestination?.route } && !WindowInsets.isImeVisible

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    tabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null)
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            // Tabs cross-fade; a note slides in from the right and back out.
            // Compose scales these with the system "animation speed" setting, so they turn off with "Remove animations".
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) },
            modifier = Modifier
                .padding(innerPadding)
                .then(
                    if (showBottomBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                    else Modifier
                )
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
                enterTransition = { slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300)) },
                popExitTransition = { slideOutHorizontally(tween(250)) { it / 4 } + fadeOut(tween(250)) }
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
                enterTransition = {
                    slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(250)) { it / 4 } + fadeOut(tween(250))
                },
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
                    onOpenNote = { id -> navController.navigate("${Screen.NoteEditor}?noteId=$id&isEdit=false") }
                )
            }
        }
    }
}
