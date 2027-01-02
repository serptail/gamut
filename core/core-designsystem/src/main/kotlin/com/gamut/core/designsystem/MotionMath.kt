package com.gamut.core.designsystem

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sign

object MotionMath {
    private const val EDGE_GIVE = 0.58f

    private const val EDGE_REACH = 0.34f

    private const val COAST_SECONDS = 0.42f

    private const val PAGE_GIVE = 0.3f
    private const val PAGE_SLACK = 0.14f

    private const val EDGE_LAG = 2.2f

    private const val PRESS_TRAVEL_DP = 6.4f
    private const val PRESS_MIN = 0.012f
    private const val PRESS_MAX = 0.13f

    fun stiffness(response: Float): Float {
        val omega = (2.0 * PI / response).toFloat()
        return omega * omega
    }

    fun stretch(
        pull: Float,
        extent: Float,
    ): Float {
        val limit = edgeLimit(extent)
        return sign(pull) * limit * (1f - exp(-EDGE_GIVE * abs(pull) / limit))
    }

    fun unstretch(
        shown: Float,
        extent: Float,
    ): Float {
        val limit = edgeLimit(extent)
        val share = (abs(shown) / limit).coerceAtMost(0.99f)
        return -sign(shown) * limit / EDGE_GIVE * ln(1f - share)
    }

    fun stretchRate(
        pull: Float,
        extent: Float,
    ): Float = EDGE_GIVE * exp(-EDGE_GIVE * abs(pull) / edgeLimit(extent))

    private fun edgeLimit(extent: Float): Float = (extent * EDGE_REACH).coerceAtLeast(1f)

    fun coast(
        position: Float,
        velocity: Float,
    ): Float = position + velocity * COAST_SECONDS

    fun dragPage(
        position: Float,
        delta: Float,
        min: Float = 0f,
        max: Float = 1f,
    ): Float {
        val next = position + delta
        if (next in min..max) return next
        val edge = if (next < min) min else max
        val leaving = (next - edge) * delta > 0f
        if (!leaving) return next
        val already = if ((position - edge) * delta > 0f) position - edge else 0f
        val extra = next - edge - already
        val room = (1f - abs(already) / PAGE_SLACK).coerceIn(0f, 1f)
        return (edge + already + extra * PAGE_GIVE * room).coerceIn(min - PAGE_SLACK, max + PAGE_SLACK)
    }

    fun spanStart(
        position: Float,
        elasticity: Float = 1f,
    ): Float {
        val cell = floor(position)
        val t = position - cell
        return position + (cell + t.pow(EDGE_LAG) - position) * elasticity
    }

    fun spanEnd(
        position: Float,
        elasticity: Float = 1f,
    ): Float {
        val cell = floor(position)
        val t = position - cell
        return 1f + position + (cell + 1f - (1f - t).pow(EDGE_LAG) - position) * elasticity
    }

    fun pressDrop(longestDp: Float): Float =
        if (longestDp <= 0f) 0f else (PRESS_TRAVEL_DP / longestDp).coerceIn(PRESS_MIN, PRESS_MAX)

    fun settle(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        val k = SETTLE_RATE
        return (1f - (1f + k * t) * exp(-k * t)) / (1f - (1f + k) * exp(-k))
    }

    private const val SETTLE_RATE = 7.5f

    fun cascade(behind: Int): Float = if (behind <= 0) 0f else CASCADE_MAX * (1f - CASCADE_DECAY.pow(behind))

    const val CASCADE_MAX = 0.24f
    private const val CASCADE_DECAY = 0.68f
}
