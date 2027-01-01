package com.handplus.handballrecorder.ui.match

import com.handplus.handballrecorder.ui.detail.MatchDetailContent
import io.github.kinjoryura.handballtoolkit.ControlFact
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchClock
import io.github.kinjoryura.handballtoolkit.MatchConfiguration
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseStartPayload
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.ResolvedFact
import io.github.kinjoryura.handballtoolkit.RosterSelection
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.StoppagePayload
import io.github.kinjoryura.handballtoolkit.TeamId
import io.github.kinjoryura.handballtoolkit.TeamSummaryLine
import io.github.kinjoryura.handballtoolkit.VideoClock
import io.github.kinjoryura.handballtoolkit.VideoProvider
import io.github.kinjoryura.handballtoolkit.VideoSource
import java.time.Instant

fun videoMatch(id: MatchId, home: TeamId, away: TeamId, date: Instant) = Match(
    id = id,
    title = null,
    date = date,
    homeTeamId = home,
    awayTeamId = away,
    configuration = MatchConfiguration.Video(VideoSource(VideoProvider.YOUTUBE, "xxxxxxxxxxx")),
    rosterSelection = RosterSelection(emptyList(), emptyList()),
    isHomeOnLeft = true,
)

/** 動画の [video] 秒に置いた記録。試合の時計では [match] 秒。 */
fun resolvedAt(id: FactId, match: Double, video: Double, payload: MatchFactPayload) =
    ResolvedFact(MatchFact(id, Instant.EPOCH, payload), MatchClock(match), VideoClock(video))

/** [phase] を始めた記録。 */
fun phaseStart(phase: Phase): ResolvedFact {
    val start = phase.videoElapsedStart!!
    val payload = PhaseStartPayload(phase.kind, videoAnchor(start), videoAnchor(phase.videoElapsedEnd!!))
    return resolvedAt(phase.factId, phase.matchElapsedStart!!, start, MatchFactPayload.Control(ControlFact.PhaseStart(payload)))
}

fun timeout(id: FactId, match: Double, video: Double): ResolvedFact {
    val payload = StoppagePayload(StoppageKind.TIMEOUT, videoAnchor(video), videoAnchor(video + 60), null)
    return resolvedAt(id, match, video, MatchFactPayload.Control(ControlFact.Stoppage(payload)))
}

/** 得点も一覧も空の試合の中身（A高校 vs B高校）。 */
fun emptyDetail(home: TeamId, away: TeamId, players: List<Player> = emptyList()) = MatchDetailContent(
    title = "A高校 vs B高校",
    date = Instant.EPOCH,
    homeTeamName = "A高校",
    awayTeamName = "B高校",
    homeScore = 0,
    awayScore = 0,
    videoSource = null,
    timeline = emptyList(),
    homeTeamId = home,
    isHomeOnLeft = true,
    playersById = players.associateBy { it.id },
    homeTeamLine = TeamSummaryLine(home, 0, 0),
    awayTeamLine = TeamSummaryLine(away, 0, 0),
    phaseStats = emptyList(),
    homePlayerStats = emptyList(),
    awayPlayerStats = emptyList(),
    scoreProgression = null,
)
