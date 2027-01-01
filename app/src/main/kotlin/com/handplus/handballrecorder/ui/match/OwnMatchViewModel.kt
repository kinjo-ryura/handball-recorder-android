package com.handplus.handballrecorder.ui.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.handplus.handballrecorder.RecorderServices
import com.handplus.handballrecorder.db.toDomain
import com.handplus.handballrecorder.domain.MatchView
import com.handplus.handballrecorder.domain.MatchViewBuilder
import com.handplus.handballrecorder.recorderServices
import com.handplus.handballrecorder.ui.common.StoredState
import com.handplus.handballrecorder.ui.detail.MatchDetailContent
import com.handplus.handballrecorder.ui.detail.TimelineGrouping
import com.handplus.handballrecorder.ui.detail.buildContent
import com.handplus.handballrecorder.ui.labels.ControlLabel
import com.handplus.handballrecorder.ui.labels.awayTeamOrUnknown
import com.handplus.handballrecorder.ui.labels.homeTeamOrUnknown
import com.handplus.handballrecorder.ui.labels.sortedByJerseyNumber
import com.handplus.handballrecorder.ui.team.observeTeamItems
import io.github.kinjoryura.handballtoolkit.CaptureClockKind
import io.github.kinjoryura.handballtoolkit.ControlFact
import io.github.kinjoryura.handballtoolkit.FactAnchor
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.NewFactStamp
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseKind
import io.github.kinjoryura.handballtoolkit.PhaseStartPayload
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.ResolvedFact
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.TeamId
import io.github.kinjoryura.handballtoolkit.VideoClock
import io.github.kinjoryura.handballtoolkit.buildLiveMatchVideoMode
import io.github.kinjoryura.handballtoolkit.buildPlayFact
import io.github.kinjoryura.handballtoolkit.buildStoppageFact
import io.github.kinjoryura.handballtoolkit.capturePlayAnchor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

/** 記録する側から見たチーム。 */
data class RecordingTeam(val id: TeamId, val name: String, val score: Long, val players: List<Player>)

/** 「進行」の一覧の 1 行。 */
data class ProgressItem(val resolved: ResolvedFact, val label: String)

/**
 * 自分の試合の画面が描くもの。
 *
 * @param facts 記録の全部。時系列
 */
data class OwnMatchContent(
    val match: Match,
    val detail: MatchDetailContent,
    val phases: List<Phase>,
    val facts: List<ResolvedFact>,
) {
    val home = team(detail.homeTeamId, detail.homeTeamName, detail.homeScore)
    val away = team(detail.awayTeamLine.teamId, detail.awayTeamName, detail.awayScore)

    val teamsLeftToRight = if (detail.isHomeOnLeft) listOf(home, away) else listOf(away, home)

    /** 前後半の開始・タイムアウト・中断。 */
    val progress = progressItems(facts, phases)

    private fun team(id: TeamId, name: String, score: Long) =
        RecordingTeam(id, name, score, detail.playersById.values.filter { it.teamId == id }.sortedByJerseyNumber())
}

/** 端末に保存した試合 1 つ。見るのと、動画に合わせて記録を足す・直すのと。 */
class OwnMatchViewModel(private val services: RecorderServices, private val matchId: MatchId) : ViewModel(), MatchRecorder {

    /** 開いている試合。持ち主はここで、差し替えたときと [onCleared] で閉じる。**main スレッドだけで触る**（閉じた後に読まないため）。 */
    private var view: MatchView? = null

    private var seconds: Double? = null

    private val _live = MutableStateFlow<LiveMatchProjection?>(null)

    /** 再生位置から見た試合の状態。動画の位置が取れていなければ null。 */
    val live: StateFlow<LiveMatchProjection?> = _live.asStateFlow()

    /** 試合が無ければ（いま消した・消した後に画面が復元された）null。 */
    val detail = StoredState(
        viewModelScope,
        combine(
            services.queries.observeMatch(matchId.toString()),
            services.queries.observePlayersOfMatch(matchId.toString()),
            services.queries.observeFactLog(matchId.toString()),
        ) { row, players, facts ->
            row?.let {
                val view = MatchViewBuilder.build(
                    match = it.match.toDomain(),
                    homeTeam = it.homeTeamOrUnknown(),
                    awayTeam = it.awayTeamOrUnknown(),
                    players = players.map { player -> player.toDomain() },
                    facts = facts.map { fact -> fact.toDomain() },
                )
                val phases = view.resolver.allPhases()
                view to OwnMatchContent(view.match, buildContent(view), phases, view.orderedFacts)
            }
        }.flowOn(Dispatchers.Default).map { opened ->
            replaceView(opened?.first)
            opened?.second
        },
    )

    /** 試合の編集で選べるチーム。 */
    val teams = StoredState(viewModelScope, services.queries.observeTeamItems())

    /** 動画の位置を知らせる（0.5 秒ごと）。取れていなければ null。 */
    fun onVideoSeconds(next: Double?) {
        if (next == seconds) return
        seconds = next
        updateLive()
    }

    private fun replaceView(next: MatchView?) {
        view?.close()
        view = next
        updateLive()
    }

    private fun updateLive() {
        val resolver = view?.resolver
        val at = seconds
        _live.value = if (resolver == null || at == null) null else buildLiveMatchVideoMode(resolver, VideoClock(at))
    }

    override suspend fun recordPlay(play: Play, moment: VideoMoment): FactId {
        val facts = view?.timeline?.resolvedFacts.orEmpty().map { it.fact }
        // 止めて押したのは、狙ったコマに合わせた人。戻さない。
        val offset = if (moment.isPlaying) RECORDING_OFFSET_SECONDS else 0.0
        val anchor = withContext(Dispatchers.Default) {
            capturePlayAnchor(moment.seconds, offset, CaptureClockKind.VIDEO_CLOCK, facts)
        }
        val stamp = newStamp()
        append(buildPlayFact(stamp, play.kind, play.teamId, play.playerId, anchor, play.title, play.note))
        return stamp.id
    }

    override suspend fun startPhase(seconds: Double) {
        val stamp = newStamp()
        val phase = PhaseStartPayload(PhaseKind.REGULAR, videoAnchor(seconds), videoAnchor(provisionalPhaseEnd(seconds, phases())))
        append(MatchFact(stamp.id, stamp.recordedAt, MatchFactPayload.Control(ControlFact.PhaseStart(phase))))
    }

    override suspend fun endPhase(seconds: Double) = services.matchWriter.endPhase(matchId, seconds)

    override suspend fun recordStoppage(kind: StoppageKind, seconds: Double, note: String?) =
        append(buildStoppageFact(newStamp(), kind, videoAnchor(seconds), videoAnchor(provisionalStoppageEnd(seconds, phases())), note))

    override suspend fun updateFact(fact: MatchFact) = services.matchWriter.updateFact(matchId, fact)

    override suspend fun deleteFact(id: FactId) = services.matchWriter.deleteFact(matchId, id)

    override suspend fun savePlayer(player: Player) = services.teamWriter.savePlayer(player)

    suspend fun updateMatch(match: Match) = services.matchWriter.updateMatch(match)

    suspend fun deleteMatch() = services.matchWriter.deleteMatch(matchId)

    private fun phases() = view?.resolver?.allPhases().orEmpty()

    private suspend fun append(fact: MatchFact) = services.matchWriter.appendFact(matchId, fact)

    override fun onCleared() {
        view?.close()
        view = null
    }

    companion object {
        /** 見てから押すまでの遅れ。iOS の初期値と同じ。 */
        private const val RECORDING_OFFSET_SECONDS = 3.0

        fun factory(matchId: MatchId) = viewModelFactory {
            initializer { OwnMatchViewModel(recorderServices(), matchId) }
        }
    }
}

private fun progressItems(orderedFacts: List<ResolvedFact>, phases: List<Phase>): List<ProgressItem> {
    val phaseLabels = TimelineGrouping.phaseLabels(phases)
    return orderedFacts.mapNotNull { resolved ->
        val control = (resolved.fact.payload as? MatchFactPayload.Control)?.v1 ?: return@mapNotNull null
        val label = when (control) {
            is ControlFact.PhaseStart -> phaseLabels[resolved.fact.id].orEmpty()
            is ControlFact.Stoppage -> ControlLabel.stoppage(control.v1)
        }
        ProgressItem(resolved, label)
    }
}

internal fun videoAnchor(seconds: Double) = FactAnchor.VideoClock(VideoClock(seconds))

/** 動画の位置だけを [seconds] にする。試合の時計も持つ記録では、そちらを残す。 */
internal fun FactAnchor.movedTo(seconds: Double): FactAnchor =
    if (this is FactAnchor.Both) copy(videoClock = VideoClock(seconds)) else videoAnchor(seconds)

private fun newStamp() = NewFactStamp(UUID.randomUUID(), Instant.now())
