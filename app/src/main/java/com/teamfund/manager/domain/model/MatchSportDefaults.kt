package com.teamfund.manager.domain.model

object MatchSportDefaults {

    fun defaultFormat(sport: SportType): String = when (sport) {
        SportType.CRICKET -> "T20"
        SportType.FOOTBALL -> "90 min"
        SportType.BASKETBALL -> "4 x 12 min"
        SportType.BADMINTON -> "Best of 3"
        SportType.VOLLEYBALL -> "Best of 5"
        SportType.OTHER -> ""
    }

    fun formatPlaceholder(sport: SportType): String = when (sport) {
        SportType.CRICKET -> "T20"
        SportType.FOOTBALL -> "90 min"
        SportType.BASKETBALL -> "4 x 12 min"
        SportType.BADMINTON -> "Best of 3"
        SportType.VOLLEYBALL -> "Best of 5"
        SportType.OTHER -> "e.g. Friendly"
    }
}
