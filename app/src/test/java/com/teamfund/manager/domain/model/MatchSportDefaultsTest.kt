package com.teamfund.manager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MatchSportDefaultsTest {

    @Test
    fun defaultFormat_differsBySport() {
        assertEquals("T20", MatchSportDefaults.defaultFormat(SportType.CRICKET))
        assertEquals("90 min", MatchSportDefaults.defaultFormat(SportType.FOOTBALL))
        assertEquals("", MatchSportDefaults.defaultFormat(SportType.OTHER))
    }
}
