package com.teamfund.manager.core.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.teamfund.manager.core.common.AppContainer
import com.teamfund.manager.feature.expenses.CostScreen
import com.teamfund.manager.feature.expenses.SpentScreen
import com.teamfund.manager.feature.history.HistoryScreen
import com.teamfund.manager.feature.kit.KitScreen
import com.teamfund.manager.feature.kit.KitViewModel
import com.teamfund.manager.feature.matches.FinishMatchScreen
import com.teamfund.manager.feature.matches.MatchFormScreen
import com.teamfund.manager.feature.matches.MatchesScreen
import com.teamfund.manager.feature.matches.MatchesViewModel
import com.teamfund.manager.feature.matches.ResultScreen
import com.teamfund.manager.feature.matches.StatsScreen
import com.teamfund.manager.feature.settings.DuesScreen
import com.teamfund.manager.feature.settings.PayToScreen
import com.teamfund.manager.feature.settings.SeasonsScreen
import com.teamfund.manager.feature.settings.SettingsScreen
import com.teamfund.manager.feature.team.AmountScreen
import com.teamfund.manager.feature.team.CreateTeamScreen
import com.teamfund.manager.feature.team.EditPlayerScreen
import com.teamfund.manager.feature.team.PlayerScreen
import com.teamfund.manager.feature.team.RecordKind
import com.teamfund.manager.feature.team.RecordScreen
import com.teamfund.manager.feature.team.RemindScreen
import com.teamfund.manager.feature.team.RulesScreen
import com.teamfund.manager.feature.team.ShareListScreen
import com.teamfund.manager.feature.team.TeamScreen
import com.teamfund.manager.feature.team.TeamViewModel

private fun id(name: String) = navArgument(name) { type = NavType.LongType }
private fun optionalId(name: String) = navArgument(name) { type = NavType.LongType; defaultValue = 0L }

private fun NavBackStackEntry.id(name: String): Long = arguments?.getLong(name) ?: 0L
private fun NavBackStackEntry.optionalId(name: String): Long? = id(name).takeIf { it != 0L }

@Composable
fun AppNavigation(navController: NavHostController, appContainer: AppContainer, team: TeamViewModel) {
    val matches: MatchesViewModel = viewModel(
        factory = MatchesViewModel.Factory(appContainer.repository, appContainer.userPreferencesRepository)
    )
    val go: (String) -> Unit = { navController.navigate(it) }

    // Leaves [entry] only while it is on top: a double tap, or a save that ends after the user
    // has already gone back, must not close the screen behind it.
    fun leave(entry: NavBackStackEntry) {
        if (navController.currentBackStackEntry == entry) navController.popBackStack()
    }

    fun replace(entry: NavBackStackEntry, route: String) {
        if (navController.currentBackStackEntry != entry) return
        navController.popBackStack()
        navController.navigate(route)
    }

    NavHost(
        navController,
        startDestination = Routes.TEAM,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None }
    ) {
        composable(Routes.TEAM) {
            TeamScreen(
                team,
                onSettings = { go(Routes.SETTINGS) },
                onNewTeam = { go(Routes.START) },
                onShareList = { go(Routes.SHARE_LIST) },
                onPlayer = { go(Routes.player(it)) },
                onSpent = { go(Routes.spent()) },
                onNewMatch = { go(Routes.match()) },
                onNewPlayer = { go(Routes.editPlayer()) },
                onDues = { go(Routes.DUES) }
            )
        }
        composable(Routes.MATCHES) {
            MatchesScreen(
                team,
                onSeasons = { go(Routes.SEASONS) },
                onNewMatch = { go(Routes.match()) },
                onUpcoming = { go(Routes.match(it)) },
                onFinish = { go(Routes.finish(it)) },
                onResult = { go(Routes.result(it)) }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(team, onExpense = { go(Routes.cost(it)) }, onRecord = { kind, id -> go(Routes.record(kind, id)) })
        }

        composable(Routes.START) { entry -> CreateTeamScreen(team, onBack = { leave(entry) }, onCreated = { leave(entry) }) }
        composable(Routes.PLAYER, listOf(id("playerId"))) { entry ->
            val playerId = entry.id("playerId")
            PlayerScreen(
                playerId, team,
                onBack = { leave(entry) },
                onEdit = { go(Routes.editPlayer(playerId)) },
                onAmount = { go(Routes.amount(playerId, it)) },
                onRemind = { go(Routes.remind(playerId)) },
                onExpense = { go(Routes.cost(it)) },
                onRecord = { kind, id -> go(Routes.record(kind, id)) },
                onHistory = { go(Routes.entries(playerId)) }
            )
        }
        composable(Routes.ENTRIES, listOf(id("playerId"))) { entry ->
            HistoryScreen(
                team, onExpense = { go(Routes.cost(it)) }, onRecord = { kind, id -> go(Routes.record(kind, id)) },
                onlyPlayerId = entry.id("playerId"), onBack = { leave(entry) }
            )
        }
        composable(Routes.EDIT_PLAYER, listOf(optionalId("playerId"))) { entry ->
            EditPlayerScreen(
                entry.optionalId("playerId"), team,
                onBack = { leave(entry) },
                onOpenPlayer = { replace(entry, Routes.player(it)) },
                onRemoved = { navController.popBackStack(Routes.TEAM, inclusive = false) }
            )
        }
        composable(Routes.AMOUNT, listOf(id("playerId"), navArgument("toPlayer") { type = NavType.BoolType })) { entry ->
            AmountScreen(
                entry.id("playerId"), entry.arguments?.getBoolean("toPlayer") ?: false, team,
                onBack = { leave(entry) }, onSaved = { leave(entry) }
            )
        }
        composable(Routes.REMIND, listOf(id("playerId"))) { entry ->
            RemindScreen(entry.id("playerId"), team, onBack = { leave(entry) }, onPayTo = { go(Routes.PAY_TO) })
        }
        composable(Routes.SHARE_LIST) { entry -> ShareListScreen(team) { leave(entry) } }
        composable(Routes.PAY_TO) { entry -> PayToScreen(team) { leave(entry) } }
        composable(Routes.RECORD, listOf(id("id"))) { entry ->
            RecordScreen(
                RecordKind.valueOf(entry.arguments?.getString("kind") ?: RecordKind.PAYMENT.name), entry.id("id"), team,
                onBack = { leave(entry) }, onRules = { go(Routes.RULES) }
            )
        }
        composable(Routes.RULES) { entry -> RulesScreen { leave(entry) } }

        composable(Routes.SPENT, listOf(optionalId("matchId"), optionalId("expenseId"))) { entry ->
            SpentScreen(
                entry.optionalId("expenseId"), entry.optionalId("matchId"), team,
                onBack = { leave(entry) }, onSaved = { leave(entry) }
            )
        }
        composable(Routes.COST, listOf(id("expenseId"))) { entry ->
            val expenseId = entry.id("expenseId")
            CostScreen(
                expenseId, team, onBack = { leave(entry) },
                onEdit = { go(Routes.spent(expenseId = expenseId)) }, onPlayer = { go(Routes.player(it)) }
            )
        }
        composable(Routes.MATCH, listOf(optionalId("matchId"))) { entry ->
            MatchFormScreen(
                entry.optionalId("matchId"), team, matches,
                onBack = { leave(entry) },
                onFinish = { replace(entry, Routes.finish(it)) },
                onRemoved = { navController.popBackStack(Routes.MATCHES, inclusive = false) || navController.popBackStack(Routes.TEAM, inclusive = false) }
            )
        }
        composable(Routes.FINISH, listOf(id("matchId"))) { entry ->
            val matchId = entry.id("matchId")
            FinishMatchScreen(
                matchId, team, matches,
                onBack = { leave(entry) },
                onEditFixture = { go(Routes.match(matchId)) },
                onDone = {
                    // Changing a result came from the result screen; finishing one ends on it.
                    if (navController.previousBackStackEntry?.destination?.route == Routes.RESULT) leave(entry)
                    else replace(entry, Routes.result(matchId))
                }
            )
        }
        composable(Routes.RESULT, listOf(id("matchId"))) { entry ->
            val matchId = entry.id("matchId")
            ResultScreen(
                matchId, team, matches,
                onBack = { leave(entry) },
                onEdit = { go(Routes.finish(matchId)) },
                onAddCost = { go(Routes.spent(matchId = matchId)) },
                onExpense = { go(Routes.cost(it)) },
                onStats = { go(Routes.stats(matchId)) }
            )
        }
        composable(Routes.STATS, listOf(id("matchId"))) { entry ->
            StatsScreen(entry.id("matchId"), team, matches) { leave(entry) }
        }

        composable(Routes.SETTINGS) { entry ->
            SettingsScreen(
                team,
                onBack = { leave(entry) },
                onPayTo = { go(Routes.PAY_TO) },
                onDues = { go(Routes.DUES) },
                onSeasons = { go(Routes.SEASONS) },
                onKit = { go(Routes.KIT) },
                onRules = { go(Routes.RULES) },
                onDeleted = { navController.popBackStack(Routes.TEAM, inclusive = false) }
            )
        }
        composable(Routes.DUES) { entry -> DuesScreen(team) { leave(entry) } }
        composable(Routes.SEASONS) { entry -> SeasonsScreen(team) { leave(entry) } }
        composable(Routes.KIT) { entry ->
            val kit: KitViewModel = viewModel(factory = KitViewModel.Factory(appContainer.repository, appContainer.userPreferencesRepository))
            KitScreen(kit) { leave(entry) }
        }
    }
}
