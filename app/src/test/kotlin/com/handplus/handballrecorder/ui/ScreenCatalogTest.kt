package com.handplus.handballrecorder.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.handplus.handballrecorder.data.FeedResult
import com.handplus.handballrecorder.ui.detail.HighlightDetailContent
import com.handplus.handballrecorder.ui.detail.HighlightDetailScreen
import com.handplus.handballrecorder.ui.detail.HighlightDetailUiState
import com.handplus.handballrecorder.ui.detail.HighlightPlayerStat
import com.handplus.handballrecorder.ui.detail.MatchDetailContent
import com.handplus.handballrecorder.ui.detail.MatchDetailScreen
import com.handplus.handballrecorder.ui.detail.MatchDetailUiState
import com.handplus.handballrecorder.ui.detail.MatchSummaryScreen
import com.handplus.handballrecorder.ui.detail.PhaseStatBlock
import com.handplus.handballrecorder.ui.detail.TimelineGroup
import com.handplus.handballrecorder.ui.detail.buildHighlightScenes
import com.handplus.handballrecorder.ui.labels.DateLabel
import com.handplus.handballrecorder.ui.labels.PhaseLabel
import com.handplus.handballrecorder.ui.labels.displayName
import com.handplus.handballrecorder.ui.labels.label
import com.handplus.handballrecorder.ui.list.FeedUiState
import com.handplus.handballrecorder.ui.list.ListTab
import com.handplus.handballrecorder.ui.list.MatchListScreen
import com.handplus.handballrecorder.ui.list.MatchListUiState
import com.handplus.handballrecorder.ui.playback.ClipProgression
import com.handplus.handballrecorder.ui.playback.rememberClipPlaybackController
import com.handplus.handballrecorder.ui.theme.HandballRecorderTheme
import com.handplus.handballrecorder.ui.video.YouTubePlayerController
import com.handplus.handballrecorder.ui.video.rememberYouTubePlayerController
import io.github.kinjoryura.handballtoolkit.ControlFact
import io.github.kinjoryura.handballtoolkit.FactAnchor
import io.github.kinjoryura.handballtoolkit.MatchClock
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.PhaseKind
import io.github.kinjoryura.handballtoolkit.PhaseSummaryLine
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.PlayFact
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerStatLine
import io.github.kinjoryura.handballtoolkit.ResolvedFact
import io.github.kinjoryura.handballtoolkit.SampleHighlightSummaryV2
import io.github.kinjoryura.handballtoolkit.SampleMatchSummaryV2
import io.github.kinjoryura.handballtoolkit.ScoreProgressionPhaseSpan
import io.github.kinjoryura.handballtoolkit.ScoreProgressionPoint
import io.github.kinjoryura.handballtoolkit.ScoreProgressionProjection
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.StoppagePayload
import io.github.kinjoryura.handballtoolkit.TeamSummaryLine
import io.github.kinjoryura.handballtoolkit.VideoClock
import io.github.kinjoryura.handballtoolkit.VideoProvider
import io.github.kinjoryura.handballtoolkit.VideoSource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.util.UUID

/**
 * 全画面のスクショを `app/build/screen-catalog/<名前>/` に撮る（名前は `-PscreenCatalog=`。無ければ `latest`）。画面を変えた PR に貼る「前と後」の画像になる。
 *
 * ファイルの名前は `screen-<docs/screens.json の id>[@<同じ画面の別の姿>].png`。
 * 何も変えずに 2 回撮って同じに写ること（今の時刻や乱数を映さない）。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ja-w411dp-h914dp-port-420dpi")
class ScreenCatalogTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun matchList() {
        show { MatchList(MatchListUiState(matches = FeedUiState.Success(MATCHES))) }
        shoot("match-list")
        compose.onNodeWithContentDescription("メニュー").performClick()
        shoot("app-menu")
    }

    @Test
    fun matchListLoading() {
        compose.mainClock.autoAdvance = false
        show { MatchList(MatchListUiState()) }
        shoot("match-list-loading")
    }

    @Test
    fun matchListError() {
        show { MatchList(MatchListUiState(matches = FeedUiState.Error(FeedResult.Unreachable("")))) }
        shoot("match-list-error")
    }

    @Test
    fun matchListEmpty() {
        show { MatchList(MatchListUiState(matches = FeedUiState.Success(MATCHES.filterNot { it.hasVideo }))) }
        shoot("match-list-empty")
    }

    @Test
    fun highlightList() {
        show { MatchList(MatchListUiState(tab = ListTab.HIGHLIGHT, highlights = FeedUiState.Success(HIGHLIGHTS))) }
        shoot("highlight-list")
    }

    @Test
    fun matchDetail() {
        show { MatchDetail(MatchDetailUiState.Ready(MATCH)) }
        shoot("match-detail")
        // この行は選手名が長い。名前に押されて、種別のしるしが消えないこと。
        compose.onNodeWithText(PlayEventKind.YELLOW_CARD.label).assertIsDisplayed()
    }

    @Test
    fun matchDetailWithVideo() {
        show { MatchDetail(MatchDetailUiState.Ready(MATCH.copy(videoSource = VIDEO)), rememberYouTubePlayerController()) }
        shoot("match-detail@動画あり")
    }

    @Test
    fun matchDetailError() {
        show { MatchDetail(MatchDetailUiState.Error(FeedResult.NotFound)) }
        shoot("match-detail-error")
    }

    @Test
    fun matchSummary() {
        RuntimeEnvironment.setQualifiers("+h1700dp")
        show { MatchSummaryScreen(state = MatchDetailUiState.Ready(MATCH), onBack = {}, onRetry = {}) }
        shoot("match-summary")
    }

    @Test
    fun highlightDetail() {
        show {
            val player = rememberYouTubePlayerController()
            HighlightDetailScreen(
                state = HighlightDetailUiState.Ready(HIGHLIGHT),
                onBack = {},
                onRetry = {},
                onSeek = {},
                player = player,
                playback = rememberClipPlaybackController(player),
            )
        }
        shoot("highlight-detail")
    }

    @Composable
    private fun MatchList(state: MatchListUiState) = MatchListScreen(
        state = state,
        onSelectTab = {},
        onSelectVideoFilter = {},
        onRetry = {},
        onRefresh = {},
        onOpen = { _, _ -> },
    )

    @Composable
    private fun MatchDetail(state: MatchDetailUiState, player: YouTubePlayerController? = null) = MatchDetailScreen(
        state = state,
        onBack = {},
        onOpenSummary = {},
        onRetry = {},
        onSeek = {},
        player = player,
    )

    private fun show(content: @Composable () -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            .setContent { HandballRecorderTheme(content = content) }
    }

    private fun shoot(name: String) {
        compose.waitForIdle()
        val file = File(checkNotNull(System.getProperty("screenCatalogDir")), "screen-$name.png")
        check(!file.exists()) { "$file を 2 回撮っている" }
        file.parentFile?.mkdirs()
        // 開いているダイアログやメニューの窓も重ねて写る。
        val screen = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        file.outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        /** どのタイムゾーンで見ても同じ日になる時刻。 */
        val DATE: Instant = Instant.parse("2026-04-10T12:00:00Z")

        val MATCHES = listOf(
            SampleMatchSummaryV2("a", "A高校 vs B高校", "県大会 準決勝", DATE, 28, 25, hasVideo = true),
            SampleMatchSummaryV2("b", "とても長い名前のハンドボールクラブ vs C大学ハンドボール部", null, DATE, 31, 31, hasVideo = true),
            SampleMatchSummaryV2("c", "D中学校 vs E中学校", "練習試合", DATE, 9, 14, hasVideo = false),
        )
        val HIGHLIGHTS = listOf(
            SampleHighlightSummaryV2("h", "7 番の全得点", null, DATE, "A高校", "B高校", 8, true),
        )
        val VIDEO = VideoSource(VideoProvider.YOUTUBE, "xxxxxxxxxxx")

        fun id(n: Long) = UUID(0, n)

        val HOME = id(1)
        val AWAY = id(2)
        val PLAYERS = listOf(
            Player(id(11), HOME, "選手一", 7),
            Player(id(12), HOME, "選手二", 10),
            Player(id(21), AWAY, "選手三", 3),
            Player(id(22), AWAY, "とても長い名前の選手四", 99),
        )

        fun play(n: Long, seconds: Double, kind: PlayEventKind, player: Player?, title: String? = null) = resolved(
            n,
            seconds,
            MatchFactPayload.Play(
                PlayFact(
                    kind = kind,
                    teamId = player?.teamId,
                    playerId = player?.id,
                    title = title,
                    anchor = FactAnchor.MatchClock(MatchClock(seconds)),
                ),
            ),
        )

        fun resolved(n: Long, seconds: Double, payload: MatchFactPayload) = ResolvedFact(
            fact = MatchFact(id(n), DATE, payload),
            resolvedMatchClock = MatchClock(seconds),
            resolvedVideoClock = VideoClock(seconds + 60),
        )

        val MATCH = MatchDetailContent(
            title = "A高校 vs B高校",
            date = DATE,
            homeTeamName = "A高校",
            awayTeamName = "B高校",
            homeScore = 2,
            awayScore = 1,
            videoSource = null,
            timeline = listOf(
                TimelineGroup(
                    id(101),
                    PhaseLabel.regularName(0),
                    listOf(
                        play(201, 65.0, PlayEventKind.GOAL, PLAYERS[0]),
                        play(202, 130.0, PlayEventKind.SHOT_MISSED, PLAYERS[2]),
                        play(203, 300.0, PlayEventKind.YELLOW_CARD, PLAYERS[3]),
                        play(204, 620.0, PlayEventKind.GOAL, PLAYERS[3]),
                        resolved(
                            205,
                            900.0,
                            MatchFactPayload.Control(
                                ControlFact.Stoppage(
                                    StoppagePayload(StoppageKind.TIMEOUT, FactAnchor.MatchClock(MatchClock(900.0))),
                                ),
                            ),
                        ),
                    ),
                ),
                TimelineGroup(
                    id(102),
                    PhaseLabel.regularName(1),
                    listOf(
                        play(206, 1900.0, PlayEventKind.TWO_MINUTE_SUSPENSION, PLAYERS[2]),
                        play(207, 2400.0, PlayEventKind.GOAL, PLAYERS[1]),
                        play(208, 3000.0, PlayEventKind.FREE_NOTE, PLAYERS[0], "ナイスパス"),
                    ),
                ),
            ),
            homeTeamId = HOME,
            isHomeOnLeft = true,
            playersById = PLAYERS.associateBy { it.id },
            homeTeamLine = TeamSummaryLine(HOME, 2, 0),
            awayTeamLine = TeamSummaryLine(AWAY, 1, 1),
            phaseStats = listOf(
                PhaseSummaryLine(id(101), PhaseKind.REGULAR, 0, 1, 0, 1, 1),
                PhaseSummaryLine(id(102), PhaseKind.REGULAR, 1, 1, 0, 0, 0),
            ).map { PhaseStatBlock(PhaseLabel.label(it), it) },
            homePlayerStats = listOf(PlayerStatLine(PLAYERS[0].id, 1, 0), PlayerStatLine(PLAYERS[1].id, 1, 0)),
            awayPlayerStats = listOf(PlayerStatLine(PLAYERS[3].id, 1, 0), PlayerStatLine(PLAYERS[2].id, 0, 1)),
            scoreProgression = ScoreProgressionProjection(
                points = listOf(
                    ScoreProgressionPoint(0.0, 0, 0),
                    ScoreProgressionPoint(65.0, 1, 0),
                    ScoreProgressionPoint(620.0, 1, 1),
                    ScoreProgressionPoint(2400.0, 2, 1),
                ),
                phaseSpans = listOf(
                    ScoreProgressionPhaseSpan(id(101), 0, 0.0, 1800.0),
                    ScoreProgressionPhaseSpan(id(102), 1, 1800.0, 3600.0),
                ),
                totalSeconds = 3600.0,
                maxAbsDiff = 1,
            ),
        )

        val HIGHLIGHT_FACTS = listOf(
            play(301, 12.0, PlayEventKind.GOAL, PLAYERS[0]),
            play(302, 40.0, PlayEventKind.FREE_NOTE, PLAYERS[1], "ナイスパス"),
            play(303, 75.0, PlayEventKind.YELLOW_CARD, PLAYERS[0]),
        )
        val HIGHLIGHT_CLIPS = ClipProgression.clips(HIGHLIGHT_FACTS)
        val HIGHLIGHT = HighlightDetailContent(
            title = "7 番の全得点",
            subtitle = "A高校 vs B高校・${DateLabel.ymd(DATE)}",
            videoSource = VIDEO,
            scenes = buildHighlightScenes(HIGHLIGHT_FACTS, PLAYERS.associateBy { it.id }, HIGHLIGHT_CLIPS),
            clips = HIGHLIGHT_CLIPS,
            playerStats = listOf(HighlightPlayerStat(PLAYERS[0].displayName, PlayerStatLine(PLAYERS[0].id, 1, 0))),
        )
    }
}
