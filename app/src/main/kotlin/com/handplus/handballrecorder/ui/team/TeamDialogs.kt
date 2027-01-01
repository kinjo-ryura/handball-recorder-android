package com.handplus.handballrecorder.ui.team

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.handplus.handballrecorder.ui.common.Deletion
import com.handplus.handballrecorder.ui.common.FormDialog
import com.handplus.handballrecorder.ui.common.rememberFormId
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId

/** チームを作る・名前を変える。[team] が null なら作る側。 */
@Composable
fun TeamDialog(
    team: Team? = null,
    onSave: suspend (Team) -> Unit,
    onDismiss: () -> Unit,
    deletion: Deletion? = null,
) {
    val id = rememberFormId(team?.id)
    var name by rememberSaveable { mutableStateOf(team?.name.orEmpty()) }
    val trimmed = name.trim()
    FormDialog(
        title = if (team == null) "チームを作成" else "チームを編集",
        canSave = trimmed.isNotEmpty() && trimmed != team?.name,
        onSave = { onSave(Team(id, trimmed)) },
        onDismiss = onDismiss,
        deletion = deletion,
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("チーム名") },
            singleLine = true,
        )
    }
}

/** [teamId] の選手を登録する・直す。[player] が null なら登録する側。 */
@Composable
fun PlayerDialog(
    teamId: TeamId,
    player: Player? = null,
    onSave: suspend (Player) -> Unit,
    onDismiss: () -> Unit,
    deletion: Deletion? = null,
) {
    val id = rememberFormId(player?.id)
    var name by rememberSaveable { mutableStateOf(player?.name.orEmpty()) }
    var jersey by rememberSaveable { mutableStateOf(player?.jerseyNumber?.toString().orEmpty()) }
    val edited = playerOrNull(id, teamId, name, jersey)
    FormDialog(
        title = if (player == null) "選手を登録" else "選手を編集",
        canSave = edited != null,
        onSave = { if (edited != null) onSave(edited) },
        onDismiss = onDismiss,
        deletion = deletion,
    ) { PlayerFields(name, { name = it }, jersey, { jersey = it }) }
}

/** 入力から組んだ選手。名前が空なら null（保存できない）。 */
fun playerOrNull(id: PlayerId, teamId: TeamId, name: String, jersey: String): Player? =
    name.trim().ifEmpty { null }?.let { Player(id, teamId, it, jersey.toLongOrNull()) }

/** 選手の入力欄。 */
@Composable
fun PlayerFields(name: String, onNameChange: (String) -> Unit, jersey: String, onJerseyChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text("選手名") },
        singleLine = true,
    )
    OutlinedTextField(
        value = jersey,
        onValueChange = { onJerseyChange(jerseyDigits(it)) },
        label = { Text("背番号（任意）") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/** 背番号の欄に残す文字。数字のキーボードでも記号は打て、貼り付けもできるので、入った時点で落とす。 */
internal fun jerseyDigits(input: String): String =
    input.mapNotNull(Char::digitToIntOrNull).take(JERSEY_MAX_DIGITS).joinToString("")

private const val JERSEY_MAX_DIGITS = 3
