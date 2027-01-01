package com.handplus.handballrecorder.ui.match

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.detail.TimelineGroup
import com.handplus.handballrecorder.ui.labels.displayName
import com.handplus.handballrecorder.ui.video.rememberYouTubePlayerController
import io.github.kinjoryura.handballtoolkit.ControlFact
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.MatchTimerState
import io.github.kinjoryura.handballtoolkit.Phase
import io.github.kinjoryura.handballtoolkit.PhaseKind
import io.github.kinjoryura.handballtoolkit.PhaseStartPayload
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.PlayFact
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.ResolvedFact
import io.github.kinjoryura.handballtoolkit.TeamId
import kotlinx.coroutines.CompletableDeferred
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
    private var readMoment: suspend () -> VideoMoment? = { moment }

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
        compose.onNodeWithText("削除").performScrollTo().performClick()
        compose.onNodeWithText("この進行イベントを削除しますか？").assertExists()
        compose.onNode(hasText("削除") and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
        assertEquals(listOf("delete ${PHASE.factId}"), recorder.log)
    }

    @Test
    fun `前半の終わりを、いま見ている位置に直せる`() {
        show()
        openProgress()
        press("編集")
        moment = VideoMoment(2100.5, isPlaying = true)
        compose.onAllNodesWithText("現在位置を取り込む").onLast().performScrollTo().performClick()
        press("保存")
        val saved = (recorder.log.single() as MatchFact).payload as MatchFactPayload.Control
        assertEquals(
            PhaseStartPayload(PhaseKind.REGULAR, videoAnchor(60.0), videoAnchor(2100.5)),
            (saved.v1 as ControlFact.PhaseStart).v1,
        )
        compose.onNodeWithText("進行").assertExists()
    }

    @Test
    fun `行を押すと出る「編集」で選手を直すと、ほかの値は元のまま残る`() {
        content = content(listOf(HOME_PLAYER, HOME_PLAYER_2, AWAY_PLAYER), goals = listOf(GOAL))
        show()
        compose.onNodeWithText("削除").assertDoesNotExist()
        openGoalEditor()
        // 得点のチームは替えられない（相手の選手は選べない）。
        compose.onNodeWithText("相手").assertDoesNotExist()
        press("控え")
        press("保存")
        assertSaved(GOAL_PLAY.copy(playerId = HOME_PLAYER_2.id))
    }

    @Test
    fun `メモにしてチームを替えても、得点に戻すと元のチームになる`() {
        content = content(listOf(HOME_PLAYER, AWAY_PLAYER), goals = listOf(GOAL))
        show()
        openGoalEditor()
        press("メモ")
        compose.onNodeWithText("B高校").performScrollTo().performClick()
        compose.onNodeWithText("相手").assertExists()
        compose.onNodeWithText("得点").performScrollTo().performClick()
        compose.onNodeWithText("相手").assertDoesNotExist()
        compose.onNodeWithText("保存").assertIsNotEnabled()
        compose.onNodeWithText("味方").performScrollTo().performClick()
        press("保存")
        assertSaved(GOAL_PLAY)
    }

    @Test
    fun `位置を読み終わるまで、保存できない`() {
        val answer = CompletableDeferred<VideoMoment>()
        readMoment = { answer.await() }
        content = content(listOf(HOME_PLAYER), goals = listOf(GOAL))
        show()
        openGoalEditor()
        press("現在位置を取り込む")
        compose.onNodeWithText("保存").assertIsNotEnabled()
        answer.complete(VideoMoment(210.5, isPlaying = true))
        compose.waitForIdle()
        press("保存")
        assertSaved(GOAL_PLAY.copy(anchor = videoAnchor(210.5)))
    }

    @Test
    fun `位置は 1 秒ずつ動かせる`() {
        content = content(listOf(HOME_PLAYER), goals = listOf(GOAL))
        show()
        openGoalEditor()
        press("+1秒")
        press("保存")
        assertSaved(GOAL_PLAY.copy(anchor = videoAnchor(201.0)))
    }

    @Test
    fun `得点をメモに変えると、題か本文を書くまで保存できない`() {
        content = content(listOf(HOME_PLAYER), goals = listOf(GOAL))
        show()
        openGoalEditor()
        press("メモ")
        compose.onNodeWithText("保存").assertIsNotEnabled()
        compose.onNodeWithText("タイトル（例: 守備陣の連携が良い）").performTextInput("速攻")
        press("保存")
        assertSaved(GOAL_PLAY.copy(kind = PlayEventKind.FREE_NOTE, title = "速攻"))
    }

    @Test
    fun `直している途中で画面が作り直されても、直した所は残る`() {
        content = content(listOf(HOME_PLAYER), goals = listOf(GOAL))
        val activity = show()
        openGoalEditor()
        press("シュートミス")
        press("−10秒")
        show(activity.recreate())
        press("保存")
        assertSaved(GOAL_PLAY.copy(kind = PlayEventKind.SHOT_MISSED, anchor = videoAnchor(190.0)))
    }

    @Test
    fun `行を押すと出る「削除」で、確かめてから消す`() {
        content = content(listOf(HOME_PLAYER), goals = listOf(GOAL))
        show()
        pressGoalRow()
        pressInList("削除")
        compose.onNodeWithText("記録を削除しますか？").assertExists()
        compose.onNode(hasText("削除") and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
        assertEquals(listOf("delete ${GOAL.fact.id}"), recorder.log)
    }

    @Test
    fun `試合の編集でチームが替わっても、記録は今のチームに付く`() {
        show()
        press("B高校")
        press("編集")
        press("編集を閉じる")
        val newAway = UUID(0, 3)
        content = content(listOf(HOME_PLAYER, AWAY_PLAYER.copy(teamId = newAway)), away = newAway)
        compose.waitForIdle()
        press("得点")
        press("相手")
        assertEquals(listOf(Play(PlayEventKind.GOAL, newAway, AWAY_PLAYER.id) to 100.0), recorder.log)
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

    private fun pressGoalRow() {
        compose.onNodeWithText(HOME_PLAYER.displayName).performClick()
        compose.waitForIdle()
    }

    private fun openGoalEditor() {
        pressGoalRow()
        pressInList("編集")
    }

    /** 得点の記録が [play] に置き換わり、ほか（ID・記録した時刻）は元のまま。 */
    private fun assertSaved(play: PlayFact) =
        assertEquals(listOf(GOAL.fact.copy(payload = MatchFactPayload.Play(play))), recorder.log)

    /** 記録の行に付くボタンを押す（試合の「編集」は右上にある）。 */
    private fun pressInList(text: String) {
        compose.onNode(hasText(text) and hasAnyAncestor(hasScrollAction())).performClick()
        compose.waitForIdle()
    }

    private fun show(
        activity: ActivityController<ComponentActivity> = Robolectric.buildActivity(ComponentActivity::class.java).setup(),
    ): ActivityController<ComponentActivity> {
        activity.get().setContent {
            OwnMatchScreen(
                state = Stored.Ready(content),
                live = live,
                readMoment = readMoment,
                recorder = recorder,
                onRetry = {},
                onBack = {},
                player = rememberYouTubePlayerController(),
                editMatch = { _, onClose -> TextButton(onClose) { Text("編集を閉じる") } },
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

        val HOME_PLAYER_2 = Player(UUID(0, 12), HOME, "控え", 12)
        val GOAL_PLAY = PlayFact(PlayEventKind.GOAL, HOME, HOME_PLAYER.id, anchor = videoAnchor(200.25))
        val GOAL = resolvedAt(UUID(0, 201), 140.25, 200.25, MatchFactPayload.Play(GOAL_PLAY))

        fun content(
            players: List<Player>,
            phases: List<Phase> = listOf(PHASE),
            goals: List<ResolvedFact> = emptyList(),
            away: TeamId = AWAY,
        ) = OwnMatchContent(
            videoMatch(UUID(0, 500), HOME, away, Instant.EPOCH),
            emptyDetail(HOME, away, players).copy(timeline = phases.map { TimelineGroup(it.factId, "前半", goals) }),
            phases,
            facts = phases.map(::phaseStart) + goals,
        )
    }
}
