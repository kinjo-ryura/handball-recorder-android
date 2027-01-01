package com.handplus.handballrecorder.ui.match

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.detail.MatchDetailContent
import com.handplus.handballrecorder.ui.detail.TimelineGroup
import com.handplus.handballrecorder.ui.video.rememberYouTubePlayerController
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.MatchTimerState
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseKind
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.TeamSummaryLine
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import java.time.Instant
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class OwnMatchScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val recorder = FakeMatchRecorder()
    private var content by mutableStateOf(content(listOf(HOME_PLAYER, AWAY_PLAYER)))
    private var live by mutableStateOf<LiveMatchProjection?>(liveMatch(MatchTimerState.PLAYING, 0))
    private var moment: VideoMoment? = VideoMoment(100.0, isPlaying = true)

    @Test
    fun `得点は、攻めているチームの選手を押した瞬間に、ボタンを押したときの位置で記録する`() {
        show()
        press("得点")
        moment = VideoMoment(130.0, isPlaying = true)
        compose.onNodeWithText("相手").assertDoesNotExist()
        press("味方")

        assertEquals(listOf(Play(PlayEventKind.GOAL, HOME, HOME_PLAYER.id) to 100.0), recorder.log)
        compose.onNodeWithText("得点を記録").assertDoesNotExist()
    }

    @Test
    fun `選手を選んでいる間に攻めているチームを替えると、そのチームの選手になる`() {
        show()
        press("シュートミス")
        press("B高校")
        press("相手")
        assertEquals(listOf(Play(PlayEventKind.SHOT_MISSED, AWAY, AWAY_PLAYER.id) to 100.0), recorder.log)
    }

    @Test
    fun `足りない選手をその場で登録しても、得点の位置は残る`() {
        content = content(emptyList())
        show()
        press("得点")
        moment = VideoMoment(130.0, isPlaying = true)
        press("選手を追加")
        compose.onNodeWithText("選手名").performTextInput("味方")
        press("保存")
        content = content(listOf(recorder.log.single() as Player))
        press("味方")
        assertEquals(100.0, (recorder.log.last() as Pair<*, *>).second)
    }

    @Test
    fun `記録できない間は押せず、理由が出る`() {
        live = null
        show()
        listOf("シュートミス", "得点", "メモ").forEach { compose.onNodeWithText(it).assertIsNotEnabled() }
        compose.onNodeWithText("動画を再生すると記録できます").assertExists()
        live = liveMatch(MatchTimerState.PLAYING, 0)
        compose.onNodeWithText("得点").assertIsEnabled()
    }

    @Test
    fun `位置を読めなければ、選手を選ばせずに知らせる`() {
        moment = null
        show()
        press("得点")
        compose.onNodeWithText(MOMENT_MISSING).assertExists()
        compose.onNodeWithText("得点を記録").assertDoesNotExist()
    }

    @Test
    fun `メモは、題か本文のどちらかを書けば記録できる`() {
        show()
        press("メモ")
        compose.onNodeWithText("記録").assertIsNotEnabled()
        compose.onNodeWithText("タイトル（例: 守備陣の連携が良い）").performTextInput(" 速攻 ")
        press("記録")
        assertEquals(listOf(Play(PlayEventKind.FREE_NOTE, null, null, "速攻") to 100.0), recorder.log)
    }

    @Test
    fun `カードは選手を選ぶまで記録できず、メモの欄に書いた文は付けない`() {
        show()
        press("メモ")
        compose.onNodeWithText("タイトル（例: 守備陣の連携が良い）").performTextInput("速攻")
        press("2分間退場")
        compose.onNodeWithText("記録").assertIsNotEnabled()
        press("味方")
        press("記録")
        assertEquals(listOf(Play(PlayEventKind.TWO_MINUTE_SUSPENSION, HOME, HOME_PLAYER.id) to 100.0), recorder.log)
    }

    @Test
    fun `進行から前半を始め、終える`() {
        live = liveMatch(MatchTimerState.BEFORE_MATCH)
        content = content(emptyList(), phases = emptyList())
        show()
        openProgress()
        press("前半を始める")
        content = content(emptyList())
        live = liveMatch(MatchTimerState.PLAYING, 0)
        openProgress()
        press("前半を終える")
        assertEquals(listOf("start 100.0", "end 100.0"), recorder.log)
    }

    @Test
    fun `中断は、理由を書くと、中断を押したときの位置で記録する`() {
        show()
        openProgress()
        press("中断")
        moment = VideoMoment(130.0, isPlaying = true)
        compose.onNodeWithText("記録").assertIsNotEnabled()
        compose.onNodeWithText("理由", substring = true).performTextInput("床の清掃")
        press("記録")
        assertEquals(listOf("PAUSE 100.0 床の清掃"), recorder.log)
    }

    @Test
    fun `前半の位置が分かる行が進行に出て、消せる`() {
        show()
        openProgress()
        // 右上の「削除」は試合の方。
        compose.onNode(hasText("削除") and hasAnyAncestor(hasScrollAction())).performScrollTo().performClick()
        compose.onNodeWithText("この進行イベントを削除しますか？").assertExists()
        compose.onNode(hasText("削除") and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
        assertEquals(listOf("delete ${PHASE.factId}"), recorder.log)
    }

    @Test
    fun `サマリを開いて戻っても、攻めているチームは替わらない`() {
        show()
        press("B高校")
        press("サマリ")
        compose.onNodeWithContentDescription("進行を開く", substring = true).assertDoesNotExist()
        press("戻る")
        compose.onNodeWithContentDescription("進行を開く", substring = true).assertExists()
        press("得点")
        compose.onNodeWithText("相手").assertExists()
    }

    @Test
    fun `書いている途中で画面が作り直されても、文も、押したときの位置も残る`() {
        val activity = show()
        press("メモ")
        compose.onNodeWithText("タイトル（例: 守備陣の連携が良い）").performTextInput("速攻")
        moment = VideoMoment(130.0, isPlaying = true)
        show(activity.recreate())
        press("記録")
        assertEquals(listOf(Play(PlayEventKind.FREE_NOTE, null, null, "速攻") to 100.0), recorder.log)
    }

    private fun openProgress() {
        compose.onNodeWithContentDescription("進行を開く", substring = true).performClick()
        compose.waitForIdle()
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun show(
        activity: ActivityController<ComponentActivity> = Robolectric.buildActivity(ComponentActivity::class.java).setup(),
    ): ActivityController<ComponentActivity> {
        activity.get().setContent {
            OwnMatchScreen(
                state = Stored.Ready(content),
                live = live,
                readMoment = { moment },
                recorder = recorder,
                onRetry = {},
                onBack = {},
                onDelete = {},
                player = rememberYouTubePlayerController(),
            )
        }
        compose.waitForIdle()
        return activity
    }

    private companion object {
        val HOME = UUID(0, 1)
        val AWAY = UUID(0, 2)
        val HOME_PLAYER = Player(UUID(0, 11), HOME, "味方", 7)
        val AWAY_PLAYER = Player(UUID(0, 21), AWAY, "相手", 3)
        val PHASE = Phase(UUID(0, 101), PhaseKind.REGULAR, 0.0, 1800.0, 60.0, 1860.0)

        fun content(players: List<Player>, phases: List<Phase> = listOf(PHASE)) = OwnMatchContent(
            MatchDetailContent(
                title = "A高校 vs B高校",
                date = Instant.EPOCH,
                homeTeamName = "A高校",
                awayTeamName = "B高校",
                homeScore = 0,
                awayScore = 0,
                videoSource = null,
                timeline = phases.map { TimelineGroup(it.factId, "前半", emptyList()) },
                homeTeamId = HOME,
                isHomeOnLeft = true,
                playersById = players.associateBy { it.id },
                homeTeamLine = TeamSummaryLine(HOME, 0, 0),
                awayTeamLine = TeamSummaryLine(AWAY, 0, 0),
                phaseStats = emptyList(),
                homePlayerStats = emptyList(),
                awayPlayerStats = emptyList(),
                scoreProgression = null,
            ),
            phases,
            progress = phases.map { ProgressItem(it.factId, "前半", it.matchElapsedStart, it.videoElapsedStart) },
        )
    }
}
