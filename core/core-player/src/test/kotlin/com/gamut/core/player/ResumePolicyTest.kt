package com.gamut.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ResumePolicyTest {
    private fun input(
        startUnderway: Boolean = false,
        needsRecovery: Boolean = false,
        loadedThisSong: Boolean = true,
        casting: Boolean = false,
        engine: EngineHold = EngineHold.READY,
        pausedForMs: Long = 0L,
    ) = ResumeInput(startUnderway, needsRecovery, loadedThisSong, casting, engine, pausedForMs)

    @Test
    fun aLoadedSongThatWasJustPausedSimplyPlays() {
        assertEquals(ResumeAction.PLAY, ResumePolicy.decide(input(pausedForMs = 30_000L)))
    }

    @Test
    fun aSecondPressWhileTheSongIsStartingDoesNotRestartIt() {
        assertEquals(ResumeAction.KEEP_STARTING, ResumePolicy.decide(input(startUnderway = true, loadedThisSong = false)))
    }

    @Test
    fun aRestoredSongThatWasNeverLoadedInThisProcessIsLoaded() {
        assertEquals(ResumeAction.LOAD, ResumePolicy.decide(input(loadedThisSong = false, engine = EngineHold.NONE)))
    }

    @Test
    fun anErroredOrStalledSongIsRecoveredBeforeAnythingElse() {
        assertEquals(ResumeAction.RECOVER, ResumePolicy.decide(input(needsRecovery = true, engine = EngineHold.ENDED)))
        assertEquals(ResumeAction.RECOVER, ResumePolicy.decide(input(needsRecovery = true, loadedThisSong = false)))
    }

    @Test
    fun aFinishedSongStartsOverInsteadOfDoingNothing() {
        assertEquals(ResumeAction.RESTART, ResumePolicy.decide(input(engine = EngineHold.ENDED)))
    }

    @Test
    fun anEngineThatLostTheSongGetsAFreshStream() {
        assertEquals(ResumeAction.REFRESH_STREAM, ResumePolicy.decide(input(engine = EngineHold.NONE)))
    }

    @Test
    fun aStreamThatWasStoppedForLongIsRefreshedBeforeItFails() {
        val justUnder = ResumePolicy.STALE_STREAM_AFTER_MS - 1
        assertEquals(ResumeAction.PLAY, ResumePolicy.decide(input(pausedForMs = justUnder)))
        assertEquals(ResumeAction.REFRESH_STREAM, ResumePolicy.decide(input(pausedForMs = ResumePolicy.STALE_STREAM_AFTER_MS)))
    }

    @Test
    fun castingIsNotJudgedByTheLocalEngine() {
        assertEquals(
            ResumeAction.PLAY,
            ResumePolicy.decide(input(casting = true, engine = EngineHold.NONE, pausedForMs = Long.MAX_VALUE)),
        )
    }
}
