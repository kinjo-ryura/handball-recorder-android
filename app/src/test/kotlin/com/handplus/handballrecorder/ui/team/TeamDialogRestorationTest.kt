package com.handplus.handballrecorder.ui.team

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.handplus.handballrecorder.ui.common.Stored
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.Team
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/** ダイアログを開いたまま Activity が作り直されたとき（ダークテーマへの切り替え・裏でのプロセス終了）。 */
@RunWith(RobolectricTestRunner::class)
class TeamDialogRestorationTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val controller = Robolectric.buildActivity(ComponentActivity::class.java)
    private val saved = mutableListOf<Player>()

    @Test
    fun `編集の途中なら、打った文字が残る`() {
        controller.setup()
        show()
        compose.onNodeWithText("選手一").performClick()
        compose.onNodeWithText("7").performTextReplacement("17")

        controller.recreate()
        show()

        compose.onNodeWithText("選手を編集").assertIsDisplayed()
        compose.onNodeWithText("17").assertIsDisplayed()
    }

    @Test
    fun `登録の保存の途中なら、もう一度保存しても同じ選手になる`() {
        controller.setup()
        show()
        compose.onNodeWithContentDescription("選手を登録").performClick()
        compose.onNodeWithText("選手名").performTextInput("選手二")
        compose.onNodeWithText("保存").performClick()
        compose.waitForIdle()

        controller.recreate()
        show()
        compose.onNodeWithText("保存").performClick()
        compose.waitForIdle()

        assertEquals(listOf("選手二", "選手二"), saved.map { it.name })
        assertEquals(1, saved.distinctBy { it.id }.size)
    }

    private fun show() = controller.get().setContent {
        TeamDetailScreen(
            state = Stored.Ready(TeamDetail(TEAM, listOf(Player(UUID(0, 11), TEAM.id, "選手一", 7)))),
            onRetry = {},
            onBack = {},
            onSaveTeam = {},
            onDeleteTeam = {},
            onSavePlayer = {
                saved += it
                awaitCancellation()
            },
            onDeletePlayer = {},
        )
    }

    private companion object {
        val TEAM = Team(UUID(0, 1), "A高校")
    }
}
