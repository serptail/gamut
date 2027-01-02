package com.gamut.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MotionMathTest {
    private val extent = 2000f

    @Test
    fun edgeGetsHeavierAndNeverRunsAway() {
        var last = 0f
        var lastStep = Float.MAX_VALUE
        for (pull in 50..6000 step 50) {
            val shown = MotionMath.stretch(pull.toFloat(), extent)
            assertTrue(shown > last)
            assertTrue(shown - last <= lastStep + 0.01f)
            lastStep = shown - last
            last = shown
        }
        assertTrue(last < extent * 0.35f)
    }

    @Test
    fun edgeIsSymmetricAndCanBeCaughtAnywhere() {
        for (pull in listOf(3f, 40f, 300f, 1200f)) {
            val shown = MotionMath.stretch(pull, extent)
            assertEquals(-shown, MotionMath.stretch(-pull, extent), 0.001f)
            assertEquals(pull, MotionMath.unstretch(shown, extent), pull * 0.01f)
            assertEquals(-pull, MotionMath.unstretch(-shown, extent), pull * 0.01f)
        }
    }

    @Test
    fun stretchRateIsTheSlopeOfStretch() {
        for (pull in listOf(0f, 100f, 700f)) {
            val slope = MotionMath.stretch(pull + 1f, extent) - MotionMath.stretch(pull, extent)
            assertEquals(slope, MotionMath.stretchRate(pull, extent), 0.002f)
        }
    }

    @Test
    fun pagesFollowTheFingerInsideAndResistOutside() {
        assertEquals(0.4f, MotionMath.dragPage(0.3f, 0.1f), 0.0001f)
        val past = MotionMath.dragPage(0f, -0.1f)
        assertTrue(past < 0f && past > -0.1f)
        var p = 1f
        repeat(200) { p = MotionMath.dragPage(p, 0.05f) }
        assertTrue(p <= 1.14001f)
        assertTrue(MotionMath.dragPage(p, -0.02f) < p)
    }

    @Test
    fun indicatorIsItsOwnSizeAtRestAndLongInFlight() {
        for (stop in 0..3) {
            assertEquals(stop.toFloat(), MotionMath.spanStart(stop.toFloat()), 0.0001f)
            assertEquals(stop + 1f, MotionMath.spanEnd(stop.toFloat()), 0.0001f)
        }
        val mid = MotionMath.spanEnd(0.5f) - MotionMath.spanStart(0.5f)
        assertTrue(mid > 1.4f)
        assertEquals(1f, MotionMath.spanEnd(0.5f, 0f) - MotionMath.spanStart(0.5f, 0f), 0.0001f)
    }

    @Test
    fun indicatorNeverJumps() {
        var start = MotionMath.spanStart(-0.1f)
        var end = MotionMath.spanEnd(-0.1f)
        var p = -0.1f
        while (p < 2.1f) {
            p += 0.005f
            val s = MotionMath.spanStart(p)
            val e = MotionMath.spanEnd(p)
            assertTrue(abs(s - start) < 0.02f && abs(e - end) < 0.02f)
            start = s
            end = e
        }
    }

    @Test
    fun flickDecidesByWhereItWouldLand() {
        assertTrue(MotionMath.coast(0.2f, 1.2f) > 0.5f)
        assertTrue(MotionMath.coast(0.6f, 0f) > 0.5f)
        assertTrue(MotionMath.coast(0.8f, -1.5f) < 0.5f)
    }

    @Test
    fun settleRunsFromZeroToOneWithoutOvershoot() {
        var last = 0f
        for (i in 1..100) {
            val v = MotionMath.settle(i / 100f)
            assertTrue(v in last..1.0001f)
            last = v
        }
        assertEquals(1f, last, 0.0001f)
    }

    @Test
    fun laterRowsWaitLongerButNeverPastTheCap() {
        for (row in 1..30) {
            assertTrue(MotionMath.cascade(row) >= MotionMath.cascade(row - 1))
            assertTrue(MotionMath.cascade(row) <= MotionMath.CASCADE_MAX)
        }
    }

    @Test
    fun pressTravelsASimilarDistanceAtEverySize() {
        assertEquals(6.4f, MotionMath.pressDrop(160f) * 160f, 0.01f)
        assertEquals(6.4f, MotionMath.pressDrop(360f) * 360f, 0.01f)
        assertTrue(MotionMath.pressDrop(24f) <= 0.13f)
    }
}
