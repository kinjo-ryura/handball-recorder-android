package com.handplus.handballrecorder.ui.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.handplus.handballrecorder.ui.labels.nameBesideJersey
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.TeamId

// 得点・シュートミス・メモ・カードの入力欄。記録するときと直すときで共有する。

internal val Play.isNote get() = kind == PlayEventKind.FREE_NOTE

/** 記録できる形にそろえる。足りないものがあれば null。題と文はメモだけが持つ。 */
internal fun Play.completed(): Play? = when (kind) {
    PlayEventKind.FREE_NOTE ->
        copy(title = title?.trim()?.ifEmpty { null }, note = note?.trim()?.ifEmpty { null })
            .takeIf { it.title != null || it.note != null }

    PlayEventKind.GOAL, PlayEventKind.SHOT_MISSED,
    PlayEventKind.YELLOW_CARD, PlayEventKind.TWO_MINUTE_SUSPENSION, PlayEventKind.RED_CARD,
    -> copy(title = null, note = null).takeIf { teamId != null && playerId != null }
}

/** 入力の途中を、画面が作り直されても残す。保存するのは基本の型だけ（`PanelSaver` と同じ）。 */
internal val PlaySaver = listSaver<Play, Any?>(
    save = { listOf(it.kind.ordinal, it.teamId, it.playerId, it.title, it.note) },
    restore = { (kind, teamId, playerId, title, note) ->
        Play(PlayEventKind.entries[kind as Int], teamId as TeamId?, playerId as PlayerId?, title as String?, note as String?)
    },
)

/** [items] のうち 1 つを選ぶ。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceChips(items: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

/**
 * 種別のほかの欄。
 *
 * @param submitLabel 決めるボタンの名前。足りないものの案内に使う
 * @param isTeamFixed チームを替えさせない（名前だけ見せる）
 */
@Composable
internal fun PlayFields(
    input: Play,
    onChange: (Play) -> Unit,
    teams: List<RecordingTeam>,
    submitLabel: String,
    enabled: Boolean,
    isTeamFixed: Boolean = false,
) {
    val isNote = input.isNote
    val team = teams.find { it.id == input.teamId }
    if (input.completed() == null) {
        val missing = if (isNote) "タイトルかメモのどちらかを書く" else if (team == null) "チームと選手を選ぶ" else "選手を選ぶ"
        Hint("${missing}と${submitLabel}できます")
    }
    if (isNote) {
        OutlinedTextField(
            value = input.title.orEmpty(),
            onValueChange = { onChange(input.copy(title = it)) },
            label = { Text("タイトル（例: 守備陣の連携が良い）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = input.note.orEmpty(),
            onValueChange = { onChange(input.copy(note = it)) },
            label = { Text("メモ") },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("関連するチームと選手（任意）", style = MaterialTheme.typography.labelLarge)
    }
    if (isTeamFixed) {
        Text(team?.name.orEmpty(), style = MaterialTheme.typography.labelLarge)
    } else {
        ChoiceChips(teams, team, { it.name }) { picked ->
            // メモのチームは任意なので、もう一度押すと外れる。選手は、チームが替われば所属が違う。
            if (picked != team) onChange(input.copy(teamId = picked.id, playerId = null))
            else if (isNote) onChange(input.copy(teamId = null, playerId = null))
        }
    }
    when {
        team == null -> Unit
        team.players.isEmpty() -> Hint("このチームには選手がいません。チームのタブで選手を登録すると選べます。")
        else -> PlayerGrid(team.players, input.playerId, enabled) { player ->
            onChange(input.copy(playerId = player.id.takeIf { !isNote || it != input.playerId }))
        }
    }
}

/** 背番号と名前の格子。 */
@Composable
internal fun PlayerGrid(players: List<Player>, selectedId: PlayerId?, enabled: Boolean, onPick: (Player) -> Unit) {
    BoxWithConstraints {
        val columns = (maxWidth / 88.dp).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            players.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { player ->
                        PlayerCell(player, player.id == selectedId, enabled, Modifier.weight(1f)) { onPick(player) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PlayerCell(player: Player, isSelected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = isSelected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) colors.primary else colors.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            player.jerseyNumber?.let { Text("#$it", style = MaterialTheme.typography.titleMedium) }
            player.nameBesideJersey?.let {
                Text(
                    text = it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp),
                )
            }
        }
    }
}
