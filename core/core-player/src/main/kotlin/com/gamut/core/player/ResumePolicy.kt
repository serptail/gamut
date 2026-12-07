package com.gamut.core.player

import com.gamut.core.model.Track

internal enum class EngineHold {
    NONE,

    ENDED,

    READY,
}

internal data class ResumeInput(
    val startUnderway: Boolean,
    val needsRecovery: Boolean,
    val loadedThisSong: Boolean,
    val casting: Boolean,
    val engine: EngineHold,
    val pausedForMs: Long,
)

internal enum class ResumeAction {
    KEEP_STARTING,

    RECOVER,

    REFRESH_STREAM,

    RESTART,

    LOAD,

    PLAY,
}

internal object ResumePolicy {
    const val STALE_STREAM_AFTER_MS = 20 * 60_000L

    fun decide(input: ResumeInput): ResumeAction =
        when {
            input.startUnderway -> ResumeAction.KEEP_STARTING
            input.needsRecovery -> ResumeAction.RECOVER
            !input.loadedThisSong -> ResumeAction.LOAD
            input.casting -> ResumeAction.PLAY
            input.engine == EngineHold.ENDED -> ResumeAction.RESTART
            input.engine == EngineHold.NONE -> ResumeAction.REFRESH_STREAM
            input.pausedForMs >= STALE_STREAM_AFTER_MS -> ResumeAction.REFRESH_STREAM
            else -> ResumeAction.PLAY
        }
}

internal data class ResumeTarget(
    val track: Track,
    val positionMs: Long,
)
