package com.teamfund.manager.store

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.teamfund.manager.MainActivity
import com.teamfund.manager.TeamFundApplication
import com.teamfund.manager.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Real application screens, isolated Robolectric storage and fictional records only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun captureStoreScreens() {
        val container = (compose.activity.application as TeamFundApplication).appContainer
        val repository = container.repository
        // Dates are relative to today so History shows real figures.
        val today = LocalDate.now()
        val date = maxOf(today.withDayOfMonth(1), today.minusDays(1)).atTime(16, 30)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runBlocking {
            // The database is shared by every test class in this process.
            repository.clearAllData()
            val teamId = repository.createTeam(Team(name = "Northside Cricket", currencyCode = "USD"))
            container.userPreferencesRepository.setActiveTeamId(teamId)
            container.userPreferencesRepository.setThemeMode("LIGHT")
            val players = listOf("Alex Morgan", "Sam Patel", "Jordan Lee", "Taylor Brooks", "Casey Ellis", "Riley Khan")
                .mapIndexed { index, name ->
                    repository.addPlayer(Player(teamId = teamId, name = name,
                        role = if (index == 0) PlayerRole.CAPTAIN else PlayerRole.PLAYER))
                }
            players.forEach { playerId ->
                repository.addContribution(Contribution(teamId = teamId, playerId = playerId,
                    amountMinorUnits = 8000, date = date - 864000000, purpose = ContributionPurpose.GENERAL))
            }
            fun equal(ids: List<Long>, each: Long) = ids.map { ExpenseShare(playerId = it, shareAmountMinorUnits = each) }
            repository.saveExpenseWithShares(Expense(teamId = teamId, title = "Season ground booking",
                category = ExpenseCategory.GROUND, amountMinorUnits = 30000, date = date - 604800000), equal(players, 8000))
            repository.saveExpenseWithShares(Expense(teamId = teamId, title = "Van to Valley United",
                category = ExpenseCategory.TRANSPORT, amountMinorUnits = 6000, date = date), equal(players.take(4), 1500))
            repository.saveExpenseWithShares(Expense(teamId = teamId, title = "Match balls",
                category = ExpenseCategory.BALL, amountMinorUnits = 3600, paidByPlayerId = players[4], date = date), equal(players, 600))
            players.take(2).forEach {
                repository.addFine(Fine(teamId = teamId, playerId = it, amountMinorUnits = 500, reason = FineReason.LATE, date = date))
            }
            val seasonId = repository.saveSeason(Season(teamId = teamId, name = "Summer League ${today.year}", startDate = date))
            repository.setActiveSeason(teamId, seasonId)
            repository.saveDueSchedule(DueSchedule(teamId = teamId, name = "Monthly subscription", amountMinorUnits = 2500,
                nextDueDate = today.plusMonths(1).withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
            repository.saveMatch(Match(teamId = teamId, seasonId = seasonId, opponentName = "Riverside XI", venue = "Northside Sports Ground", date = date + 172800000))
            repository.saveMatch(Match(teamId = teamId, seasonId = seasonId, opponentName = "City Strikers", venue = "Central Park", date = date + 604800000))
            repository.saveMatch(Match(teamId = teamId, seasonId = seasonId, opponentName = "Valley United", date = date - 604800000,
                result = MatchResult.WON, teamScore = "168/5", opponentScore = "142/8", overs = "20"))
        }
        awaitText("Still to pay")
        capture("01-home")
        compose.onAllNodesWithText("Sam Patel").onFirst().performClick()
        awaitText("What for")
        capture("02-players")
        compose.onAllNodesWithText("Paid a different amount").onFirst().performClick()
        awaitText("Sam Patel paid")
        compose.onNodeWithTag("payment_amount").performTextInput("20")
        capture("08-settlements")
        back()
        awaitText("What for")
        back()
        awaitText("Paid up")
        click("nav_Matches")
        awaitText("Coming up")
        capture("03-matches")
        click("nav_History")
        awaitText("Entries")
        capture("07-all-expenses")
        click("choice_Totals")
        awaitText("Where it went")
        capture("04-reports")
        click("nav_Team")
        awaitText("Paid up")
        click("nav_Add")
        awaitText("What happened?")
        compose.onNodeWithText("We spent money").performSemanticsAction(SemanticsActions.OnClick)
        awaitText("Enter the amount.")
        compose.onNodeWithTag("expense_amount").performTextInput("90")
        capture("05-add-expense")
        back()
        awaitText("Paid up")
        click("settings_button")
        awaitText("Your data")
        capture("06-settings")
    }

    private fun click(tag: String) = compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)

    private fun back() = click("top_bar_back_button")

    private fun awaitText(text: String, substring: Boolean = false) {
        compose.waitUntil(20000) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        // Let press ripples on the clicked tab fade out so they do not appear in store images.
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        val directory = File("../store-assets/raw")
        directory.mkdirs()
        compose.onRoot().captureRoboImage(File(directory, "$name.png").absolutePath)
    }
}
