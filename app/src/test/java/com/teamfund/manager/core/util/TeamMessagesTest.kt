package com.teamfund.manager.core.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

class TeamMessagesTest {
    private val savedLocale = Locale.getDefault()
    private val account = PayAccount("JazzCash", "0300 0000000", "Adam Cole")

    @Before fun useUsLocale() = Locale.setDefault(Locale.US)
    @After fun restoreLocale() = Locale.setDefault(savedLocale)

    private fun reminder(charges: List<Pair<String, Long>>, language: MessageLanguage, account: PayAccount? = this.account) =
        TeamMessages.reminder("Bilal", "Model Town Cricket", 450000, charges, "PKR", account, language)

    @Test fun reminder_listsWhatIsOwed_inBothLanguages() {
        val charges = listOf("Ground, Riverside" to 250000L, "Dues" to 200000L)
        assertEquals(
            "Hi Bilal, you have PKR 4,500 to pay for Model Town Cricket.\n\nGround, Riverside: PKR 2,500\nDues: PKR 2,000\n\n" +
                "Pay to JazzCash 0300 0000000 (Adam Cole).\nThank you!",
            reminder(charges, MessageLanguage.ENGLISH)
        )
        assertEquals(
            "Salam Bilal, Model Town Cricket ke PKR 4,500 baqi hain.\n\nGround, Riverside: PKR 2,500\nDues: PKR 2,000\n\n" +
                "JazzCash par bhej dein: 0300 0000000 (Adam Cole).\nShukriya!",
            reminder(charges, MessageLanguage.ROMAN_URDU)
        )
    }

    @Test fun reminder_leavesOutCharges_thatDoNotAddUp() {
        assertEquals(
            "Hi Bilal, you have PKR 4,500 to pay for Model Town Cricket.\n\nThank you!",
            reminder(listOf("Ground" to 100000L), MessageLanguage.ENGLISH, account = null)
        )
    }

    @Test fun list_hidesEveryName_whenOnlyTotalsAreShared() {
        val list = TeamList("Kings", "25 December", "−PKR5,100", "PKR2,300", listOf("Asif" to "PKR2,300"), listOf("Junaid"), 1, 2)
        assertEquals(
            "*Kings*, 25 December\n\nIn the fund: −PKR 5,100\nTo collect: PKR 2,300\n\n*Still to pay*\nAsif: PKR 2,300\n\n*Paid up*\nJunaid",
            TeamMessages.list(list, withNames = true, account = null, MessageLanguage.ENGLISH)
        )
        val totals = TeamMessages.list(list, withNames = false, account = null, MessageLanguage.ROMAN_URDU)
        assertFalse(totals.contains("Asif") || totals.contains("Junaid"))
        assertTrue(totals.contains("2 mein se 1 players de chuke hain."))
    }

    @Test fun chatNumber_addsPakistansCode_onlyForPkrTeams() {
        listOf("0321 1234567", "+92 321 1234567", "+92 (0)321-1234567", "0092 321 1234567", "3211234567", "923211234567").forEach {
            assertEquals(it, "923211234567", TeamMessages.chatNumber(it, "PKR"))
        }
        assertEquals("447700900123", TeamMessages.chatNumber("+44 7700 900123", "PKR"))
        listOf("0321 1234567" to "USD", "0321 123" to "PKR", "" to "PKR", null to "PKR", "+0321" to "PKR").forEach { (phone, currency) ->
            assertNull("$phone", TeamMessages.chatNumber(phone, currency))
        }
    }

    @Test fun payAccount_survivesSaving() {
        assertEquals(account, PayAccount.decode(account.encode()))
        assertNull(PayAccount.decode(null))
        assertNull(PayAccount.decode("JazzCash\n\nAdam"))
    }
}
