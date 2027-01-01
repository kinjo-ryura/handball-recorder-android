package com.handplus.handballrecorder.ui

import android.graphics.Bitmap
import android.view.Gravity
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import com.handplus.handballrecorder.data.FeedResult
import com.handplus.handballrecorder.ui.common.Stored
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
import com.handplus.handballrecorder.ui.list.OwnMatchItem
import com.handplus.handballrecorder.ui.match.CreateMatchScreen
import com.handplus.handballrecorder.ui.match.EditMatchScreen
import com.handplus.handballrecorder.ui.match.FakeMatchRecorder
import com.handplus.handballrecorder.ui.match.OwnMatchContent
import com.handplus.handballrecorder.ui.match.OwnMatchScreen
import com.handplus.handballrecorder.ui.match.VideoMoment
import com.handplus.handballrecorder.ui.match.liveMatch
import com.handplus.handballrecorder.ui.match.resolvedAt
import com.handplus.handballrecorder.ui.match.timeout
import com.handplus.handballrecorder.ui.match.phaseStart
import com.handplus.handballrecorder.ui.match.videoAnchor
import com.handplus.handballrecorder.ui.match.videoMatch
import com.handplus.handballrecorder.ui.playback.ClipProgression
import com.handplus.handballrecorder.ui.playback.rememberClipPlaybackController
import com.handplus.handballrecorder.ui.team.TeamDetail
import com.handplus.handballrecorder.ui.team.TeamDetailScreen
import com.handplus.handballrecorder.ui.team.TeamListItem
import com.handplus.handballrecorder.ui.team.TeamListScreen
import com.handplus.handballrecorder.ui.theme.HandballRecorderTheme
import com.handplus.handballrecorder.ui.video.YouTubePlayerController
import com.handplus.handballrecorder.ui.video.rememberYouTubePlayerController
import io.github.kinjoryura.handballtoolkit.CoreWriteException
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.MatchTimerState
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseKind
import io.github.kinjoryura.handballtoolkit.PhaseSummaryLine
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.PlayFact
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerStatLine
import io.github.kinjoryura.handballtoolkit.SampleHighlightSummaryV2
import io.github.kinjoryura.handballtoolkit.SampleMatchSummaryV2
import io.github.kinjoryura.handballtoolkit.ScoreProgressionPhaseSpan
import io.github.kinjoryura.handballtoolkit.ScoreProgressionPoint
import io.github.kinjoryura.handballtoolkit.ScoreProgressionProjection
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamSummaryLine
import io.github.kinjoryura.handballtoolkit.VideoProvider
import io.github.kinjoryura.handballtoolkit.VideoSource
import org.junit.Assert.assertTrue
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
import java.time.LocalDate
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
    fun ownMatchList() {
        show { MatchList(MatchListUiState(), Stored.Ready(OWN_MATCHES)) }
        shoot("own-match-list")
    }

    @Test
    fun ownMatchListEmpty() {
        show { MatchList(MatchListUiState(), Stored.Ready(emptyList())) }
        shoot("own-match-list-empty")
    }

    @Test
    fun matchCreate() {
        show { CreateMatch(TEAMS) }
        compose.onNodeWithText("ホームチーム").performClick()
        shoot("match-create-team")
        compose.onAllNodesWithText("A高校").onLast().performClick()
        compose.onNodeWithText("アウェイチーム").performClick()
        compose.onNodeWithText("とても長い名前", substring = true).performClick()
        compose.onNodeWithText("YouTube の URL（必須）").performTextInput("https://www.youtube.com/watch?v=xxxxxxxxxxx&list=PLxxxxxxxxxxxxxxxx")
        shoot("match-create")
        compose.onNodeWithText("日付").performClick()
        shoot("match-create-date")
    }

    @Test
    fun matchCreateWithoutTeams() {
        show { CreateMatch(emptyList()) }
        shoot("match-create-no-teams")
    }

    @Test
    fun matchCreateInvalid() {
        show { CreateMatch(TEAMS) }
        for (side in listOf("ホームチーム", "アウェイチーム")) {
            compose.onNodeWithText(side).performClick()
            compose.onAllNodesWithText("A高校").onLast().performClick()
        }
        compose.onNodeWithText("YouTube の URL（必須）").performTextInput("https://example.com/")
        shoot("match-create-invalid")
    }

    @Test
    fun ownMatchDetail() {
        showOwnMatch(OwnMatchContent(OWN_MATCH, EMPTY_MATCH, emptyList(), emptyList()), liveMatch(MatchTimerState.BEFORE_MATCH))
        shoot("own-match-empty")
    }

    @Test
    fun ownMatchEdit() {
        showOwnMatch(RECORDED_MATCH, liveMatch(MatchTimerState.PLAYING, 1, 3130.0))
        compose.onNodeWithText("編集").performClick()
        shoot("own-match-edit")
        compose.onNodeWithText("https://www.youtube.com", substring = true).performTextReplacement("https://youtu.be/yyyyyyyyyyy")
        compose.onNodeWithText("保存").performClick()
        shoot("own-match-change-video")
        compose.onAllNodesWithText("キャンセル").onLast().performClick()
        compose.onNodeWithText("この試合を削除").performScrollTo().performClick()
        shoot("own-match-delete")
    }

    @Test
    fun ownMatchEditRecords() {
        showOwnMatch(RECORDED_MATCH, liveMatch(MatchTimerState.PLAYING, 1, 3130.0))
        compose.onAllNodesWithText("得点").onFirst().performClick()
        shoot("own-match-record-selected")
        compose.onNodeWithText("削除").performClick()
        shoot("own-match-record-delete")
        compose.onNodeWithText("キャンセル").performClick()
        compose.onNode(hasText("編集") and hasAnyAncestor(hasScrollAction())).performClick()
        shoot("own-match-record-edit")
        compose.onNodeWithText("メモ").performClick()
        shoot("own-match-record-edit@メモに変える")
        compose.onNodeWithText("キャンセル").performClick()

        compose.onNodeWithContentDescription("進行を開く", substring = true).performClick()
        compose.onAllNodesWithText("編集").onFirst().performClick()
        shoot("own-match-phase-edit")
        compose.onNodeWithText("キャンセル").performClick()
        compose.onAllNodesWithText("編集")[1].performClick()
        compose.onNodeWithText("中断").performClick()
        shoot("own-match-stoppage-edit")
    }

    @Test
    fun ownMatchRecording() {
        showOwnMatch(RECORDED_MATCH, liveMatch(MatchTimerState.PLAYING, 1, 3130.0))
        shoot("own-match-detail")
        compose.onNodeWithText("サマリ").performClick()
        shoot("own-match-summary")
        compose.onNodeWithText("戻る").performClick()

        compose.onNodeWithContentDescription("進行を開く", substring = true).performClick()
        shoot("own-match-progress")
        compose.onNodeWithText("中断").performClick()
        shoot("own-match-pause")
        compose.onNodeWithText("キャンセル").performClick()
        compose.onNodeWithText("閉じる").performClick()

        compose.onNodeWithText("B高校").performClick()
        compose.onAllNodesWithText("得点").onLast().performClick()
        shoot("own-match-pick-player")
        compose.onNodeWithText("選手を追加").performClick()
        shoot("own-match-add-player")
        compose.onNodeWithText("キャンセル").performClick()
        compose.onNodeWithText("キャンセル").performClick()

        compose.onAllNodesWithText("メモ").onLast().performClick()
        shoot("own-match-note")
        compose.onNodeWithText("イエローカード").performClick()
        compose.onNodeWithText("#3").performClick()
        shoot("own-match-card")
    }

    private fun showOwnMatch(content: OwnMatchContent, live: LiveMatchProjection) = show {
        OwnMatchScreen(
            state = Stored.Ready(content),
            live = live,
            readMoment = { VideoMoment(3190.0, isPlaying = true) },
            recorder = FakeMatchRecorder(),
            onRetry = {},
            onBack = {},
            player = rememberYouTubePlayerController(),
            editMatch = { match, onClose -> EditMatchScreen(match, Stored.Ready(TEAMS), {}, {}, {}, onClose) },
        )
    }

    @Test
    fun matchList() {
        show { MatchList(MatchListUiState(tab = ListTab.MATCH, matches = FeedUiState.Success(MATCHES))) }
        shoot("match-list")
        compose.onNodeWithContentDescription("メニュー").performClick()
        shoot("app-menu")
    }

    @Test
    fun matchListLoading() {
        compose.mainClock.autoAdvance = false
        show { MatchList(MatchListUiState(tab = ListTab.MATCH)) }
        shoot("match-list-loading")
    }

    @Test
    fun matchListError() {
        show { MatchList(MatchListUiState(tab = ListTab.MATCH, matches = FeedUiState.Error(FeedResult.Unreachable("")))) }
        shoot("match-list-error")
    }

    @Test
    fun matchListEmpty() {
        show { MatchList(MatchListUiState(tab = ListTab.MATCH, matches = FeedUiState.Success(MATCHES.filterNot { it.hasVideo }))) }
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
    fun matchDetailSlightlyLargeText() {
        showLongNames(fontScale = 1.15f)
        assertRowsReadable()
    }

    @Test
    fun matchDetailLargeText() {
        showLongNames(fontScale = 1.5f)
        shoot("match-detail@文字1.5倍")
        assertRowsReadable()
    }

    @Test
    fun matchDetailLargestText() {
        showLongNames(fontScale = 2f)
        shoot("match-detail@文字2倍")
        assertRowsReadable()
    }

    private fun showLongNames(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        show { MatchDetail(MatchDetailUiState.Ready(LONG_NAMES_MATCH)) }
    }

    /** どちらの側の行も、しるしは欠けず、名前は背番号と頭の 2 文字が読めること。 */
    private fun assertRowsReadable() {
        for (kind in listOf(PlayEventKind.YELLOW_CARD, PlayEventKind.SHOT_MISSED)) assertShown(kind.label, kind.label.length)
        for (player in LONG_NAME_PLAYERS) assertShown(player.displayName, player.displayName.indexOf(player.name) + 2)
    }

    /** [text] が出る 2 行とも、頭の [atLeast] 文字が見えること。 */
    private fun assertShown(text: String, atLeast: Int) {
        val nodes = compose.onAllNodesWithText(text).assertCountEquals(2)
        for (i in 0..1) {
            val layouts = mutableListOf<TextLayoutResult>()
            nodes[i].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout -> assertTrue(getLayout(layouts)) }
            val shown = layouts.single().getLineEnd(0, visibleEnd = true)
            assertTrue("「$text」が頭の $shown 文字しか見えない", shown >= atLeast)
        }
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

    @Test
    fun teamList() {
        show { TeamList(Stored.Ready(TEAMS)) }
        shoot("team-list")
        compose.onNodeWithContentDescription("チームを作成").performClick()
        shoot("team-create")
    }

    @Test
    fun teamListEmpty() {
        show { TeamList(Stored.Ready(emptyList())) }
        shoot("team-list-empty")
    }

    @Test
    fun teamListError() {
        show { TeamList(Stored.Failed) }
        shoot("team-list-error")
    }

    @Test
    fun teamDetail() {
        show { TeamDetail(ROSTER) }
        shoot("team-detail")
        compose.onNodeWithContentDescription("選手を登録").performClick()
        shoot("player-create")
    }

    @Test
    fun teamDetailEmpty() {
        show { TeamDetail(emptyList()) }
        shoot("team-detail-empty")
    }

    @Test
    fun teamEditAndDelete() {
        show { TeamDetail(ROSTER) }
        compose.onNodeWithContentDescription("チームを編集").performClick()
        shoot("team-edit")
        compose.onNodeWithText("削除").performClick()
        shoot("team-delete")
        compose.onNodeWithText("削除").performClick()
        shoot("team-delete-refused")
    }

    @Test
    fun playerEditAndDelete() {
        show { TeamDetail(ROSTER) }
        compose.onNodeWithText("選手一").performClick()
        shoot("player-edit")
        compose.onNodeWithText("削除").performClick()
        shoot("player-delete")
    }

    @Composable
    private fun TeamList(teams: Stored<List<TeamListItem>>) = TeamListScreen(
        teams = teams,
        onRetry = {},
        onOpen = {},
        onCreate = {},
        bottomBar = { HomeTabBar(HomeTab.TEAMS) {} },
    )

    @Composable
    private fun TeamDetail(players: List<Player>) = TeamDetailScreen(
        state = Stored.Ready(TeamDetail(Team(HOME, "A高校"), players)),
        onRetry = {},
        onBack = {},
        onSaveTeam = {},
        onDeleteTeam = { throw CoreWriteException.TeamInUse(2u) },
        onSavePlayer = {},
        onDeletePlayer = {},
    )

    @Composable
    private fun CreateMatch(teams: List<TeamListItem>) = CreateMatchScreen(
        teams = Stored.Ready(teams),
        today = LocalDate.of(2026, 4, 10),
        onRetry = {},
        onSaveTeam = {},
        onSave = {},
        onCreated = {},
        onBack = {},
    )

    @Composable
    private fun MatchList(
        state: MatchListUiState,
        ownMatches: Stored<List<OwnMatchItem>> = Stored.Loading,
    ) = MatchListScreen(
        state = state,
        ownMatches = ownMatches,
        onSelectTab = {},
        onSelectVideoFilter = {},
        onRetry = {},
        onRefresh = {},
        onOpen = { _, _ -> },
        onOpenOwn = {},
        onCreate = {},
        bottomBar = { HomeTabBar(HomeTab.MATCHES) {} },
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
            .setContent {
                HandballRecorderTheme {
                    // 押した跡の波紋は、撮る瞬間によって濃さが変わる。
                    CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)
                }
            }
    }

    private fun shoot(name: String) {
        compose.waitForIdle()
        val file = File(checkNotNull(System.getProperty("screenCatalogDir")), "screen-$name.png")
        check(!file.exists()) { "$file を 2 回撮っている" }
        file.parentFile?.mkdirs()
        InstrumentationRegistry.getInstrumentation().runOnMainSync(::prepareWindows)
        compose.waitForIdle()
        // 開いているダイアログやメニューの窓も重ねて写る。
        val screen = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        file.outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * 窓を、端末と同じに写る状態にする。
     *
     * - 描き直させる。中身ができる前に描いたものが残り、真っ白に写ることがある
     * - ダイアログを真ん中へ動かす。Robolectric は置く位置の指定（gravity）を見ずに、左上へ置く
     */
    private fun prepareWindows() {
        val views = WindowInspector.getGlobalWindowViews()
        val screen = views.first()
        for (view in views) {
            view.invalidate()
            val params = view.layoutParams as WindowManager.LayoutParams
            if (params.type != WindowManager.LayoutParams.TYPE_APPLICATION) continue
            params.gravity = Gravity.TOP or Gravity.START
            params.x = (screen.width - view.width) / 2
            params.y = (screen.height - view.height) / 2
            view.context.getSystemService(WindowManager::class.java).updateViewLayout(view, params)
        }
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

        val ROSTER = PLAYERS.filter { it.teamId == HOME } + listOf(
            Player(id(13), HOME, "とても長い名前の選手とても長い名前の選手", 99),
            Player(id(14), HOME, "背番号の無い選手"),
        )
        val TEAMS = listOf(
            TeamListItem(Team(HOME, "A高校"), 16),
            TeamListItem(Team(AWAY, "とても長い名前のハンドボールクラブとても長い名前"), 0),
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
                    anchor = videoAnchor(seconds + 60),
                ),
            ),
        )

        fun resolved(n: Long, seconds: Double, payload: MatchFactPayload) = resolvedAt(id(n), seconds, seconds + 60, payload)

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
                        timeout(id(205), 900.0, 960.0),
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

        val LONG_NAME_PLAYERS = listOf(Player(id(15), HOME, "とても長い名前の選手五", 88), PLAYERS[3])

        /** 幅を取るしるしと長い名前が、両方の側に並ぶ試合。 */
        val LONG_NAMES_MATCH = MATCH.copy(
            timeline = listOf(
                TimelineGroup(
                    id(101),
                    PhaseLabel.regularName(0),
                    listOf(
                        play(211, 65.0, PlayEventKind.YELLOW_CARD, LONG_NAME_PLAYERS[0]),
                        play(212, 125.0, PlayEventKind.YELLOW_CARD, LONG_NAME_PLAYERS[1]),
                        play(213, 185.0, PlayEventKind.SHOT_MISSED, LONG_NAME_PLAYERS[0]),
                        play(214, 245.0, PlayEventKind.SHOT_MISSED, LONG_NAME_PLAYERS[1]),
                    ),
                ),
            ),
            playersById = LONG_NAME_PLAYERS.associateBy { it.id },
        )

        val PHASES = listOf(
            Phase(id(101), PhaseKind.REGULAR, 0.0, 1800.0, 60.0, 1860.0),
            Phase(id(102), PhaseKind.REGULAR, 1800.0, 3600.0, 1860.0, 3660.0),
        )

        val OWN_MATCH = videoMatch(id(500), HOME, AWAY, DATE)
        val RECORDED_MATCH = OwnMatchContent(
            OWN_MATCH,
            MATCH.copy(videoSource = VIDEO),
            PHASES,
            facts = (PHASES.map(::phaseStart) + MATCH.timeline.flatMap { it.facts }).sortedBy { it.resolvedMatchClock?.elapsedSeconds },
        )

        /** 作ったばかりの試合。 */
        val EMPTY_MATCH = MATCH.copy(homeScore = 0, awayScore = 0, videoSource = VIDEO, timeline = emptyList())

        val OWN_MATCHES = listOf(ownMatch(501, "A高校", "B高校", 28, 25), ownMatch(502, "A高校", "とても長い名前のハンドボールクラブ", 0, 0))

        fun ownMatch(n: Long, home: String, away: String, homeScore: Long, awayScore: Long) = OwnMatchItem(
            match = videoMatch(id(n), HOME, AWAY, DATE),
            homeTeamName = home,
            awayTeamName = away,
            homeScore = homeScore,
            awayScore = awayScore,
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
