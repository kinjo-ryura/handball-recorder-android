package com.handplus.handballrecorder.ui.match

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handplus.handballrecorder.ui.common.DeleteButton
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import com.handplus.handballrecorder.ui.common.rememberWriteState
import com.handplus.handballrecorder.ui.detail.EmptyNote
import com.handplus.handballrecorder.ui.detail.MatchDetailContent
import com.handplus.handballrecorder.ui.detail.MatchSummaryContentList
import com.handplus.handballrecorder.ui.detail.MatchSummaryFrame
import com.handplus.handballrecorder.ui.detail.MatchVideo
import com.handplus.handballrecorder.ui.detail.TimelineListRow
import com.handplus.handballrecorder.ui.detail.rows
import com.handplus.handballrecorder.ui.detail.timelineItems
import com.handplus.handballrecorder.ui.labels.ClockFormat
import com.handplus.handballrecorder.ui.labels.label
import com.handplus.handballrecorder.ui.video.YouTubePlayerController
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.LiveMatchProjection
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.MatchTimerState
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.TeamId
import kotlinx.coroutines.delay

/** 自分の試合 1 つの画面。 */
@Composable
fun OwnMatchScreen(
    matchId: MatchId,
    onBack: () -> Unit,
    player: YouTubePlayerController,
    viewModel: OwnMatchViewModel = viewModel(factory = OwnMatchViewModel.factory(matchId)),
) {
    val state by viewModel.detail.flow.collectAsStateWithLifecycle()
    val live by viewModel.live.collectAsStateWithLifecycle()

    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(player, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.onVideoSeconds(player.currentMoment()?.seconds)
                delay(500)
            }
        }
    }

    OwnMatchScreen(
        state = state,
        live = live,
        readMoment = player::currentMoment,
        recorder = viewModel,
        onRetry = viewModel.detail::retry,
        onBack = onBack,
        player = player,
        editMatch = { content, onClose ->
            val teams by viewModel.teams.flow.collectAsStateWithLifecycle()
            EditMatchScreen(content, teams, viewModel.teams::retry, viewModel::updateMatch, viewModel::deleteMatch, onClose)
        },
    )
}

/** 動画の下の領域に出しているもの。[parent] は、閉じたときに戻る先（null は記録の一覧）。 */
private sealed interface RecordingPanel {
    val parent: RecordingPanel? get() = null

    data object Progress : RecordingPanel

    data class Pause(val seconds: Double) : RecordingPanel {
        override val parent get() = Progress
    }

    data class PickPlayer(val kind: PlayEventKind, val moment: VideoMoment) : RecordingPanel

    data class AddPlayer(override val parent: PickPlayer) : RecordingPanel

    data class Note(val moment: VideoMoment) : RecordingPanel

    data class EditFact(val factId: FactId, override val parent: Progress?) : RecordingPanel
}

/**
 * 画面が作り直されても（暗いテーマへの切り替え・裏にいる間に終了された後）、書きかけの記録と、ボタンを押した位置を残す。
 *
 * 保存するのは基本の型だけ。自前の class は、R8 が名前を変えると復元で落ちる。
 */
private val PanelSaver = listSaver<RecordingPanel?, Any>(
    save = { panel ->
        when (panel) {
            null -> emptyList()
            RecordingPanel.Progress -> listOf("progress")
            is RecordingPanel.Pause -> listOf("pause", panel.seconds)
            is RecordingPanel.Note -> listOf("note", panel.moment.seconds, panel.moment.isPlaying)
            is RecordingPanel.PickPlayer -> listOf("pick", panel.moment.seconds, panel.moment.isPlaying, panel.kind.ordinal)
            is RecordingPanel.AddPlayer ->
                listOf("add", panel.parent.moment.seconds, panel.parent.moment.isPlaying, panel.parent.kind.ordinal)
            is RecordingPanel.EditFact -> listOf("edit", panel.factId, panel.parent != null)
        }
    },
    restore = { saved ->
        fun moment() = VideoMoment(saved[1] as Double, saved[2] as Boolean)
        fun pickPlayer() = RecordingPanel.PickPlayer(PlayEventKind.entries[saved[3] as Int], moment())
        when (saved[0]) {
            "progress" -> RecordingPanel.Progress
            "pause" -> RecordingPanel.Pause(saved[1] as Double)
            "note" -> RecordingPanel.Note(moment())
            "pick" -> pickPlayer()
            "add" -> RecordingPanel.AddPlayer(pickPlayer())
            "edit" -> RecordingPanel.EditFact(saved[1] as FactId, RecordingPanel.Progress.takeIf { saved[2] as Boolean })
            else -> null
        }
    },
)

/**
 * 状態だけを受け取る本体。[state] の中身が null（試合が無い）なら一覧へ戻る。
 *
 * @param live 再生位置から見た試合の状態。動画の位置が取れていなければ null
 * @param readMoment いまの動画の位置を読む。取れなければ null
 * @param editMatch 試合の情報を直す画面（[EditMatchScreen]）。渡される関数で閉じる
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnMatchScreen(
    state: Stored<OwnMatchContent?>,
    live: LiveMatchProjection?,
    readMoment: suspend () -> VideoMoment?,
    recorder: MatchRecorder,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    player: YouTubePlayerController,
    editMatch: @Composable (content: OwnMatchContent, onClose: () -> Unit) -> Unit,
) {
    var isEditingMatch by rememberSaveable { mutableStateOf(false) }
    var isSummaryOpen by rememberSaveable { mutableStateOf(false) }
    var resumesAfterSummary by remember { mutableStateOf(false) }
    var panel by rememberSaveable(stateSaver = PanelSaver) { mutableStateOf(null) }
    val saved = rememberSaveableStateHolder()
    val video = remember(player, readMoment) { VideoControls(readMoment, player::seek, player::showFrame) }
    val content = (state as? Stored.Ready)?.value
    if (state is Stored.Ready && content == null) LaunchedEffect(Unit) { onBack() }

    // 動画の枠より先に置く。全画面の間の「戻る」は、後に置いた枠の側が受ける。
    BackHandler(enabled = panel != null) { panel = panel?.parent }

    // 行き先（NavHost）を分けずに、ここで差し替える。分けると動画の枠が作り直され、見ていた位置を失う。
    if (content != null && isSummaryOpen) {
        val close = {
            isSummaryOpen = false
            if (resumesAfterSummary) player.play()
        }
        BackHandler(onBack = close)
        MatchSummaryFrame(onBack = close) { MatchSummaryContentList(content.detail) }
        return
    }
    if (content != null && isEditingMatch) {
        editMatch(content) { isEditingMatch = false }
        return
    }

    // サマリから戻ったときに、攻めているチームと一覧の位置を残す。
    saved.SaveableStateProvider("recording") {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    // 入力の途中では「進行」へ替えない（押した位置と、入れた文字を失う）。
                    title = {
                        if (content != null) TimeButton(live, isEnabled = panel == null, onClick = { panel = RecordingPanel.Progress })
                    },
                    navigationIcon = { TextButton(onClick = onBack) { Text("戻る") } },
                    actions = {
                        // 入力の途中では出さない（サマリから戻ると、入れた文字が消える）。
                        if (content != null && panel == null) {
                            TextButton(
                                onClick = {
                                    // 枠が見えない間に、音だけ流さない（規約）。
                                    resumesAfterSummary = player.state.value.isPlaying
                                    player.pause()
                                    isSummaryOpen = true
                                },
                            ) { Text("サマリ") }
                            // メニューにまとめない。開くと、すぐ下の YouTube の枠に重なる（規約で枠は覆えない）。
                            TextButton(
                                onClick = {
                                    player.pause()
                                    isEditingMatch = true
                                },
                            ) { Text("編集") }
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
                StoredContent(state, onRetry) { ready ->
                    if (ready != null) {
                        VideoBesideContent(video = { MatchVideo(ready.detail, player) }) {
                            RecordingArea(ready, live, panel, { panel = it }, video, recorder)
                        }
                    }
                }
            }
        }
    }
}

/** 動画の下（横向きでは右）の領域。 */
@Composable
private fun ColumnScope.RecordingArea(
    content: OwnMatchContent,
    live: LiveMatchProjection?,
    panel: RecordingPanel?,
    onPanelChange: (RecordingPanel?) -> Unit,
    video: VideoControls,
    recorder: MatchRecorder,
) {
    val listState = rememberLazyListState()
    // ID では持たない。試合の編集でチームが替わると、もう居ないチームを指したままになる。
    var isHomeAttacking by rememberSaveable { mutableStateOf(true) }
    val attackingTeam = if (isHomeAttacking) content.home else content.away
    val scoreBar = @Composable { ScoreBar(content, attackingTeam.id, onSelect = { isHomeAttacking = it == content.home.id }) }
    var justSaved by remember { mutableStateOf<FactId?>(null) }
    var selectedFactId by rememberSaveable { mutableStateOf<FactId?>(null) }
    val capturing = rememberWriteState()
    val capture = rememberMomentCapture(video, capturing)

    val close = { onPanelChange(panel?.parent) }
    when (panel) {
        null -> {
            scoreBar()
            HorizontalDivider()
            OwnTimeline(
                detail = content.detail,
                canRecord = live.canRecordPlay,
                listState = listState,
                onSeek = video.playFrom,
                selectedId = selectedFactId,
                onSelect = { selectedFactId = it },
                onEdit = { onPanelChange(RecordingPanel.EditFact(it, parent = null)) },
                onDelete = recorder::deleteFact,
                justSaved = justSaved,
                onShown = { justSaved = null },
            )
            HorizontalDivider()
            RecordButtons(
                enabled = live.canRecordPlay && !capturing.isRunning,
                message = if (capture.isMissing) MOMENT_MISSING else recordingBlockedReason(live, content.phases),
                onPress = { kind ->
                    // 位置は押した瞬間に読む。選んでいる間も動画は流れ続ける。
                    capture.run {
                        val isNote = kind == PlayEventKind.FREE_NOTE
                        onPanelChange(if (isNote) RecordingPanel.Note(it) else RecordingPanel.PickPlayer(kind, it))
                    }
                },
            )
        }

        is RecordingPanel.PickPlayer -> {
            // チームを間違えて押しても、取り消さずにここで直せる。
            scoreBar()
            HorizontalDivider()
            PickPlayerPanel(
                kind = panel.kind,
                players = attackingTeam.players,
                onPick = { justSaved = recorder.recordPlay(Play(panel.kind, it.teamId, it.id), panel.moment) },
                onAddPlayer = { onPanelChange(RecordingPanel.AddPlayer(panel)) },
                onClose = close,
            )
        }

        is RecordingPanel.AddPlayer -> AddPlayerPanel(attackingTeam.id, recorder::savePlayer, onClose = close)

        is RecordingPanel.Note -> NotePanel(
            teams = content.teamsLeftToRight,
            attackingTeamId = attackingTeam.id,
            onRecord = { justSaved = recorder.recordPlay(it, panel.moment) },
            onClose = close,
        )

        RecordingPanel.Progress -> ProgressPanel(
            content = content,
            live = live,
            video = video,
            recorder = recorder,
            onPause = { onPanelChange(RecordingPanel.Pause(it)) },
            onEdit = { onPanelChange(RecordingPanel.EditFact(it, parent = RecordingPanel.Progress)) },
            onClose = close,
        )

        is RecordingPanel.Pause -> PausePanel(
            onRecord = { recorder.recordStoppage(StoppageKind.PAUSE, panel.seconds, it) },
            onDone = { onPanelChange(null) },
            onClose = close,
        )

        is RecordingPanel.EditFact -> {
            val fact = content.facts.find { it.fact.id == panel.factId }?.fact
            if (fact == null) {
                LaunchedEffect(Unit) { close() }
            } else {
                EditFactPanel(
                    fact = fact,
                    phaseName = content.progress.find { it.resolved.fact.id == fact.id }?.label.orEmpty(),
                    teams = content.teamsLeftToRight,
                    video = video,
                    onSave = {
                        recorder.updateFact(it)
                        justSaved = it.id
                    },
                    onClose = close,
                )
            }
        }
    }
}

internal const val MOMENT_MISSING = "動画の再生位置を読めませんでした。もう一度押してください"

/** 試合の時計。押すと「進行」を開く。見ている所で時計が進まない間は点滅する（前半を始めるのを忘れないように。iOS と同じ）。 */
@Composable
private fun TimeButton(live: LiveMatchProjection?, isEnabled: Boolean, onClick: () -> Unit) {
    val time = ClockFormat.mmss(live?.matchClockReading?.elapsedSeconds ?: 0.0)
    val isStill = live != null && live.timerState != MatchTimerState.PLAYING && live.timerState != MatchTimerState.ENDED
    OutlinedButton(
        onClick = onClick,
        enabled = isEnabled,
        // 押せない間も、時計としては読む。
        colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        modifier = (if (isStill) Modifier.blinking() else Modifier)
            .semantics { contentDescription = "試合の時計 $time。進行を開く" },
    ) { Text(time, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun Modifier.blinking(): Modifier {
    val alpha by rememberInfiniteTransition(label = "blink").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 700), RepeatMode.Reverse),
        label = "blink",
    )
    return graphicsLayer { this.alpha = alpha }
}

/** スコア。チームの側を押すと、攻めているチーム（記録に付くチーム）が替わる。 */
@Composable
private fun ScoreBar(content: OwnMatchContent, attackingTeamId: TeamId, onSelect: (TeamId) -> Unit) {
    val (left, right) = content.teamsLeftToRight
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScoreSide(left, left.id == attackingTeamId, isLeft = true, onSelect, Modifier.weight(1f))
        Text("-", style = MaterialTheme.typography.headlineSmall)
        ScoreSide(right, right.id == attackingTeamId, isLeft = false, onSelect, Modifier.weight(1f))
    }
}

@Composable
private fun ScoreSide(team: RecordingTeam, isAttacking: Boolean, isLeft: Boolean, onSelect: (TeamId) -> Unit, modifier: Modifier) {
    val color = if (isAttacking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .selectable(selected = isAttacking, role = Role.RadioButton) { onSelect(team.id) }
            .semantics(mergeDescendants = true) { if (isAttacking) stateDescription = "攻撃中" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLeft) AttackMark("▶", isAttacking, color) else Score(team.score, color)
        Text(
            text = team.name,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            textAlign = if (isLeft) TextAlign.Start else TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLeft) Score(team.score, color) else AttackMark("◀", isAttacking, color)
    }
}

/** 攻めている側は、色だけでなく形でも示す。幅はいつも取っておく（替えたときに点数が動かない）。 */
@Composable
private fun AttackMark(mark: String, isAttacking: Boolean, color: Color) {
    Text(mark, Modifier.alpha(if (isAttacking) 1f else 0f).clearAndSetSemantics {}, color = color)
}

@Composable
private fun Score(score: Long, color: Color) {
    Text("$score", color = color, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun ColumnScope.OwnTimeline(
    detail: MatchDetailContent,
    canRecord: Boolean,
    listState: LazyListState,
    onSeek: (Double) -> Unit,
    selectedId: FactId?,
    onSelect: (FactId) -> Unit,
    onEdit: (FactId) -> Unit,
    onDelete: suspend (FactId) -> Unit,
    justSaved: FactId?,
    onShown: () -> Unit,
) {
    var deleting by remember { mutableStateOf<FactId?>(null) }
    // 記録した・直した行が画面の外に入ると、保存できたのか分からない。
    val index = justSaved?.let { id ->
        detail.timeline.rows().indexOfFirst { it is TimelineListRow.Fact && it.resolved.fact.id == id }.takeIf { it >= 0 }
    }
    LaunchedEffect(index) {
        if (index != null) {
            listState.animateScrollToItem(index)
            onShown()
        }
    }
    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), state = listState) {
        if (detail.timeline.isEmpty()) {
            item { EmptyNote(if (canRecord) "まだ記録がありません。下のボタンで記録できます。" else "まだ記録がありません。") }
        }
        timelineItems(detail, onSeek, onSelect) { id ->
            if (id == selectedId) RowActions(onEdit = { onEdit(id) }, onDelete = { deleting = id })
        }
    }
    deleting?.let { id ->
        FactDeletionDialog("記録を削除しますか？", { onDelete(id) }, onClose = { deleting = null })
    }
}

/** 押した行の下に出す。メニューにしないのは、YouTube の枠に重なりうるため（規約）。 */
@Composable
private fun RowActions(onEdit: () -> Unit, onDelete: () -> Unit) {
    // 一覧の下の端の行だと、見えない所に出る。
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(requester) { requester.bringIntoView() }
    Row(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(requester),
        horizontalArrangement = Arrangement.Center,
    ) {
        TextButton(onClick = onEdit) { Text("編集") }
        DeleteButton(enabled = true, onClick = onDelete)
    }
}

/** 記録のボタン 3 つ（カードは「メモ」から）と、押せない理由。 */
@Composable
private fun RecordButtons(enabled: Boolean, message: String?, onPress: (PlayEventKind) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // 既定の余白だと、幅 360dp で「シュートミス」が切れる。
            val padding = PaddingValues(horizontal = 4.dp, vertical = 12.dp)
            OutlinedButton({ onPress(PlayEventKind.SHOT_MISSED) }, Modifier.weight(1f), enabled, contentPadding = padding) {
                Text(PlayEventKind.SHOT_MISSED.label, maxLines = 1)
            }
            Button({ onPress(PlayEventKind.GOAL) }, Modifier.weight(1f), enabled, contentPadding = padding) {
                Text(PlayEventKind.GOAL.label)
            }
            OutlinedButton({ onPress(PlayEventKind.FREE_NOTE) }, Modifier.weight(1f), enabled, contentPadding = padding) {
                Text(PlayEventKind.FREE_NOTE.label)
            }
        }
        if (message != null) Hint(message)
    }
}

/**
 * 縦向きは動画の下に、横向きは右に [content] を置く。
 *
 * **向きで別の木にしない。** 別にすると、回すたびに `WebView` を付け直すことになる。
 */
@Composable
private fun VideoBesideContent(video: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Layout(
        content = {
            Box { video() }
            Column(modifier = Modifier.fillMaxSize().imePadding(), content = content)
        },
    ) { (videoBox, contentColumn), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val isSideBySide = width > height
        val videoWidth = if (isSideBySide) width - minOf(360.dp.roundToPx(), width / 2) else width
        val placedVideo = videoBox.measure(Constraints(maxWidth = videoWidth, maxHeight = height))
        val x = if (isSideBySide) videoWidth else 0
        val y = if (isSideBySide) 0 else placedVideo.height
        val placedContent = contentColumn.measure(Constraints.fixed(width - x, height - y))
        layout(width, height) {
            placedVideo.place(0, 0)
            placedContent.place(x, y)
        }
    }
}
