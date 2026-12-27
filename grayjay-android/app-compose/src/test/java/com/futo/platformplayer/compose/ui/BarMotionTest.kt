package com.futo.platformplayer.compose.ui

import org.junit.Assert.*
import org.junit.Test

class BarMotionTest {
    @Test fun indicatorMovesMonotonicallyAndSticksAroundEveryCenter() {
        var last = 0f
        for (i in 0..4000) {
            val x = i / 1000f
            val v = magneticBarPosition(x)
            assertTrue(v >= last)
            last = v
            if (i % 500 == 0) assertEquals(x, v, .0001f)
        }
        assertTrue(magneticBarPosition(.25f) < .25f)
        assertTrue(magneticBarPosition(.75f) > .75f)
    }

    @Test fun noisyFingerDoesNotToggleTheSelectedTabOrBlockFastSwipes() {
        var tab = 1
        repeat(40) { tab = barCandidate(if (it % 2 == 0) 1.49f else 1.53f, tab) }
        assertEquals(1, tab)
        tab = barCandidate(1.59f, tab)
        assertEquals(2, tab)
        assertEquals(2, barCandidate(1.45f, tab))
        assertEquals(1, barCandidate(1.4f, tab))
        assertEquals(4, barCandidate(3.9f, tab))
        assertEquals(0, barCandidate(.05f, 4))
    }
}
