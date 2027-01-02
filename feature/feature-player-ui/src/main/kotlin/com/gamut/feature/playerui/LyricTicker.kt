package com.gamut.feature.playerui

import kotlin.math.abs
import kotlin.math.exp

internal class LyricTicker(
    startMs: Long,
) {
    private var shown = startMs.toDouble()

    private var nudge = 0.0
    private var frameAt = Double.NaN
    private var epoch: Long? = null

    private var heardMs = startMs.toDouble()
    private var heardAt = Double.NaN

    private var oddSince = Double.NaN

    private var told = Double.NaN
    private var speed = 1.0
    private var spanMs = 0.0
    private var spanAt = Double.NaN
    private var hunch = Double.NaN

    fun park(
        positionMs: Long,
        epoch: Long,
    ): Long {
        val sought = this.epoch != null && this.epoch != epoch
        this.epoch = epoch
        val back = shown - positionMs
        if (sought || back !in 0.0..PARK_BACK_MS) shown = positionMs.toDouble()
        unpin()
        return shown.toLong()
    }

    fun unpin() {
        frameAt = Double.NaN
        nudge = 0.0
        oddSince = Double.NaN
    }

    fun frame(
        now: Double,
        reported: Long,
        reportedAt: Double,
        epoch: Long,
        rate: Double = 1.0,
    ): Long {
        if (rate != told) {
            told = rate
            speed = rate
            restartSpan(reportedAt, reported)
        }
        val sought = this.epoch != null && this.epoch != epoch
        this.epoch = epoch
        if (sought || frameAt.isNaN()) {
            follow(reported, if (now - reportedAt < FRESH_MS) reportedAt else now)
            restartSpan(reportedAt, reported)
            val gap = expected(now) - shown
            if (sought || gap !in -FAR_BEHIND_MS..START_AHEAD_MS) shown += gap
            nudge = 0.0
            frameAt = now
            return shown.toLong()
        }

        val dt = (now - frameAt).coerceAtLeast(0.0)
        frameAt = now
        if (reportedAt > heardAt) hear(now, reported, reportedAt)

        val gap = expected(now) - (shown + dt * speed)
        if (gap !in -FAR_BEHIND_MS..FAR_AHEAD_MS) {
            shown = expected(now)
            nudge = 0.0
        } else {
            val wanted = (gap / CLOSE_MS).coerceIn(-1.0, MAX_HURRY)
            nudge += (wanted - nudge) * (1 - exp(-dt / EASE_MS))
            shown += dt * speed * (1 + nudge)
        }
        return shown.toLong()
    }

    private fun expected(now: Double): Double = heardMs + (now - heardAt) * speed

    private fun follow(
        reported: Long,
        at: Double,
    ) {
        heardMs = reported.toDouble()
        heardAt = at
        oddSince = Double.NaN
    }

    private fun hear(
        now: Double,
        reported: Long,
        at: Double,
    ) {
        if (abs(reported + (now - at) * speed - expected(now)) > ODD_MS) {
            if (oddSince.isNaN()) oddSince = at
            if (at - oddSince < ODD_LASTS_MS) return
            restartSpan(at, reported)
        }
        follow(reported, at)
        learn(reported, at)
    }

    private fun learn(
        reported: Long,
        at: Double,
    ) {
        val span = at - spanAt
        if (span < SPAN_MS) return
        val measured = (reported - spanMs) / span
        if (measured in SPEEDS && abs(measured - speed) > SPEED_OFF && abs(measured - hunch) < SPEED_AGREES) speed = measured
        hunch = measured
        restartSpan(at, reported, keepHunch = true)
    }

    private fun restartSpan(
        at: Double,
        reported: Long,
        keepHunch: Boolean = false,
    ) {
        spanAt = at
        spanMs = reported.toDouble()
        if (!keepHunch) hunch = Double.NaN
    }

    private companion object {
        const val CLOSE_MS = 700.0
        const val MAX_HURRY = 0.6
        const val EASE_MS = 220.0

        const val FAR_AHEAD_MS = 600.0
        const val FAR_BEHIND_MS = 1_200.0
        const val START_AHEAD_MS = 120.0
        const val PARK_BACK_MS = 450.0
        const val FRESH_MS = 600.0

        const val ODD_MS = 200.0
        const val ODD_LASTS_MS = 200.0

        const val SPAN_MS = 2_000.0
        const val SPEED_OFF = 0.06
        const val SPEED_AGREES = 0.04
        val SPEEDS = 0.2..4.0
    }
}
