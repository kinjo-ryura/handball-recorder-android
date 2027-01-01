package com.handplus.handballrecorder.ui.match

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.handplus.handballrecorder.ui.playback.PlaybackOffsets
import com.handplus.handballrecorder.ui.team.PlayerFields
import com.handplus.handballrecorder.ui.team.playerOrNull
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.Player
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
internal fun Panel(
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
    WriteError(write, Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

/** 見出しの右の、決めるボタン。[value] が揃うまで（null の間）押せない。 */
@Composable
internal fun <T : Any> SubmitButton(label: String, write: WriteState, value: T?, onSubmit: suspend (T) -> Unit, onDone: () -> Unit) {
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
@Composable
internal fun NotePanel(
    teams: List<RecordingTeam>,
    attackingTeamId: TeamId,
    onRecord: suspend (Play) -> Unit,
    onClose: () -> Unit,
) {
    var input by rememberSaveable(stateSaver = PlaySaver) { mutableStateOf(Play(NOTE_KINDS.first(), null, null)) }
    val write = rememberWriteState()
    Panel(
        title = "${input.kind.label}を記録",
        write = write,
        onClose = onClose,
        action = { SubmitButton("記録", write, input.completed(), onRecord, onDone = onClose) },
    ) {
        ChoiceChips(NOTE_KINDS, input.kind, { it.label }) { kind ->
            val next = input.copy(kind = kind)
            // メモのチームは任意。カードは、攻めていたチームから始める。
            input = if (next.isNote == input.isNote) next
            else next.copy(teamId = attackingTeamId.takeIf { !next.isNote }, playerId = null)
        }
        PlayFields(input, { input = it }, teams, submitLabel = "記録", enabled = !write.isRunning)
    }
}

private val NOTE_KINDS =
    listOf(PlayEventKind.FREE_NOTE, PlayEventKind.YELLOW_CARD, PlayEventKind.TWO_MINUTE_SUSPENSION, PlayEventKind.RED_CARD)

/** 試合の進行（前後半・タイムアウト・中断）。 */
@Composable
internal fun ProgressPanel(
    content: OwnMatchContent,
    live: LiveMatchProjection?,
    video: VideoControls,
    recorder: MatchRecorder,
    onPause: (Double) -> Unit,
    onEdit: (FactId) -> Unit,
    onClose: () -> Unit,
) {
    val write = rememberWriteState()
    var deleting by remember { mutableStateOf<FactId?>(null) }
    val capture = rememberMomentCapture(video, write)
    val step = phaseStep(live, content.phases)

    fun record(save: suspend (Double) -> Unit) = capture.run(record = { save(it.seconds) }, then = { onClose() })
    val onStep = { record { if (step.isStart) recorder.startPhase(it) else recorder.endPhase(it) } }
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
                    onClick = { record { recorder.recordStoppage(StoppageKind.TIMEOUT, it) } },
                    modifier = Modifier.weight(1f),
                    enabled = !write.isRunning,
                ) { Text(ControlLabel.kindName(StoppageKind.TIMEOUT)) }
                OutlinedButton(
                    onClick = { capture.run { onPause(it.seconds) } },
                    modifier = Modifier.weight(1f),
                    enabled = !write.isRunning,
                ) { Text(ControlLabel.kindName(StoppageKind.PAUSE)) }
            }
        }
        val message = if (capture.isMissing) MOMENT_MISSING else recordingBlockedReason(live, content.phases, isInProgressPanel = true)
        if (message != null) Hint(message)
        HorizontalDivider()
        if (content.progress.isEmpty()) Hint("前後半の開始・タイムアウト・中断を記録すると、ここに表示されます。")
        content.progress.forEach { item ->
            val id = item.resolved.fact.id
            ProgressRow(
                item,
                onSeek = item.resolved.resolvedVideoClock?.let { { video.playFrom(PlaybackOffsets.seekTarget(it.elapsedSeconds)) } },
                onEdit = { onEdit(id) },
                onDelete = { deleting = id },
            )
        }
    }

    deleting?.let { id ->
        FactDeletionDialog("この進行イベントを削除しますか？", { recorder.deleteFact(id) }, onClose = { deleting = null })
    }
}

@Composable
internal fun FactDeletionDialog(title: String, delete: suspend () -> Unit, onClose: () -> Unit) =
    DeletionDialog(Deletion(title, "この記録を削除します。元に戻せません。", delete), onCancel = onClose)

@Composable
private fun ProgressRow(item: ProgressItem, onSeek: (() -> Unit)?, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onSeek == null) it else it.clickable(onClick = onSeek) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = ClockFormat.mmssOrUnknown(item.resolved.resolvedMatchClock?.elapsedSeconds),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onEdit) { Text("編集") }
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
        PauseReasonField(note, { note = it })
    }
}

@Composable
internal fun PauseReasonField(reason: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = reason,
        onValueChange = onChange,
        label = { Text("理由（例: 怪我 / 床の清掃 / 審判の協議）") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
