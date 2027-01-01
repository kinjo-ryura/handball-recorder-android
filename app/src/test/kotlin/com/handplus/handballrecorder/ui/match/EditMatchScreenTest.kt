package com.handplus.handballrecorder.ui.match

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.team.TeamListItem
import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchConfiguration
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.VideoProvider
import io.github.kinjoryura.handballtoolkit.VideoSource
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class EditMatchScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val saved = mutableListOf<Match>()
    private var isClosed = false

    @Test
    fun `題だけを直すと、ほかは元のまま残って閉じる`() {
        show(hasRecords = true)
        compose.onNodeWithText("タイトル（例: 〇〇大会 決勝）").performTextInput(" 決勝 ")
        press("保存")
        assertEquals(listOf(MATCH.copy(title = "決勝")), saved)
        assertEquals(true, isClosed)
    }

    @Test
    fun `チームは、記録が無い間だけ替えられる`() {
        show(hasRecords = false)
        compose.onNodeWithText("ホームチーム").assertIsEnabled().performClick()
        press("C高校")
        press("保存")
        assertEquals(listOf(MATCH.copy(homeTeamId = TEAMS[2].team.id)), saved)
    }

    @Test
    fun `記録があると、チームを替えられず、動画を替える前に確かめる`() {
        show(hasRecords = true)
        compose.onNodeWithText("ホームチーム").assertIsNotEnabled()
        compose.onNodeWithText(URL).performTextReplacement("https://youtu.be/yyyyyyyyyyy")
        press("保存")
        assertEquals(emptyList<Match>(), saved)
        press("変更する")
        assertEquals(
            listOf(MATCH.copy(configuration = MatchConfiguration.Video(VideoSource(VideoProvider.YOUTUBE, "yyyyyyyyyyy")))),
            saved,
        )
    }

    @Test
    fun `同じ動画の、書き方が違う URL なら確かめない`() {
        show(hasRecords = true)
        compose.onNodeWithText(URL).performTextReplacement("https://youtu.be/xxxxxxxxxxx?si=a")
        press("保存")
        assertEquals(listOf(MATCH), saved)
    }

    @Test
    fun `保存している間は、端末の「戻る」でも閉じない`() {
        val saving = CompletableDeferred<Unit>()
        val activity = show(hasRecords = true, onSave = { saving.await() })
        press("保存")
        activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        assertEquals(false, isClosed)
        saving.complete(Unit)
        compose.waitForIdle()
        assertEquals(true, isClosed)
    }

    @Test
    fun `日付を替えても、並び順になる時刻は残る`() {
        assertEquals(Instant.parse("2026-05-01T09:30:15Z"), MATCH.date.movedTo(LocalDate.of(2026, 5, 1), ZoneOffset.UTC))
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun show(hasRecords: Boolean, onSave: suspend (Match) -> Unit = { saved += it }): ComponentActivity {
        val facts = if (hasRecords) listOf(timeout(UUID(0, 101), 0.0, 60.0)) else emptyList()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            EditMatchScreen(
                content = OwnMatchContent(MATCH, DETAIL, emptyList(), facts),
                teams = Stored.Ready(TEAMS),
                onRetryTeams = {},
                onSave = onSave,
                onDelete = {},
                onClose = { isClosed = true },
            )
        }
        compose.waitForIdle()
        return activity
    }

    private companion object {
        const val URL = "https://www.youtube.com/watch?v=xxxxxxxxxxx"
        val HOME = UUID(0, 1)
        val AWAY = UUID(0, 2)
        val TEAMS = listOf(Team(HOME, "A高校"), Team(AWAY, "B高校"), Team(UUID(0, 3), "C高校")).map { TeamListItem(it, 0) }
        val MATCH = videoMatch(UUID(0, 500), HOME, AWAY, Instant.parse("2026-04-10T09:30:15Z"))
        val DETAIL = emptyDetail(HOME, AWAY).copy(videoSource = VideoSource(VideoProvider.YOUTUBE, "xxxxxxxxxxx"))
    }
}
