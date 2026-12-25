package com.teamfund.manager

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.Chevron
import com.teamfund.manager.core.designsystem.Lime
import com.teamfund.manager.core.designsystem.OnLime
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.designsystem.TeamFundTheme
import com.teamfund.manager.core.navigation.AppNavigation
import com.teamfund.manager.core.navigation.Routes
import com.teamfund.manager.core.navigation.TeamFundNavigationBar
import com.teamfund.manager.core.navigation.topLevelRoutes
import com.teamfund.manager.core.util.AppLog
import com.teamfund.manager.feature.team.TeamViewModel
import com.teamfund.manager.update.AppUpdateController
import com.teamfund.manager.update.UpdateSheet
import kotlinx.coroutines.flow.collectLatest
import java.time.Duration
import java.time.Instant

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The launch picture must not show behind the app or during a keyboard resize.
        window.setBackgroundDrawableResource(R.color.app_background)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) finishSplashAnimation()

        val container = (application as TeamFundApplication).appContainer
        val updates = AppUpdateController(this)
        setContent {
            val themeMode by container.userPreferencesRepository.themeModeFlow.collectAsStateWithLifecycle(initialValue = "SYSTEM")
            val isDarkTheme = when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> isSystemInDarkTheme()
            }
            val teamViewModel: TeamViewModel = viewModel(
                factory = TeamViewModel.Factory(container.repository, container.userPreferencesRepository, container.backupManager)
            )
            val state by teamViewModel.state.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val entry by navController.currentBackStackEntryAsState()
            val route = entry?.destination?.route
            // The route is a pattern such as "player/{playerId}", so no record is logged.
            LaunchedEffect(route) { if (route != null) AppLog.i("Screen: $route") }
            val hasNoTeam = !state.isLoading && state.team == null
            // The welcome screen puts the dark board under the status bar in both themes.
            val darkBehindStatusBar = isDarkTheme || (hasNoTeam && route == Routes.TEAM)

            SideEffect {
                enableEdgeToEdge(statusBarStyle = barStyle(darkBehindStatusBar), navigationBarStyle = barStyle(isDarkTheme))
            }

            TeamFundTheme(darkTheme = isDarkTheme) {
                var adding by rememberSaveable { mutableStateOf(false) }
                val snackbar = remember { SnackbarHostState() }
                LaunchedEffect(teamViewModel) {
                    teamViewModel.messages.collectLatest { message ->
                        val result = snackbar.showSnackbar(
                            message.text,
                            actionLabel = if (message.undo != null) "Undo" else null,
                            duration = if (message.undo != null) SnackbarDuration.Long else SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) teamViewModel.undo(message)
                    }
                }
                val showBar = route in topLevelRoutes && state.team != null
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { if (showBar) MessageBar(snackbar) },
                    bottomBar = {
                        if (showBar) {
                            TeamFundNavigationBar(
                                route,
                                onNavigate = { tab ->
                                    navController.navigate(tab) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onAdd = { adding = true }
                            )
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                        AppNavigation(navController, container, teamViewModel)
                        // Other screens keep their buttons at the bottom, so the message goes under the title.
                        if (!showBar) MessageBar(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp))
                    }
                }
                // Only on the main tabs, so a half-filled form is never interrupted.
                if (route in topLevelRoutes && !adding) {
                    val update by updates.state.collectAsStateWithLifecycle()
                    UpdateSheet(update, updates::download, updates::restart, updates::later)
                }
                if (adding) {
                    AddSheet({ adding = false }) { target ->
                        adding = false
                        navController.navigate(target)
                    }
                }
            }
        }
    }

    private fun barStyle(dark: Boolean) = if (dark) {
        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    } else {
        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.BLACK)
    }

    /** The system drops the splash as soon as the app has drawn; let the mark finish, then fade it out. */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun finishSplashAnimation() {
        splashScreen.setOnExitAnimationListener { splash ->
            val end = splash.iconAnimationStart?.plus(splash.iconAnimationDuration ?: Duration.ZERO)
            val left = end?.let { Duration.between(Instant.now(), it).toMillis() } ?: 0L
            splash.animate().alpha(0f).setStartDelay(left.coerceIn(0L, 700L)).setDuration(120L).withEndAction(splash::remove)
        }
    }
}

@Composable
private fun MessageBar(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) {
        Snackbar(it, shape = MaterialTheme.shapes.small, containerColor = Lime, contentColor = OnLime, actionColor = OnLime)
    }
}

@Composable
private fun AddSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AppSheet("What happened?", onDismiss) {
        Column {
            RuledRow("We spent money", "Ground, balls, umpire, transport", { onPick(Routes.spent()) }, 72.dp) { Chevron() }
            RuledRow("New match", "Opponent, date and ground", { onPick(Routes.match()) }, 72.dp) { Chevron() }
            RuledRow("New player", "A name is enough", { onPick(Routes.editPlayer()) }, 72.dp) { Chevron() }
        }
    }
}
