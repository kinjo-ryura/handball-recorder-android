package com.handplus.handballrecorder.ui.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handplus.handballrecorder.domain.youTubeVideoId
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import com.handplus.handballrecorder.ui.common.WriteError
import com.handplus.handballrecorder.ui.common.rememberFormId
import com.handplus.handballrecorder.ui.common.rememberWriteState
import com.handplus.handballrecorder.ui.labels.DateLabel
import com.handplus.handballrecorder.ui.team.TeamDialog
import com.handplus.handballrecorder.ui.team.TeamListItem
import io.github.kinjoryura.handballtoolkit.DomainValidationIssue
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.MatchValidationError
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId
import io.github.kinjoryura.handballtoolkit.userMessage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 試合を作る。日付・2 チーム・YouTube の URL を入れる。 */
@Composable
fun CreateMatchScreen(
    onCreated: (MatchId) -> Unit,
    onBack: () -> Unit,
    viewModel: CreateMatchViewModel = viewModel(factory = CreateMatchViewModel.Factory),
) {
    val teams by viewModel.teams.flow.collectAsStateWithLifecycle()
    CreateMatchScreen(
        teams = teams,
        today = LocalDate.now(),
        onRetry = viewModel.teams::retry,
        onSaveTeam = viewModel::saveTeam,
        onSave = viewModel::createMatch,
        onCreated = onCreated,
        onBack = onBack,
    )
}

/** 状態だけを受け取る本体。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateMatchScreen(
    teams: Stored<List<TeamListItem>>,
    today: LocalDate,
    onRetry: () -> Unit,
    onSaveTeam: suspend (Team) -> Unit,
    onSave: suspend (NewMatch) -> Unit,
    onCreated: (MatchId) -> Unit,
    onBack: () -> Unit,
) {
    val id = rememberFormId()
    var epochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var homeId by rememberSaveable { mutableStateOf<TeamId?>(null) }
    var awayId by rememberSaveable { mutableStateOf<TeamId?>(null) }
    var url by rememberSaveable { mutableStateOf("") }
    var isCreatingTeam by rememberSaveable { mutableStateOf(false) }
    val write = rememberWriteState()

    val date = LocalDate.ofEpochDay(epochDay)
    val videoId = youTubeVideoId(url)
    val isSameTeam = homeId != null && homeId == awayId
    // 揃うまで null（「作成」を押せない）。
    val match = homeId?.let { home ->
        awayId?.let { away -> if (isSameTeam || videoId == null) null else NewMatch(id, date, home, away, videoId) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("試合を作成") },
                navigationIcon = { TextButton(onClick = onBack) { Text("戻る") } },
                actions = {
                    TextButton(
                        onClick = { if (match != null) write.run({ onSave(match) }, onDone = { onCreated(id) }) },
                        enabled = match != null && !write.isRunning,
                    ) { Text("作成") }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding()) {
            StoredContent(teams, onRetry) { items ->
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DateRow(date, onSelect = { epochDay = it.toEpochDay() })
                    TeamRow("ホームチーム", items, homeId, onSelect = { homeId = it })
                    TeamRow("アウェイチーム", items, awayId, onSelect = { awayId = it })
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (isSameTeam) {
                            Text(
                                text = SAME_TEAM.userMessage(LocalContext.current).body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (items.size < 2) CreateTeamGuide(onCreate = { isCreatingTeam = true })
                        YouTubeUrlField(
                            url = url,
                            isReadable = videoId != null,
                            onChange = { url = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        WriteError(write)
                    }
                }
            }
        }
    }

    if (isCreatingTeam) {
        TeamDialog(
            onSave = { team ->
                onSaveTeam(team)
                if (homeId == null) homeId = team.id else if (awayId == null) awayId = team.id
            },
            onDismiss = { isCreatingTeam = false },
        )
    }
}

private val SAME_TEAM = DomainValidationIssue.Match(MatchValidationError.SameTeamOnBothSides)

/** チームが 2 つ揃うまで出す。 */
@Composable
private fun CreateTeamGuide(onCreate: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "試合にはホームとアウェイの 2 チームが要ります。作ったチームは、空いている方（ホーム → アウェイ）に入ります。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onCreate) { Text("チームを作成") }
    }
}

@Composable
private fun TeamRow(label: String, teams: List<TeamListItem>, selectedId: TeamId?, onSelect: (TeamId) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val selected = teams.find { it.team.id == selectedId }
    Box {
        ListItem(
            onClick = { isOpen = true },
            enabled = teams.isNotEmpty(),
            overlineContent = { Text(label) },
        ) { Text(selected?.team?.name ?: if (teams.isEmpty()) "チームがありません" else "選ぶ") }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            teams.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.team.name) },
                    trailingIcon = { Text("${item.playerCount}人", style = MaterialTheme.typography.labelMedium) },
                    onClick = {
                        isOpen = false
                        onSelect(item.team.id)
                    },
                )
            }
        }
    }
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRow(date: LocalDate, onSelect: (LocalDate) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    ListItem(
        onClick = { isOpen = true },
        overlineContent = { Text("日付") },
    ) { Text(DateLabel.ymd(date)) }
    HorizontalDivider()
    if (!isOpen) return

    // カレンダーは UTC の 0 時で日付をやり取りする。
    val picker = rememberDatePickerState(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = { isOpen = false },
        confirmButton = {
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let {
                        onSelect(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    isOpen = false
                },
                // 手で打った日付が読めないと null。黙って元の日付に戻さない。
                enabled = picker.selectedDateMillis != null,
            ) { Text("決定") }
        },
        dismissButton = { TextButton(onClick = { isOpen = false }) { Text("キャンセル") } },
    ) { DatePicker(picker) }
}
