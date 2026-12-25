package com.teamfund.manager.core.util

enum class MessageLanguage(val label: String) { ENGLISH("English"), ROMAN_URDU("Roman Urdu") }

/** Where players send money. SquadTally only writes it in messages. */
data class PayAccount(val service: String, val number: String, val holder: String) {
    val line: String get() = "$service $number"

    fun encode(): String = listOf(service, number, holder).joinToString("\n") { it.replace('\n', ' ').trim() }

    companion object {
        const val BANK = "Bank account"
        val PAKISTAN = listOf("JazzCash", "Easypaisa", "Raast", BANK)

        fun decode(saved: String?): PayAccount? {
            val parts = saved?.split("\n") ?: return null
            return if (parts.size == 3 && parts[1].isNotBlank()) PayAccount(parts[0], parts[1], parts[2]) else null
        }
    }
}

/** The totals and names sent to the team group. [owing] pairs a name with an amount ready to read. */
data class TeamList(
    val teamName: String,
    val date: String,
    val fund: String,
    val toCollect: String,
    val owing: List<Pair<String, String>>,
    val paidUp: List<String>,
    val paidCount: Int,
    val playerCount: Int
)

/** Messages the user sends from their own chat app. Nothing here sends anything. */
object TeamMessages {

    /** "PKR4,500" reads better as "PKR 4,500" in a sentence; "$45" stays as it is. */
    fun readable(money: String): String = money.replace(Regex("(\\p{L})(\\d)"), "$1 $2")

    /** [charges] are listed only when they add up to [owedMinorUnits], so the message never contradicts itself. */
    fun reminder(
        firstName: String,
        teamName: String,
        owedMinorUnits: Long,
        charges: List<Pair<String, Long>>,
        currencyCode: String,
        account: PayAccount?,
        language: MessageLanguage
    ): String {
        fun money(minorUnits: Long) = readable(MoneyFormatter.display(minorUnits, currencyCode))
        val urdu = language == MessageLanguage.ROMAN_URDU
        val opening = if (urdu) "Salam $firstName, $teamName ke ${money(owedMinorUnits)} baqi hain."
        else "Hi $firstName, you have ${money(owedMinorUnits)} to pay for $teamName."
        val lines = charges.takeIf { list -> list.sumOf { it.second } == owedMinorUnits }.orEmpty()
            .joinToString("\n") { (label, amount) -> "$label: ${money(amount)}" }
        val closing = listOfNotNull(account?.let { payLine(it, language) }, if (urdu) "Shukriya!" else "Thank you!").joinToString("\n")
        return listOf(opening, lines, closing).filter { it.isNotEmpty() }.joinToString("\n\n")
    }

    fun list(list: TeamList, withNames: Boolean, account: PayAccount?, language: MessageLanguage): String {
        val urdu = language == MessageLanguage.ROMAN_URDU
        val totals = if (urdu) "Fund: ${readable(list.fund)}\nBaqi: ${readable(list.toCollect)}"
        else "In the fund: ${readable(list.fund)}\nTo collect: ${readable(list.toCollect)}"
        val names = if (withNames) {
            listOf(
                section(if (urdu) "Baqi hain" else "Still to pay", list.owing.joinToString("\n") { (name, amount) -> "$name: ${readable(amount)}" }),
                section(if (urdu) "De chuke" else "Paid up", list.paidUp.joinToString(", "))
            )
        } else {
            listOf(
                if (urdu) "${list.playerCount} mein se ${list.paidCount} players de chuke hain."
                else "${list.paidCount} of ${list.playerCount} players are paid up."
            )
        }
        return (listOf("*${list.teamName}*, ${list.date}", totals) + names + listOfNotNull(account?.let { payLine(it, language) }))
            .filter { it.isNotEmpty() }.joinToString("\n\n")
    }

    private fun section(title: String, body: String): String = if (body.isEmpty()) "" else "*$title*\n$body"

    fun payLine(account: PayAccount, language: MessageLanguage): String {
        val holder = if (account.holder.isBlank()) "" else " (${account.holder})"
        val service = account.service
        return when {
            language == MessageLanguage.ENGLISH -> "Pay to ${if (service == PayAccount.BANK) "bank account" else service} ${account.number}$holder."
            service == PayAccount.BANK -> "Bank account mein bhej dein: ${account.number}$holder."
            else -> "$service par bhej dein: ${account.number}$holder."
        }
    }

    /**
     * The number the way a chat link needs it: country code first, digits only. Null when the country
     * is not clear, because a guess could open a stranger's chat.
     */
    fun chatNumber(phone: String?, currencyCode: String): String? {
        val typed = phone.orEmpty().trim()
        val digits = typed.filter { it in '0'..'9' }
        val number = when {
            typed.startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            currencyCode.uppercase() != "PKR" -> return null
            digits.length == 11 && digits.startsWith("03") -> "92" + digits.drop(1)
            digits.length == 10 && digits.startsWith("3") -> "92$digits"
            digits.length == 12 && digits.startsWith("923") -> digits
            else -> return null
        }
        // "+92 0321..." and "+92 (0)321..." are common ways to write a Pakistani mobile number.
        val fixed = if (number.startsWith("920")) "92" + number.drop(3) else number
        return fixed.takeIf { it.length in 8..15 && !it.startsWith("0") && (!it.startsWith("92") || it.length == 12) }
    }
}
