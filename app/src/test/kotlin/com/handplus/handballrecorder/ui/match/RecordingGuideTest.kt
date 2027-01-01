package com.handplus.handballrecorder.ui.match

import io.github.kinjoryura.handballtoolkit.AvailableActions
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.MatchClock
import io.github.kinjoryura.handballtoolkit.MatchTimerState
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RecordingGuideTest {

    private val firstHalf = phase(0.0, 1800.0)
    private val secondHalf = phase(1800.0, 3600.0)

    @Test
    fun `記録できる間だけ、理由が出ない`() {
        assertNotNull(recordingBlockedReason(null, emptyList()))
        for (state in MatchTimerState.entries) {
            val reason = recordingBlockedReason(liveMatch(state), listOf(firstHalf))
            if (state == MatchTimerState.PLAYING) assertNull(reason) else assertNotNull("$state", reason)
        }
    }

    @Test
    fun `前半を始めていないときと、前半より手前を見ているときは、別の案内になる`() {
        val live = liveMatch(MatchTimerState.BEFORE_MATCH)
        assertTrue(recordingBlockedReason(live, emptyList()).orEmpty().contains("時間ボタン"))
        assertTrue(recordingBlockedReason(live, emptyList(), isInProgressPanel = true).orEmpty().contains("上の「前半を始める」"))
        assertTrue(recordingBlockedReason(live, listOf(firstHalf)).orEmpty().contains("前半の開始前"))
    }

    @Test
    fun `前半を始める、終える、後半を始める、の順にボタンが替わる`() {
        assertEquals("前半を始める", phaseStep(null, emptyList()).title)
        assertEquals("前半を始める", phaseStep(liveMatch(MatchTimerState.BEFORE_MATCH), emptyList()).title)
        assertEquals("前半を終える", phaseStep(liveMatch(MatchTimerState.PLAYING, 0), listOf(firstHalf)).title)
        assertEquals("後半を始める", phaseStep(liveMatch(MatchTimerState.ENDED), listOf(firstHalf)).title)
        assertEquals("後半を終える", phaseStep(liveMatch(MatchTimerState.PLAYING, 1), listOf(firstHalf, secondHalf)).title)
        assertEquals("延長前半を始める", phaseStep(liveMatch(MatchTimerState.ENDED), listOf(firstHalf, secondHalf)).title)
    }

    @Test
    fun `後半を始めた後に前半へ戻ると、終えるのは前半`() {
        assertEquals("前半を終える", phaseStep(liveMatch(MatchTimerState.PLAYING, 0), listOf(firstHalf, secondHalf)).title)
    }

    @Test
    fun `タイムアウトの中では、次を始めずに今の前後半を終える`() {
        assertEquals("前半を終える", phaseStep(liveMatch(MatchTimerState.TIMEOUT, 0), listOf(firstHalf)).title)
    }

    @Test
    fun `7mTC の中では、7mTC を終える`() {
        val live = liveMatch(MatchTimerState.PLAYING).copy(currentPhaseKind = PhaseKind.SHOOTOUT)
        assertEquals("7mTCを終える", phaseStep(live, listOf(firstHalf, secondHalf)).title)
    }

    @Test
    fun `前半を消して手前へ戻ると、始めるのは前半`() {
        assertEquals("前半を始める", phaseStep(liveMatch(MatchTimerState.BEFORE_MATCH), listOf(secondHalf)).title)
    }

    @Test
    fun `次の前後半の仮の長さは、前より縮まないし、30 分より短くならない`() {
        assertEquals(1900.0, provisionalPhaseEnd(100.0, emptyList()), 0.0)
        assertEquals(4800.0, provisionalPhaseEnd(3000.0, listOf(phase(0.0, 1200.0))), 0.0)
        assertEquals(5100.0, provisionalPhaseEnd(3000.0, listOf(phase(0.0, 2100.0))), 0.0)
    }

    @Test
    fun `後ろに別の前後半があれば、仮の終わりはその始まりまで`() {
        val later = phase(0.0, 1200.0)
        assertEquals(later.videoElapsedStart!!, provisionalPhaseEnd(10.0, listOf(later)), 0.0)
    }

    @Test
    fun `タイムアウトの仮の終わりは 60 秒後で、前後半の終わりに届かない`() {
        val half = phase(0.0, 1800.0)
        assertEquals(160.0, provisionalStoppageEnd(100.0, listOf(half)), 0.0)
        assertEquals(1859.9, provisionalStoppageEnd(1820.0, listOf(half)), 1e-9)
    }

    private fun phase(start: Double, end: Double) = Phase(UUID.randomUUID(), PhaseKind.REGULAR, start, end, start + 60, end + 60)
}

/** 動画の位置が [state] の所にあるときの、コアの答え。 */
fun liveMatch(state: MatchTimerState, phaseIndex: Int? = null, seconds: Double = 0.0): LiveMatchProjection {
    val isPlaying = state == MatchTimerState.PLAYING
    return LiveMatchProjection(
        currentPhaseKind = phaseIndex?.let { PhaseKind.REGULAR },
        currentPhaseIndex = phaseIndex,
        timerState = state,
        currentMatchClock = MatchClock(seconds).takeIf { phaseIndex != null },
        matchClockReading = MatchClock(seconds),
        availableActions = AvailableActions(
            canRecordGoal = isPlaying,
            canRecordShotMissed = isPlaying,
            canRecordFreeNote = isPlaying,
            canRecordPossession = isPlaying,
            canStartTimeout = isPlaying,
            canStartNextPhase = state in setOf(MatchTimerState.BEFORE_MATCH, MatchTimerState.BETWEEN_PHASES, MatchTimerState.ENDED),
        ),
    )
}
