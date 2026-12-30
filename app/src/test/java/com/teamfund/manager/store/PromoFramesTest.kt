package com.teamfund.manager.store

import android.app.Activity
import android.content.Intent
import android.net.Uri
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Real app screens for docs/PROMO_VIDEOS.md, with made-up teams. The amounts are the ones the voices say. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PromoFramesTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** [unit] is what one dollar of the English story is worth in the team's currency. */
    private class Story(val name: String, val team: String, val currency: String, val unit: Long, val account: PayAccount, val phone: String, val players: List<String>)

    private val english = Story("english", "Northside Cricket", "USD", 1, PayAccount("Bank", "0000 1234 5678", "Alex Morgan"), "+44 7700 900101",
        listOf("Alex Morgan", "Sam Patel", "Jordan Lee", "Taylor Brooks", "Casey Ellis", "Riley Khan", "Jamie Fox", "Drew Shah"))
    private val urdu = Story("urdu", "Model Town Cricket", "PKR", 100, PayAccount(PayAccount.BANK, "0000 1234 5678", "Hamza Malik"), "0300 0000000",
        listOf("Hamza Malik", "Bilal Khan", "Danish Ali", "Farhan Shah", "Usman Tariq", "Imran Yousaf", "Kashif Raza", "Zain Ahmed"))

    @Test fun whoStillOwes_english() = whoStillOwes(english, listOf("$100", "$105", "3 of 8 players are paid up"), listOf("$128", "$77", "4 of 8 players are paid up"))
    @Test fun whoStillOwes_urdu() = whoStillOwes(urdu, listOf("10,000", "10,500", "3 of 8 players are paid up"), listOf("12,800", "7,700", "4 of 8 players are paid up"))
    @Test fun splitTheGround_english() = splitTheGround(english, "120", "8 players are charged $15 each", listOf("$80", "$120"))
    @Test fun splitTheGround_urdu() = splitTheGround(urdu, "12000", "1,500 each", listOf("8,000", "12,000"))
    @Test fun theMessage_english() = theMessage(english)
    @Test fun theMessage_urdu() = theMessage(urdu)

    private fun setUp(story: Story, owing: Boolean) {
        val container = (compose.activity.application as TeamFundApplication).appContainer
        val repository = container.repository
        val preferences = container.userPreferencesRepository
        fun money(dollars: Long) = dollars * 100 * story.unit
        runBlocking {
            // The database is shared by every test class in this process.
            repository.clearAllData()
            preferences.clearPayAccounts()
            preferences.setMessageLanguage(MessageLanguage.ENGLISH)
            preferences.setThemeMode("LIGHT")
            val teamId = repository.createTeam(Team(name = story.team, currencyCode = story.currency))
            preferences.setActiveTeamId(teamId)
            preferences.setPayAccount(teamId, story.account)
            val players = story.players.map { repository.addPlayer(Player(teamId = teamId, name = it, phoneNumber = story.phone)) }
            val date = System.currentTimeMillis() - 86_400_000L
            suspend fun cost(title: String, category: ExpenseCategory, count: Int, each: Long) = repository.saveExpenseWithShares(
                Expense(teamId = teamId, title = title, category = category, amountMinorUnits = money(each) * count, date = date),
                players.take(count).map { ExpenseShare(playerId = it, shareAmountMinorUnits = money(each)) }
            )
            // Everyone has paid the month, and the ground when there is one, so the fund has money in it.
            players.forEach {
                repository.addFine(Fine(teamId = teamId, playerId = it, amountMinorUnits = money(25), reason = FineReason.DUES, date = date))
                repository.addContribution(Contribution(teamId = teamId, playerId = it, amountMinorUnits = money(if (owing) 85 else 25), date = date, purpose = ContributionPurpose.GENERAL))
            }
            if (owing) {
                cost("Season ground booking", ExpenseCategory.GROUND, 8, 60)
                cost("Van", ExpenseCategory.TRANSPORT, 4, 15)
                cost("Match balls", ExpenseCategory.BALL, 5, 8)
                repository.addFine(Fine(teamId = teamId, playerId = players[1], amountMinorUnits = money(5), reason = FineReason.LATE, date = date))
            }
        }
    }

    private fun whoStillOwes(story: Story, before: List<String>, after: List<String>) {
        setUp(story, owing = true)
        await("Still to pay")
        before.forEach(::await)
        capture("video1-${story.name}-before")
        tap(compose.onNodeWithTag("mark_paid_${story.players[1]}"), "video1-${story.name}-tap")
        after.forEach(::await)
        capture("video1-${story.name}-after")
    }

    private fun splitTheGround(story: Story, amount: String, each: String, after: List<String>) {
        val name = "video2-${story.name}"
        setUp(story, owing = false)
        await("All 8 players are paid up")
        capture("$name-1-team")
        tap(compose.onNodeWithTag("nav_Add"), "$name-add")
        await("What happened?")
        compose.onNodeWithText("We spent money").performClick()
        await("Enter the amount.")
        capture("$name-2-empty")
        compose.onNodeWithTag("expense_amount").performTextInput(amount)
        await(each)
        capture("$name-3-typed")
        locate(compose.onAllNodesWithText("Ground").onFirst(), "$name-ground")
        locate(compose.onAllNodesWithText("Everyone").onFirst(), "$name-everyone")
        locate(compose.onAllNodesWithText(each, substring = true).onFirst(), "$name-each")
        tap(compose.onNodeWithTag("save_expense"), "$name-save")
        after.forEach(::await)
        settle()
        capture("$name-4-saved")
        tap(compose.onNodeWithText("Share list"), "$name-share")
        await("Share picture")
        capture("$name-5-picture")
    }

    private fun theMessage(story: Story) {
        val name = "video3-${story.name}"
        setUp(story, owing = true)
        await("Still to pay")
        compose.onNodeWithText(story.players[1]).performClick()
        await("What for")
        capture("$name-1-player")
        tap(compose.onNodeWithText("Remind"), "$name-remind")
        await("Open the chat")
        capture("$name-2-message")
        tap(compose.onNodeWithText("Roman Urdu"), "$name-language")
        await("Salam")
        capture("$name-3-roman")
        locate(compose.onNodeWithTag("open_chat"), "$name-chat")
        repeat(2) { compose.onNodeWithTag("top_bar_back_button").performClick(); compose.waitForIdle() }
        compose.onNodeWithTag("settings_button").performClick()
        await("Your data")
        compose.onNodeWithText("Restore a backup").performScrollTo()
        capture("$name-4-settings")
        tap(compose.onNodeWithText("Back up"), "$name-backup")
        val file = File(compose.activity.filesDir, "promo-backup.zip")
        val shadow = shadowOf(compose.activity)
        shadow.receiveResult(shadow.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        await("Backup saved")
        await("Last backup")
        capture("$name-5-saved")
        file.delete()
    }

    /** Where to draw the finger and the rings: left, top, right, bottom in pixels. */
    private fun locate(node: SemanticsNodeInteraction, file: String) {
        val b = node.fetchSemanticsNode().boundsInRoot
        File(directory, "$file.txt").writeText("${b.left} ${b.top} ${b.right} ${b.bottom}")
    }

    private fun tap(node: SemanticsNodeInteraction, file: String) {
        locate(node, file)
        node.performClick()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
    }

    private val directory = File("build/promo").apply { mkdirs() }

    private fun await(text: String) {
        compose.waitUntil(20_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        // Let press ripples fade, but keep the message bar.
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(File(directory, "$name.png").absolutePath)
    }
}
