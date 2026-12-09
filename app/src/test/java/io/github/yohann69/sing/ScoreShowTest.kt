package io.github.yohann69.sing

import io.github.yohann69.sing.ui.ScoreShow
import io.github.yohann69.sing.ui.ShowRandom
import org.junit.Assert.assertEquals
import org.junit.Test

/** Same numbers as ScoreShowTests.swift, so the tablet and the TV draw the same show. */
class ScoreShowTest {
    @Test fun randomMatchesSwift() {
        val r = ShowRandom("A1B2-éntry")
        assertEquals(0.06361647043377161, r(0, 1), 1e-12)
        assertEquals(0.9812777610495687, r(149, 13), 1e-12)
        assertEquals(0.6889360470231622, ShowRandom("x")(7, 64), 1e-12)
    }

    @Test fun tiers() {
        assertEquals(ScoreShow.Tier.Legend, ScoreShow.tier("S"))
        assertEquals(ScoreShow.Tier.Fireworks, ScoreShow.tier("A"))
        assertEquals(ScoreShow.Tier.Bright, ScoreShow.tier(null))
        assertEquals(ScoreShow.Tier.Gentle, ScoreShow.tier("D"))
        assertEquals(87, ScoreShow.countUp(87, ScoreShow.COUNT_END + 1))
    }
}
