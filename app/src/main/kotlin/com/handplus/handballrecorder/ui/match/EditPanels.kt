package com.handplus.handballrecorder.ui.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.handplus.handballrecorder.ui.common.WriteState
import com.handplus.handballrecorder.ui.common.rememberWriteState
import com.handplus.handballrecorder.ui.labels.ClockFormat
import com.handplus.handballrecorder.ui.labels.ControlLabel
import com.handplus.handballrecorder.ui.labels.PhaseLabel
import com.handplus.handballrecorder.ui.labels.label
import io.github.kinjoryura.handballtoolkit.ControlFact
import io.github.kinjoryura.handballtoolkit.FactAnchor
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.PhaseKind
import io.github.kinjoryura.handballtoolkit.PhaseStartPayload
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.PlayFact
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.StoppagePayload
import io.github.kinjoryura.handballtoolkit.videoElapsedSeconds
import kotlin.math.floor

// 記録を直すパネル。**触っていない値は、元の記録のまま残す**（位置の秒の端数も）。

/** @param phaseName 前後半の呼び名（「前半」）。前後半の記録のときだけ使う */
@Composable
internal fun EditFactPanel(
    fact: MatchFact,
    phaseName: String,
    teams: List<RecordingTeam>,
    video: VideoControls,
    onSave: suspend (MatchFact) -> Unit,
    onClose: () -> Unit,
) {
    when (val payload = fact.payload) {
        is MatchFactPayload.Play ->
            EditPlayPanel(payload.v1, teams, video, { onSave(fact.copy(payload = MatchFactPayload.Play(it))) }, onClose)

        is MatchFactPayload.Control -> {
            val save: suspend (ControlFact) -> Unit = { onSave(fact.copy(payload = MatchFactPayload.Control(it))) }
            when (val control = payload.v1) {
                is ControlFact.PhaseStart ->
                    EditPhasePanel(phaseName, control.v1, video, { save(ControlFact.PhaseStart(it)) }, onClose)

                is ControlFact.Stoppage ->
                    EditStoppagePanel(control.v1, video, { save(ControlFact.Stoppage(it)) }, onClose)
            }
        }

        // 動画の解析から入る記録で、一覧に出さない。
        is MatchFactPayload.Possession -> Unit
    }
}

@Composable
private fun EditPlayPanel(
    play: PlayFact,
    teams: List<RecordingTeam>,
    video: VideoControls,
    onSave: suspend (PlayFact) -> Unit,
    onClose: () -> Unit,
) {
    var input by rememberSaveable(stateSaver = PlaySaver) {
        mutableStateOf(Play(play.kind, play.teamId, play.playerId, play.title, play.note))
    }
    var seconds by rememberSaveable { mutableStateOf(play.anchor.videoElapsedSeconds) }
    val write = rememberWriteState()
    val edited = input.completed()?.let {
        play.copy(
            kind = it.kind,
            teamId = it.teamId,
            playerId = it.playerId,
            title = it.title,
            note = if (it.isNote) it.note else play.note,
            anchor = play.anchor.edited(seconds),
        )
    }
    Panel(
        title = "${input.kind.label}を編集",
        write = write,
        onClose = onClose,
        action = { SubmitButton("保存", write, edited, onSave, onDone = onClose) },
    ) {
        ChoiceChips(PlayEventKind.entries, input.kind, { it.label }) { kind ->
            val next = input.copy(kind = kind)
            // メモやカードの間に替えたチームを、得点に持ち込ませない。
            val isTeamMoved = kind.isShot && play.kind.isShot && input.teamId != play.teamId
            input = if (isTeamMoved) next.copy(teamId = play.teamId, playerId = null) else next
        }
        VideoTimeField("位置", seconds, { seconds = it }, video, write)
        HorizontalDivider()
        // 得点の付け替えは、押し間違いがそのままスコアの間違いになる（iOS と同じ）。
        val isTeamFixed = input.teamId != null && input.kind.isShot && play.kind.isShot
        PlayFields(input, { input = it }, teams, submitLabel = "保存", enabled = !write.isRunning, isTeamFixed = isTeamFixed)
        if (isTeamFixed) Hint("チームが違うときは、削除してから記録し直してください。")
    }
}

private val PlayEventKind.isShot get() = this == PlayEventKind.GOAL || this == PlayEventKind.SHOT_MISSED

@Composable
private fun EditPhasePanel(
    name: String,
    phase: PhaseStartPayload,
    video: VideoControls,
    onSave: suspend (PhaseStartPayload) -> Unit,
    onClose: () -> Unit,
) {
    var kindIndex by rememberSaveable { mutableStateOf(phase.kind.ordinal) }
    val kind = PhaseKind.entries[kindIndex]
    var start by rememberSaveable { mutableStateOf(phase.startAnchor.videoElapsedSeconds) }
    var end by rememberSaveable { mutableStateOf(phase.endAnchor.videoElapsedSeconds) }
    val write = rememberWriteState()
    val edited = phase.copy(
        kind = kind,
        startAnchor = phase.startAnchor.edited(start),
        endAnchor = phase.endAnchor.edited(end),
    )
    Panel(
        title = "${name}を編集",
        write = write,
        onClose = onClose,
        action = { SubmitButton("保存", write, edited, onSave, onDone = onClose) },
    ) {
        ChoiceChips(PhaseKind.entries, kind, PhaseLabel::kindName) { kindIndex = it.ordinal }
        VideoTimeField("始まり", start, { start = it }, video, write)
        HorizontalDivider()
        VideoTimeField("終わり", end, { end = it }, video, write)
    }
}

@Composable
private fun EditStoppagePanel(
    stoppage: StoppagePayload,
    video: VideoControls,
    onSave: suspend (StoppagePayload) -> Unit,
    onClose: () -> Unit,
) {
    var kindIndex by rememberSaveable { mutableStateOf(stoppage.kind.ordinal) }
    val kind = StoppageKind.entries[kindIndex]
    var start by rememberSaveable { mutableStateOf(stoppage.startAnchor.videoElapsedSeconds) }
    var end by rememberSaveable { mutableStateOf(stoppage.endAnchor?.videoElapsedSeconds) }
    var reason by rememberSaveable { mutableStateOf(stoppage.note.orEmpty()) }
    val write = rememberWriteState()
    val edited = stoppage.copy(
        kind = kind,
        startAnchor = stoppage.startAnchor.edited(start),
        endAnchor = stoppage.endAnchor?.edited(end),
        note = reason.trim().ifEmpty { null }.takeIf { kind == StoppageKind.PAUSE },
    )
    Panel(
        title = "${ControlLabel.kindName(kind)}を編集",
        write = write,
        onClose = onClose,
        action = { SubmitButton("保存", write, edited, onSave, onDone = onClose) },
    ) {
        ChoiceChips(StoppageKind.entries, kind, ControlLabel::kindName) { kindIndex = it.ordinal }
        if (kind == StoppageKind.PAUSE) PauseReasonField(reason, { reason = it })
        VideoTimeField("始まり", start, { start = it }, video, write)
        HorizontalDivider()
        VideoTimeField("終わり", end, { end = it }, video, write)
    }
}

/** [seconds] が元と同じなら、元の位置をそのまま返す。 */
private fun FactAnchor.edited(seconds: Double?): FactAnchor =
    if (seconds == null || seconds == videoElapsedSeconds) this else movedTo(seconds)

/**
 * 動画の中の位置を直す欄。動かすと、動画もそのコマで止まる。
 *
 * @param seconds 位置を持たない記録では null（欄を出さない）
 * @param write パネルの保存と共有する。位置を読んでいる間に保存すると、読む前の位置が残る
 */
@Composable
private fun VideoTimeField(label: String, seconds: Double?, onChange: (Double) -> Unit, video: VideoControls, write: WriteState) {
    if (seconds == null) return
    val capture = rememberMomentCapture(video, write)
    val padding = PaddingValues(horizontal = 4.dp)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$label（動画の時間）", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(ClockFormat.video(seconds), style = MaterialTheme.typography.titleLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            STEPS.forEach { step ->
                OutlinedButton(
                    onClick = {
                        val next = (floor(seconds) + step).coerceAtLeast(0.0)
                        onChange(next)
                        video.showFrame(next)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !write.isRunning,
                    contentPadding = padding,
                ) { Text(if (step < 0) "−${-step}秒" else "+${step}秒", maxLines = 1) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ video.playFrom(seconds) }, Modifier.weight(1f), contentPadding = padding) {
                Text("ここから再生", maxLines = 1)
            }
            OutlinedButton(
                onClick = { capture.run { onChange(it.seconds) } },
                modifier = Modifier.weight(1f),
                enabled = !write.isRunning,
                contentPadding = padding,
            ) { Text("現在位置を取り込む", maxLines = 1) }
        }
        // 記録のボタンと違い、一度も再生していない動画でも押せる。
        if (capture.isMissing) Hint("動画の再生位置を読めませんでした。動画を再生してから、もう一度押してください")
    }
}

private val STEPS = listOf(-10, -1, 1, 10)
