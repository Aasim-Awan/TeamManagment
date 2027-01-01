package com.teamfund.manager.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.captureRoboImage
import com.teamfund.manager.MainActivity
import com.teamfund.manager.TeamFundApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The main path a new user takes, through the real screens: set up a team, share a cost, mark it
 * paid, undo, finish a match. Pictures go to build/ui-check with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val repository get() = (compose.activity.application as TeamFundApplication).appContainer.repository

    @Test fun setUpShareCostPayAndFinishMatch() {
        val preferences = (compose.activity.application as TeamFundApplication).appContainer.userPreferencesRepository
        runBlocking {
            repository.clearAllData()
            preferences.clearActiveTeamId()
            preferences.clearPayAccounts()
            preferences.setMessageLanguage(com.teamfund.manager.core.util.MessageLanguage.ENGLISH)
            preferences.setThemeMode("LIGHT")
        }
        await("Know who has paid", substring = true)
        capture("01-welcome")
        tapTag("welcome_start")
        await("Step 1 of 2")
        type("team_name", "Northside Cricket")
        capture("02-team")
        tapTag("team_next")
        await("Step 2 of 2")
        listOf("Bilal Khan", "Danish Ali", "Evan Price").forEach {
            type("new_player_name", it)
            tapTag("add_player_name")
        }
        // Left in the box on purpose: it must still become a player.
        type("new_player_name", "George Hill")
        capture("03-players")
        tapTag("team_create")
        await("no charges yet", substring = true)
        capture("04-team-empty")

        tapTag("nav_Add")
        await("What happened?")
        capture("05-add")
        tap("We spent money", last = true)
        await("Enter the amount.")
        compose.onNodeWithTag("expense_amount").assertIsFocused()
        type("expense_amount", "80")
        await("4 players are charged", substring = true)
        capture("06-spent")
        tapTag("save_expense")
        await("Still to pay")
        assertEquals(8000L, owed())
        capture("07-owing")

        tapTag("mark_paid_Bilal Khan")
        await("Bilal paid", substring = true)
        await("Undo")
        assertEquals(6000L, owed())
        capture("08-paid")
        tap("Undo")
        compose.waitUntil(20000) { owed() == 8000L }
        tapTag("mark_paid_Bilal Khan")
        compose.waitUntil(20000) { owed() == 6000L }

        tap("Danish Ali")
        await("What for")
        capture("09-player")
        tap("Remind")
        await("Danish's mobile number")
        type("chat_phone", "07700 900123")
        await("Start with + and the country code.")
        capture("09a-remind-phone")
        compose.onNodeWithTag("chat_phone").performTextReplacement("+44 7700 900123")
        tapTag("save_phone")
        await("opens with this message", substring = true)
        await("Not in the message")
        tap("Add", exact = true)
        await("Bank or app")
        type("pay_service", "PayPal")
        type("pay_number", "northside@example.com")
        type("pay_holder", "Adam Cole")
        await("In your messages")
        capture("09b-pay-to")
        tapTag("save_pay_to")
        await("Pay to PayPal northside@example.com (Adam Cole).", substring = true)
        await("Hi Danish, you have $20 to pay for Northside Cricket.", substring = true)
        capture("09c-remind")
        tapTag("choice_Roman Urdu")
        await("Salam Danish, Northside Cricket ke $20 baqi hain.", substring = true)
        capture("09d-remind-urdu")
        tapTag("open_chat")
        with(startedIntent()) {
            assertEquals("com.whatsapp", `package`)
            assertEquals("wa.me", data?.host)
            assertEquals("/447700900123", data?.path)
            assertTrue(data?.getQueryParameter("text").orEmpty().startsWith("Salam Danish"))
        }
        tapTag("top_bar_back_button")
        await("What for")
        tap("Add a fine or charge")
        await("Charge Danish")
        type("charge_amount", "5")
        capture("10-charge")
        tapTag("add_charge")
        compose.waitUntil(20000) { owed() == 6500L }
        tap("Other amount")
        await("Danish Ali paid")
        type("payment_amount", "30")
        await("comes off the next charge", substring = true)
        capture("11-amount")
        tapTag("save_payment")
        await("What for", gone = true)
        assertEquals(4000L, owed())
        capture("12-player-ahead")
        tap("Paid", substring = true, last = true)
        await("What it covers")
        capture("13-payment")
        tapTag("change_record")
        await("Change payment")
        compose.onNodeWithTag("record_amount").performTextReplacement("10")
        await("After this change")
        capture("14-change")
        tapTag("save_record")
        compose.waitUntil(20000) { owed() == 5500L }
        await("Remove payment")
        tapTag("remove_record")
        await("Use this only", substring = true)
        capture("15-remove")
        tapTag("confirm_remove")
        compose.waitUntil(20000) { owed() == 6500L }
        await("What for")
        tapTag("top_bar_back_button")

        await("Paid up")
        tap("Share list")
        await("Share with the team")
        capture("15a-share-picture")
        // Without the record flag nothing is drawn here, and the picture is made from what was drawn.
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            val node = android.graphics.RenderNode("draw").apply { setPosition(0, 0, view.width, view.height) }
            view.draw(node.beginRecording())
            node.endRecording()
        }
        tapTag("share_picture")
        val picture = java.io.File(compose.activity.cacheDir, "team-list.png")
        compose.waitUntil(20000) { shadowOf(compose.activity.application).peekNextStartedActivity() != null }
        startedIntent()
        assertTrue(picture.length() > 0)
        picture.copyTo(java.io.File("build/ui-check/15b-picture-file.png"), overwrite = true)
        tap("Totals only")
        capture("15c-share-totals")
        tapTag("choice_Text")
        await("players de chuke hain", substring = true)
        tap("Who owes what")
        await("*Baqi hain*", substring = true)
        capture("15d-share-text")
        tapTag("top_bar_back_button")
        await("Paid up")
        tapTag("nav_Matches")
        await("No matches yet.")
        tap("New match")
        await("Against")
        type("match_opponent", "Riverside")
        type("match_ground", "Central Park")
        capture("16-new-match")
        tapTag("save_match")
        await("Coming up")
        capture("17-matches")
        tap("Riverside")
        await("Finish match")
        tap("Finish match")
        await("Who played?")
        tapTag("choice_Won")
        type("our_score", "142/6")
        type("their_score", "138/9")
        tapTag("choice_Evan Price")
        compose.onNodeWithTag("match_fee").performTextReplacement("15")
        compose.onNodeWithTag("ground_fee").performTextReplacement("30")
        await("3 players will owe \$25 each.")
        capture("18-finish")
        tapTag("finish_match")
        await("We won")
        assertEquals(6500L + 7500L, owed())
        capture("19-result")
        // A renamed ground cost belongs to the user: editing the match must neither count nor change it.
        val ground = runBlocking {
            repository.getExpensesFlow(repository.getAllTeamsFlow().first().first().id).first().first { it.matchId != null }
        }
        runBlocking { repository.saveExpenseWithShares(ground.copy(title = "Pitch"), ground.shares) }
        tap("Edit")
        await("3 players, \$15 each.")
        capture("19b-edit-result")
        tapTag("finish_match")
        await("We won")
        assertEquals(6500L + 7500L, owed())
        assertEquals(3000L, runBlocking { repository.getMatchById(ground.matchId!!) }!!.groundFeeMinorUnits)
        tap("Add player stats")
        await("Save stats")
        capture("20-stats")
        tapTag("top_bar_back_button")
        await("We won")
        tapTag("top_bar_back_button")
        await("Played")

        tapTag("nav_History")
        await("Filter")
        capture("21-history")
        tapTag("filter_button")
        await("Show entries")
        capture("22-filter")
        tap("Show entries")
        tapTag("choice_Totals")
        await("Where it went")
        capture("23-totals")
        tapTag("choice_Entries")
        await("Filter")
        tap("Ground", exact = true)
        await("Still to pay")
        capture("24-cost")
        tap("Edit")
        await("Change expense")
        capture("25-change-expense")
        tapTag("top_bar_back_button")
        await("Remove this expense")
        tapTag("top_bar_back_button")
        await("Filter")

        tapTag("nav_Team")
        await("Still to pay")
        tapTag("settings_button")
        await("Delete everything")
        capture("26-settings")
        tap("Monthly dues")
        await("Nothing is charged", substring = true)
        type("dues_amount", "20")
        capture("27-dues")
        tapTag("save_dues")
        await("Delete everything")
        tap("Season")
        await("Start new season")
        capture("28-seasons")
        tapTag("top_bar_back_button")
        await("Delete everything")
        tap("Kit")
        await("Add item")
        type("kit_name", "Match balls")
        tapTag("add_kit")
        await("Match balls")
        capture("29-kit")
        tapTag("top_bar_back_button")
        await("Delete everything")
        tap("Help")
        await("Oldest first")
        capture("30-rules")
        tapTag("top_bar_back_button")
        await("Delete everything")
        await("PayPal northside@example.com")
        tapTag("choice_Dark")
        capture("31-settings-dark")
        tapTag("top_bar_back_button")
        await("Still to pay")
        assertTrue(compose.onAllNodesWithText("Monthly dues for", substring = true).fetchSemanticsNodes().isEmpty())
        // New dues first ask next month; move the date back to check charging.
        runBlocking {
            val id = repository.getAllTeamsFlow().first().first().id
            val dues = repository.getDueSchedulesFlow(id).first().first()
            repository.saveDueSchedule(dues.copy(nextDueDate = 0L))
        }
        await("Monthly dues for", substring = true)
        capture("32-team-dark")
        val before = owed()
        tapTag("prompt_Charge")
        compose.waitUntil(20000) { owed() == before + 8000L }
        tapTag("settings_button")
        await("Delete everything")
        val teamId = runBlocking { repository.getAllTeamsFlow().first().first().id }
        assertTrue(runBlocking { preferences.payAccountFlow(teamId).first() } != null)
        val backup = java.io.File(compose.activity.filesDir, "flow-backup.zip")
        tap("Back up")
        pickFile(backup)
        // An earlier test in this process may have left a date, so "Last backup" alone proves nothing.
        await("Backup saved")
        await("Last backup", substring = true)
        assertTrue(backup.length() > 0)
        val owedAtBackup = owed()
        capture("32a-settings-backup")
        tap("Delete everything")
        await("This cannot be undone", substring = true)
        capture("33-delete")
        tapTag("confirm_remove")
        await("Know who has paid", substring = true)
        assertEquals("the payment account is deleted too", null, runBlocking { preferences.payAccountFlow(teamId).first() })
        capture("34-welcome-restore")
        tap("Restore a backup")
        pickFile(backup)
        await("Restore this backup?")
        capture("35-restore")
        tap("Restore", exact = true)
        await("Still to pay")
        assertEquals(owedAtBackup, owed())
        assertTrue(runBlocking { preferences.payAccountFlow(teamId).first() } != null)

        tapTag("mark_paid_Evan Price")
        compose.waitUntil(20000) { owed() < owedAtBackup }
        val owedLater = owed()
        tapTag("settings_button")
        await("Restore a backup")
        tap("Restore a backup")
        pickFile(backup)
        await("Replace everything?")
        capture("36-replace")
        tapTag("confirm_remove")
        compose.waitUntil(20000) { owed() == owedAtBackup }
        await("Backup restored")
        capture("37-restored")
        tapTag("settings_button")
        await("Go back to before the restore")
        tap("Go back to before the restore")
        await("Replace everything?")
        tapTag("confirm_remove")
        compose.waitUntil(20000) { owed() == owedLater }
        backup.delete()
        runBlocking { preferences.setThemeMode("SYSTEM") }
    }

    /** What the players owe, worked out from the stored records. */
    private fun owed(): Long = runBlocking {
        val team = repository.getAllTeamsFlow().first().first()
        val expenses = repository.getExpensesFlow(team.id).first()
        com.teamfund.manager.domain.usecase.CalculatePlayerBalancesUseCase().execute(
            repository.getAllPlayersFlow(team.id).first(), repository.getContributionsFlow(team.id).first(), expenses,
            expenses.flatMap { it.shares }, repository.getSettlementsFlow(team.id).first(), repository.getFinesForTeamFlow(team.id).first()
        ).sumOf { it.amountTeamShouldCollectMinorUnits }
    }

    /** Answers the system file picker that the last tap opened. */
    private fun pickFile(file: java.io.File) {
        val shadow = shadowOf(compose.activity)
        compose.waitUntil(20000) { shadow.peekNextStartedActivityForResult() != null }
        val request = shadow.nextStartedActivityForResult.intent
        startedIntent()
        compose.runOnUiThread {
            shadow.receiveResult(request, android.app.Activity.RESULT_OK, android.content.Intent().setData(android.net.Uri.fromFile(file)))
        }
        compose.waitForIdle()
    }

    private fun startedIntent() = shadowOf(compose.activity.application).nextStartedActivity

    private fun await(text: String, substring: Boolean = false, gone: Boolean = false) {
        compose.waitUntil("\"$text\" ${if (gone) "gone" else "shown"}", 20000) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isEmpty() == gone
        }
        compose.waitForIdle()
    }

    private fun tapTag(tag: String) {
        compose.waitUntil("tag $tag", 20000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun tap(text: String, substring: Boolean = true, last: Boolean = false, exact: Boolean = false) {
        val nodes = compose.onAllNodes(hasText(text, substring = substring && !exact) and androidx.compose.ui.test.hasClickAction())
        (if (last) nodes.onLast() else nodes.onFirst()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun type(tag: String, text: String) {
        compose.onNodeWithTag(tag).performTextInput(text)
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        // Sheets are separate windows, so the last root is the one on top.
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureRoboImage("build/ui-check/$name.png")
    }
}
