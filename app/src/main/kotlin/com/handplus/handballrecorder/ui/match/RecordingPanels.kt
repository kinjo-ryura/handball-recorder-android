package com.handplus.handballrecorder.ui.match

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.handplus.handballrecorder.ui.common.DeleteButton
import com.handplus.handballrecorder.ui.common.Deletion
import com.handplus.handballrecorder.ui.common.DeletionDialog
import com.handplus.handballrecorder.ui.common.WriteError
import com.handplus.handballrecorder.ui.common.WriteState
import com.handplus.handballrecorder.ui.common.rememberFormId
import com.handplus.handballrecorder.ui.common.rememberWriteState
import com.handplus.handballrecorder.ui.labels.ClockFormat
import com.handplus.handballrecorder.ui.labels.ControlLabel
import com.handplus.handballrecorder.ui.labels.label
import com.handplus.handballrecorder.ui.labels.nameBesideJersey
import com.handplus.handballrecorder.ui.playback.PlaybackOffsets
import com.handplus.handballrecorder.ui.team.PlayerFields
import com.handplus.handballrecorder.ui.team.playerOrNull
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.TeamId

// 記録の入力は、ダイアログやシートにせず、動画の下の領域をまるごと差し替えて出す。YouTube の枠を覆えないのと（規約）、
// 動画を見ながら選ぶため。

/**
 * 見出し（閉じる・題・決める）と中身。中身は、キーボードが出て狭くなってもスクロールで届く。
 *
 * [write] が走っている間は閉じない（閉じると、失敗の理由を出す場所が無くなる）。
 */
@Composable
private fun Panel(
    title: String,
    write: WriteState,
    onClose: () -> Unit,
    closeLabel: String = "キャンセル",
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = write.isRunning) {}
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onClose, enabled = !write.isRunning) { Text(closeLabel) }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action()
    }
    HorizontalDivider()
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WriteError(write)
        content()
    }
}

/** 見出しの右の、決めるボタン。[value] が揃うまで（null の間）押せない。 */
@Composable
private fun <T : Any> SubmitButton(label: String, write: WriteState, value: T?, onSubmit: suspend (T) -> Unit, onDone: () -> Unit) {
    TextButton(
        onClick = { if (value != null) write.run({ onSubmit(value) }, onDone) },
        enabled = value != null && !write.isRunning,
    ) { Text(label) }
}

/** 得点・シュートミスの選手を選ぶ。**押した瞬間に記録する**（確かめない。違っていたら後から直す）。 */
@Composable
internal fun PickPlayerPanel(
    kind: PlayEventKind,
    players: List<Player>,
    onPick: suspend (Player) -> Unit,
    onAddPlayer: () -> Unit,
    onClose: () -> Unit,
) {
    val write = rememberWriteState()
    Panel(
        title = "${kind.label}を記録",
        write = write,
        onClose = onClose,
        action = { TextButton(onClick = onAddPlayer, enabled = !write.isRunning) { Text("選手を追加") } },
    ) {
        if (players.isEmpty()) {
            Hint("選手がいません。右上の「選手を追加」から追加できます。")
        } else {
            PlayerGrid(players, selectedId = null, enabled = !write.isRunning) { player ->
                write.run({ onPick(player) }, onDone = onClose)
            }
        }
    }
}

/** 記録の途中で、足りない選手を登録する。 */
@Composable
internal fun AddPlayerPanel(teamId: TeamId, onSave: suspend (Player) -> Unit, onClose: () -> Unit) {
    val id = rememberFormId()
    var name by rememberSaveable { mutableStateOf("") }
    var jersey by rememberSaveable { mutableStateOf("") }
    val write = rememberWriteState()
    Panel(
        title = "選手を登録",
        write = write,
        onClose = onClose,
        action = { SubmitButton("保存", write, playerOrNull(id, teamId, name, jersey), onSave, onDone = onClose) },
    ) {
        PlayerFields(name, { name = it }, jersey, { jersey = it })
    }
}

/** メモとカード。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotePanel(
    teams: List<RecordingTeam>,
    attackingTeamId: TeamId,
    onRecord: suspend (Play) -> Unit,
    onClose: () -> Unit,
) {
    var kindIndex by rememberSaveable { mutableStateOf(0) }
    val kind = NOTE_KINDS[kindIndex]
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    // メモのチームは任意。カードは、攻めていたチームから始める。
    var teamId by rememberSaveable { mutableStateOf<TeamId?>(null) }
    var playerId by rememberSaveable { mutableStateOf<PlayerId?>(null) }
    val write = rememberWriteState()

    val isNote = kind == PlayEventKind.FREE_NOTE
    val play = if (isNote) {
        Play(kind, teamId, playerId, title.trim().ifEmpty { null }, note.trim().ifEmpty { null })
            .takeIf { it.title != null || it.note != null }
    } else {
        playerId?.let { Play(kind, teamId, it) }
    }

    Panel(
        title = "${kind.label}を記録",
        write = write,
        onClose = onClose,
        action = { SubmitButton("記録", write, play, onRecord, onDone = onClose) },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NOTE_KINDS.forEachIndexed { index, item ->
                FilterChip(
                    selected = item == kind,
                    onClick = {
                        if (isNote != (item == PlayEventKind.FREE_NOTE)) {
                            teamId = if (isNote) attackingTeamId else null
                            playerId = null
                        }
                        kindIndex = index
                    },
                    label = { Text(item.label) },
                )
            }
        }
        if (play == null) Hint(if (isNote) "タイトルかメモのどちらかを書くと記録できます" else "選手を選ぶと記録できます")
        if (isNote) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("タイトル（例: 守備陣の連携が良い）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("メモ") },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("関連するチームと選手（任意）", style = MaterialTheme.typography.labelLarge)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            teams.forEach { team ->
                FilterChip(
                    selected = team.id == teamId,
                    onClick = {
                        val next = team.id.takeIf { !isNote || it != teamId }
                        if (next != teamId) playerId = null
                        teamId = next
                    },
                    label = { Text(team.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        val players = teams.find { it.id == teamId }?.players
        when {
            players == null -> Unit
            players.isEmpty() -> Hint("このチームには選手がいません。チームのタブで選手を登録すると選べます。")
            else -> PlayerGrid(players, playerId, enabled = !write.isRunning) { player ->
                // メモの選手は任意なので、もう一度押すと外れる。
                playerId = player.id.takeIf { !isNote || it != playerId }
            }
        }
    }
}

private val NOTE_KINDS =
    listOf(PlayEventKind.FREE_NOTE, PlayEventKind.YELLOW_CARD, PlayEventKind.TWO_MINUTE_SUSPENSION, PlayEventKind.RED_CARD)

/** 試合の進行（前後半・タイムアウト・中断）。 */
@Composable
internal fun ProgressPanel(
    content: OwnMatchContent,
    live: LiveMatchProjection?,
    readMoment: suspend () -> VideoMoment?,
    recorder: MatchRecorder,
    onPause: (Double) -> Unit,
    onSeek: (Double) -> Unit,
    onClose: () -> Unit,
) {
    val write = rememberWriteState()
    var deleting by remember { mutableStateOf<FactId?>(null) }
    var isMomentMissing by remember { mutableStateOf(false) }
    val step = phaseStep(live, content.phases)

    // 位置は押した瞬間に読む。読めなければ、閉じずに知らせる。
    fun act(record: suspend (Double) -> Unit, then: (Double) -> Unit = { onClose() }) {
        var seconds: Double? = null
        write.run(
            write = {
                seconds = readMoment()?.seconds
                seconds?.let { record(it) }
            },
            onDone = {
                isMomentMissing = seconds == null
                seconds?.let(then)
            },
        )
    }
    val onStep = { act({ if (step.isStart) recorder.startPhase(it) else recorder.endPhase(it) }) }
    val canStep = live != null && !write.isRunning
    Panel(title = "進行", write = write, onClose = onClose, closeLabel = "閉じる") {
        if (step.isStart) {
            Button(onStep, Modifier.fillMaxWidth(), enabled = canStep) { Text(step.title) }
        } else {
            OutlinedButton(onStep, Modifier.fillMaxWidth(), enabled = canStep) { Text(step.title) }
        }
        if (live?.availableActions?.canStartTimeout == true) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { act({ recorder.recordStoppage(StoppageKind.TIMEOUT, it) }) },
                    modifier = Modifier.weight(1f),
                    enabled = !write.isRunning,
                ) { Text(ControlLabel.kindName(StoppageKind.TIMEOUT)) }
                OutlinedButton(
                    onClick = { act({}, then = onPause) },
                    modifier = Modifier.weight(1f),
                    enabled = !write.isRunning,
                ) { Text(ControlLabel.kindName(StoppageKind.PAUSE)) }
            }
        }
        val message = if (isMomentMissing) MOMENT_MISSING else recordingBlockedReason(live, content.phases, isInProgressPanel = true)
        if (message != null) Hint(message)
        HorizontalDivider()
        if (content.progress.isEmpty()) Hint("前後半の開始・タイムアウト・中断を記録すると、ここに表示されます。")
        content.progress.forEach { item ->
            ProgressRow(
                item,
                onSeek = item.videoSeconds?.let { seconds -> { onSeek(PlaybackOffsets.seekTarget(seconds)) } },
                onDelete = { deleting = item.factId },
            )
        }
    }

    deleting?.let { id ->
        DeletionDialog(
            Deletion(
                title = "この進行イベントを削除しますか？",
                message = "この記録を削除します。元に戻せません。",
                delete = { recorder.deleteFact(id) },
            ),
            onDeleted = { deleting = null },
            onCancel = { deleting = null },
        )
    }
}

@Composable
private fun ProgressRow(item: ProgressItem, onSeek: (() -> Unit)?, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onSeek == null) it else it.clickable(onClick = onSeek) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ClockFormat.mmssOrUnknown(item.matchSeconds),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        DeleteButton(enabled = true, onClick = onDelete)
    }
}

/** 中断の理由。 */
@Composable
internal fun PausePanel(onRecord: suspend (String) -> Unit, onDone: () -> Unit, onClose: () -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    val write = rememberWriteState()
    Panel(
        title = "中断を記録",
        write = write,
        onClose = onClose,
        action = { SubmitButton("記録", write, note.trim().ifEmpty { null }, onRecord, onDone) },
    ) {
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("理由（例: 怪我 / 床の清掃 / 審判の協議）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 背番号と名前の格子。 */
@Composable
private fun PlayerGrid(players: List<Player>, selectedId: PlayerId?, enabled: Boolean, onPick: (Player) -> Unit) {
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

@Composable
internal fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
