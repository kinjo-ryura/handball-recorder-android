package com.handplus.handballrecorder.ui.match

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.team.TeamListItem
import io.github.kinjoryura.handballtoolkit.DomainValidationIssue
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.MatchValidationError
import io.github.kinjoryura.handballtoolkit.userMessage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class CreateMatchScreenTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private var teams by mutableStateOf(emptyList<TeamListItem>())
    private val saved = mutableListOf<NewMatch>()
    private val created = mutableListOf<MatchId>()

    @Test
    fun `チームが 1 つも無くても、ここで 2 つ作って試合を作れる`() {
        show()
        createTeam("A高校")
        createTeam("B高校")
        compose.onNodeWithText("チームを作成").assertDoesNotExist()
        compose.onNodeWithText("作成").assertIsNotEnabled()
        compose.onNodeWithText("YouTube の URL（必須）").performTextInput("https://youtu.be/a_b-c1234XY?si=x")
        compose.onNodeWithText("作成").performClick()
        compose.waitForIdle()

        val match = saved.single()
        assertEquals(listOf("A高校", "B高校"), listOf(match.homeTeamId, match.awayTeamId).map { id -> teams.single { it.team.id == id }.team.name })
        assertEquals("a_b-c1234XY", match.videoId)
        assertEquals(TODAY, match.date)
        assertEquals(listOf(match.id), created)
    }

    @Test
    fun `読めない URL では作れず、直すと作れる`() {
        show()
        createTeam("A高校")
        createTeam("B高校")
        compose.onNodeWithText("YouTube の URL（必須）").performTextInput("https://example.com/")
        compose.onNodeWithText("URL が認識できません", substring = true).assertExists()
        compose.onNodeWithText("作成").assertIsNotEnabled()
        compose.onNodeWithText("https://example.com/").performTextReplacement("https://youtu.be/a_b-c1234XY")
        compose.onNodeWithText("URL が認識できません", substring = true).assertDoesNotExist()
        compose.onNodeWithText("作成").assertIsEnabled()
    }

    @Test
    fun `両方に同じチームを選ぶと、理由が出て作れない`() {
        show()
        createTeam("A高校")
        createTeam("B高校")
        compose.onNodeWithText("YouTube の URL（必須）").performTextInput("https://youtu.be/a_b-c1234XY")
        compose.onNodeWithText("B高校").performClick()
        compose.onAllNodesWithText("A高校").onLast().performClick()
        val reason = DomainValidationIssue.Match(MatchValidationError.SameTeamOnBothSides)
            .userMessage(InstrumentationRegistry.getInstrumentation().targetContext).body
        compose.onNodeWithText(reason).assertExists()
        compose.onNodeWithText("作成").assertIsNotEnabled()
    }

    private fun createTeam(name: String) {
        compose.onNodeWithText("チームを作成").performClick()
        compose.onNodeWithText("チーム名").performTextInput(name)
        compose.onNodeWithText("保存").performClick()
        compose.waitForIdle()
    }

    private fun show() = Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent {
        CreateMatchScreen(
            teams = Stored.Ready(teams),
            today = TODAY,
            onRetry = {},
            onSaveTeam = { teams = teams + TeamListItem(it, 0) },
            onSave = { saved += it },
            onCreated = { created += it },
            onBack = {},
        )
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 4, 10)
    }
}
