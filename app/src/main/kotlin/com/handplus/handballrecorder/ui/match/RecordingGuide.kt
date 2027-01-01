package com.handplus.handballrecorder.ui.match

import com.handplus.handballrecorder.ui.labels.PhaseLabel
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.MatchTimerState
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseKind

// いま記録できるかを決めるのはコア（`LiveMatchProjection.availableActions`）。ここにあるのは、それを人に伝える文と、
// 始める・終えるボタンが指す前後半だけ。`LiveMatchProjection` が null なのは、動画の位置がまだ取れていない間。

/** 得点・シュートミス・メモ・カードを記録できるか（コアは種別によらず同じ値を返す）。 */
val LiveMatchProjection?.canRecordPlay: Boolean
    get() = this?.availableActions?.canRecordGoal == true

/**
 * 記録できない理由。記録できるなら null。文は iOS の `RecordPolicy` に合わせてある。
 *
 * @param isInProgressPanel 「進行」を開いているか（開いている人に「進行」を開けと言わない）
 */
fun recordingBlockedReason(live: LiveMatchProjection?, phases: List<Phase>, isInProgressPanel: Boolean = false): String? {
    if (live == null) return "動画を再生すると記録できます"
    if (live.canRecordPlay) return null
    val start = (if (isInProgressPanel) "上の" else "画面上部の時間ボタンから") + "「${phaseStep(live, phases).title}」を押してください"
    return when (live.timerState) {
        MatchTimerState.BEFORE_MATCH ->
            if (regularCount(phases) > 0) "前半の開始前です。再生位置を前後半の中へ移してください"
            else "まだ前半が始まっていません。$start"
        MatchTimerState.BETWEEN_PHASES ->
            "前後半の間（ハーフタイムなど）は記録できません。再生位置を前後半の中へ移してください"
        MatchTimerState.ENDED ->
            "記録した前後半がすべて終わった後です。$start。まだ続いているなら、「進行」の「編集」で終わりを後ろへ直せます"
        MatchTimerState.TIMEOUT -> "タイムアウト区間の中では記録できません。再生位置を区間の外へ移してください"
        MatchTimerState.PAUSED -> "中断区間の中では記録できません。再生位置を区間の外へ移してください"
        MatchTimerState.PLAYING -> null
    }
}

/** 「進行」の一番上のボタンがすること。 */
data class PhaseStep(val isStart: Boolean, val phaseName: String) {
    val title: String get() = if (isStart) "${phaseName}を始める" else "${phaseName}を終える"
}

/** 前後半の外なら次を始め、中なら**再生位置を含むもの**を終える（後半を始めた後に前半へ戻って押せば、前半が終わる）。 */
fun phaseStep(live: LiveMatchProjection?, phases: List<Phase>): PhaseStep {
    live?.currentPhaseKind?.let { return PhaseStep(isStart = false, PhaseLabel.name(it, live.currentPhaseIndex ?: 0)) }
    // 消した前半を入れ直すときなど、後ろに前後半があっても、一番手前に足すものは前半になる。
    val isBeforeAll = live?.timerState == MatchTimerState.BEFORE_MATCH
    return PhaseStep(isStart = true, PhaseLabel.regularName(if (isBeforeAll) 0 else regularCount(phases)))
}

/**
 * 動画の [start] 秒から始める前後半の、仮の終わり（動画の秒）。「終える」で実際の位置に直る。
 *
 * 長さは前の前後半と同じにするが、30 分より縮めない。短く置くと、終わりの数分が前後半の外になって記録できない。
 * 後ろに別の前後半があれば、その始まりで切る（重なると、コアが断る）。
 */
fun provisionalPhaseEnd(start: Double, phases: List<Phase>): Double {
    val last = phases.lastOrNull { it.kind == PhaseKind.REGULAR }
    val lastStart = last?.matchElapsedStart
    val lastEnd = last?.matchElapsedEnd
    val length = if (lastStart != null && lastEnd != null) maxOf(lastEnd - lastStart, DEFAULT_PHASE_SECONDS) else DEFAULT_PHASE_SECONDS
    val nextStart = phases.mapNotNull { it.videoElapsedStart }.filter { it > start }.minOrNull()
    return minOf(start + length, nextStart ?: Double.MAX_VALUE)
}

/**
 * 動画の [start] 秒から始まるタイムアウト・中断の、仮の終わり（動画の秒）。タイムアウトの規定の長さを置く（iOS と同じ）。
 *
 * 前後半の終わりの少し手前で切る。はみ出すとコアが断るので、終わり際のタイムアウトを記録できなくなる。終わりちょうどまで
 * 止めると、試合の時刻が次の前後半の始まりと同じになり、一覧で次の前後半に入る。
 */
fun provisionalStoppageEnd(start: Double, phases: List<Phase>): Double {
    val phaseEnd = phases.firstOrNull { phase ->
        val from = phase.videoElapsedStart
        val to = phase.videoElapsedEnd
        from != null && to != null && start >= from && start < to
    }?.videoElapsedEnd
    return minOf(start + STOPPAGE_SECONDS, phaseEnd?.minus(PHASE_END_MARGIN_SECONDS) ?: Double.MAX_VALUE)
}

private fun regularCount(phases: List<Phase>) = phases.count { it.kind == PhaseKind.REGULAR }

private const val DEFAULT_PHASE_SECONDS = 30 * 60.0
private const val STOPPAGE_SECONDS = 60.0
private const val PHASE_END_MARGIN_SECONDS = 0.1
