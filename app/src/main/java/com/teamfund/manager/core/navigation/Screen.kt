package com.teamfund.manager.core.navigation

import com.teamfund.manager.feature.team.RecordKind

object Routes {
    const val TEAM = "team"
    const val MATCHES = "matches"
    const val HISTORY = "history"
    const val START = "start"
    const val SETTINGS = "settings"
    const val DUES = "dues"
    const val SEASONS = "seasons"
    const val KIT = "kit"
    const val RULES = "rules"
    const val PAY_TO = "payTo"
    const val SHARE_LIST = "shareList"

    const val PLAYER = "player/{playerId}"
    const val ENTRIES = "entries/{playerId}"
    const val EDIT_PLAYER = "editPlayer?playerId={playerId}"
    const val AMOUNT = "amount/{playerId}?toPlayer={toPlayer}"
    const val REMIND = "remind/{playerId}"
    const val RECORD = "record/{kind}/{id}"
    const val SPENT = "spent?matchId={matchId}&expenseId={expenseId}"
    const val COST = "cost/{expenseId}"
    const val MATCH = "match?matchId={matchId}"
    const val FINISH = "finish/{matchId}"
    const val RESULT = "result/{matchId}"
    const val STATS = "stats/{matchId}"

    fun player(id: Long) = "player/$id"
    fun entries(id: Long) = "entries/$id"
    fun editPlayer(id: Long? = null) = if (id == null) "editPlayer" else "editPlayer?playerId=$id"
    fun amount(playerId: Long, toPlayer: Boolean) = "amount/$playerId?toPlayer=$toPlayer"
    fun remind(playerId: Long) = "remind/$playerId"
    fun record(kind: RecordKind, id: Long) = "record/$kind/$id"
    fun spent(matchId: Long? = null, expenseId: Long? = null) =
        "spent?matchId=${matchId ?: 0L}&expenseId=${expenseId ?: 0L}"
    fun cost(id: Long) = "cost/$id"
    fun match(id: Long? = null) = if (id == null) "match" else "match?matchId=$id"
    fun finish(id: Long) = "finish/$id"
    fun result(id: Long) = "result/$id"
    fun stats(id: Long) = "stats/$id"
}
