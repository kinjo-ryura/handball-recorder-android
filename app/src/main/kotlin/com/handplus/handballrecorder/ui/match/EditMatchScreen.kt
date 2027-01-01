package com.handplus.handballrecorder.ui.match

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.handplus.handballrecorder.domain.youTubeVideoId
import com.handplus.handballrecorder.ui.common.DeleteButton
import com.handplus.handballrecorder.ui.common.Deletion
import com.handplus.handballrecorder.ui.common.DeletionDialog
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import com.handplus.handballrecorder.ui.common.WriteError
import com.handplus.handballrecorder.ui.common.rememberWriteState
import com.handplus.handballrecorder.ui.team.TeamListItem
import io.github.kinjoryura.handballtoolkit.Match
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 試合の情報を直す。試合の削除もここに置く。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMatchScreen(
    content: OwnMatchContent,
    teams: Stored<List<TeamListItem>>,
    onRetryTeams: () -> Unit,
    onSave: suspend (Match) -> Unit,
    onDelete: suspend () -> Unit,
    onClose: () -> Unit,
) {
    val match = content.match
    val hasRecords = content.facts.isNotEmpty()
    val savedVideoId = content.detail.videoSource?.externalId
    var title by rememberSaveable { mutableStateOf(match.title.orEmpty()) }
    var epochDay by rememberSaveable { mutableStateOf(match.date.atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()) }
    var homeId by rememberSaveable { mutableStateOf(match.homeTeamId) }
    var awayId by rememberSaveable { mutableStateOf(match.awayTeamId) }
    var url by rememberSaveable { mutableStateOf(savedVideoId?.let { "https://www.youtube.com/watch?v=$it" }.orEmpty()) }
    var isConfirmingVideo by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val write = rememberWriteState()

    val date = LocalDate.ofEpochDay(epochDay)
    val videoId = youTubeVideoId(url)
    val isSameTeam = homeId == awayId
    val edited = if (isSameTeam || videoId == null) null else match.copy(
        title = title.trim().ifEmpty { null },
        date = match.date.movedTo(date),
        homeTeamId = homeId,
        awayTeamId = awayId,
        configuration = if (videoId == savedVideoId) match.configuration else youTubeConfiguration(videoId),
    )
    val save = { if (edited != null) write.run({ onSave(edited) }, onDone = onClose) }

    // 保存の途中で閉じると、失敗の理由を出す場所が無くなる。
    BackHandler { if (!write.isRunning) onClose() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("試合を編集") },
                navigationIcon = { TextButton(onClick = onClose, enabled = !write.isRunning) { Text("キャンセル") } },
                actions = {
                    TextButton(
                        onClick = { if (hasRecords && videoId != savedVideoId) isConfirmingVideo = true else save() },
                        enabled = edited != null && !write.isRunning,
                    ) { Text("保存") }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding()) {
            WriteError(write, Modifier.padding(16.dp))
            StoredContent(teams, onRetryTeams) { items ->
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DateRow(date, onSelect = { epochDay = it.toEpochDay() })
                    TeamRow("ホームチーム", items, homeId, onSelect = { homeId = it }, enabled = !hasRecords)
                    TeamRow("アウェイチーム", items, awayId, onSelect = { awayId = it }, enabled = !hasRecords)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (hasRecords) Hint("記録があるので、チームは変えられません。")
                        if (isSameTeam) SameTeamError()
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("タイトル（例: 〇〇大会 決勝）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        YouTubeUrlField(
                            url = url,
                            isReadable = videoId != null,
                            onChange = { url = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DeleteButton(enabled = !write.isRunning, label = "この試合を削除") { isDeleting = true }
                    }
                }
            }
        }
    }

    if (isConfirmingVideo) {
        AlertDialog(
            onDismissRequest = { isConfirmingVideo = false },
            title = { Text("動画の URL を変更しますか？") },
            text = { Text("記録の時刻はそのまま残るので、内容の違う動画に変えるとずれます。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        isConfirmingVideo = false
                        save()
                    },
                ) { Text("変更する") }
            },
            dismissButton = { TextButton(onClick = { isConfirmingVideo = false }) { Text("キャンセル") } },
        )
    }
    if (isDeleting) {
        DeletionDialog(
            Deletion(
                title = "試合を削除しますか？",
                message = "「${content.detail.title}」を削除します。この試合の記録は元に戻せません。",
                delete = onDelete,
            ),
            onCancel = { isDeleting = false },
        )
    }
}

/** 日付だけ替える。画面に出さない時刻（同じ日の試合の並び順になる）は残す。 */
internal fun Instant.movedTo(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Instant =
    atZone(zone).with(date).toInstant()
