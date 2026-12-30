package com.teamfund.manager.store

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.teamfund.manager.MainActivity
import com.teamfund.manager.TeamFundApplication
import com.teamfund.manager.core.util.MessageLanguage
import com.teamfund.manager.core.util.PayAccount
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
@Config(sdk = [35], qualifiers = "w390dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun captureStoreScreens() {
        val container = (compose.activity.application as TeamFundApplication).appContainer
        val repository = container.repository
        val preferences = container.userPreferencesRepository
        val day = 86_400_000L
        // Dates are relative to today so History shows real figures.
        val today = LocalDate.now()
        val date = maxOf(today.withDayOfMonth(1), today.minusDays(1)).atTime(16, 30)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runBlocking {
            // The database is shared by every test class in this process.
            repository.clearAllData()
            preferences.clearPayAccounts()
            preferences.setMessageLanguage(MessageLanguage.ENGLISH)
            preferences.setThemeMode("LIGHT")
            val teamId = repository.createTeam(Team(name = "Northside Cricket", currencyCode = "USD"))
            preferences.setActiveTeamId(teamId)
            preferences.setPayAccount(teamId, PayAccount("Bank", "0000 1234 5678", "Alex Morgan"))
            val players = listOf("Alex Morgan", "Sam Patel", "Jordan Lee", "Taylor Brooks", "Casey Ellis", "Riley Khan", "Jamie Fox", "Drew Shah")
                .mapIndexed { index, name ->
                    repository.addPlayer(Player(teamId = teamId, name = name,
                        // From the range Ofcom keeps for fiction.
                        phoneNumber = "+44 7700 90010$index",
                        role = if (index == 0) PlayerRole.CAPTAIN else PlayerRole.PLAYER))
                }
            fun equal(ids: List<Long>, each: Long) = ids.map { ExpenseShare(playerId = it, shareAmountMinorUnits = each) }
            val seasonId = repository.saveSeason(Season(teamId = teamId, name = "Summer League ${today.year}", startDate = date))
            repository.setActiveSeason(teamId, seasonId)
            repository.saveDueSchedule(DueSchedule(teamId = teamId, name = "Monthly subscription", amountMinorUnits = 2500,
                nextDueDate = today.plusMonths(1).withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
            // Everyone has paid the month and the ground, so the fund has money in it.
            players.forEach {
                repository.addFine(Fine(teamId = teamId, playerId = it, amountMinorUnits = 2500, reason = FineReason.DUES, date = date - 9 * day))
                repository.addContribution(Contribution(teamId = teamId, playerId = it, amountMinorUnits = 8500, date = date - 6 * day, purpose = ContributionPurpose.GENERAL))
            }
            repository.saveExpenseWithShares(Expense(teamId = teamId, title = "Season ground booking",
                category = ExpenseCategory.GROUND, amountMinorUnits = 48000, date = date - 8 * day), equal(players, 6000))
            val matchId = repository.saveMatchWithRoster(
                Match(teamId = teamId, seasonId = seasonId, opponentName = "Valley United", venue = "Central Park", date = date,
                    result = MatchResult.WON, teamScore = "168/5", opponentScore = "142/8", overs = "20"),
                players.map { MatchPlayer(matchId = 0, playerId = it) })
            repository.saveExpenseWithShares(Expense(teamId = teamId, matchId = matchId, title = "Van to Valley United",
                category = ExpenseCategory.TRANSPORT, amountMinorUnits = 6000, date = date), equal(players.take(4), 1500))
            repository.saveExpenseWithShares(Expense(teamId = teamId, matchId = matchId, title = "Match balls",
                category = ExpenseCategory.BALL, amountMinorUnits = 4000, date = date), equal(players.take(5), 800))
            repository.addFine(Fine(teamId = teamId, playerId = players[1], amountMinorUnits = 500, reason = FineReason.LATE, date = date))
        }
        awaitText("Still to pay")
        captureBothThemes("01-team")

        compose.onAllNodesWithText("Sam Patel").onFirst().performClick()
        awaitText("What for")
        capture("05-player")
        clickText("Remind")
        awaitText("Open the chat")
        captureBothThemes("02-remind")
        back()
        awaitText("What for")
        back()
        awaitText("Paid up")

        clickText("Share list")
        awaitText("Share picture")
        capture("04-share")
        back()
        awaitText("Paid up")

        click("nav_Matches")
        awaitText("Played")
        compose.onAllNodesWithText("Valley United").onFirst().performClick()
        awaitText("Share result")
        capture("06-match")
        back()
        awaitText("Played")
        click("nav_History")
        awaitText("Entries")
        click("choice_Totals")
        awaitText("Where it went")
        capture("07-totals")

        click("nav_Team")
        awaitText("Paid up")
        click("nav_Add")
        awaitText("What happened?")
        clickText("We spent money")
        awaitText("Enter the amount.")
        compose.onNodeWithTag("expense_amount").performTextInput("120")
        awaitText("8 players are charged", substring = true)
        capture("03-split")
        back()
        awaitText("Paid up")

        runBlocking { preferences.setThemeMode("DARK") }
        click("settings_button")
        awaitText("Your data")
        compose.onNodeWithText("Restore a backup").performScrollTo()
        capture("08-backup")
    }

    private fun clickText(text: String) = compose.onAllNodesWithText(text).onFirst().performSemanticsAction(SemanticsActions.OnClick)

    private fun click(tag: String) = compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)

    private fun back() = click("top_bar_back_button")

    private fun awaitText(text: String, substring: Boolean = false) {
        compose.waitUntil(20000) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    /** The first two store images show the app in both themes. */
    private fun captureBothThemes(name: String) {
        val preferences = (compose.activity.application as TeamFundApplication).appContainer.userPreferencesRepository
        capture(name)
        runBlocking { preferences.setThemeMode("DARK") }
        capture("$name-dark")
        runBlocking { preferences.setThemeMode("LIGHT") }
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
