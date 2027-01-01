package com.handplus.handballrecorder.ui.team

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handplus.handballrecorder.R
import com.handplus.handballrecorder.ui.common.Deletion
import com.handplus.handballrecorder.ui.common.EmptyGuide
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import com.handplus.handballrecorder.ui.labels.displayName
import com.handplus.handballrecorder.ui.labels.nameBesideJersey
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId

/** チーム 1 つの画面。選手を登録し、名前や背番号の打ち間違いを直す。 */
@Composable
fun TeamDetailScreen(
    teamId: TeamId,
    onBack: () -> Unit,
    viewModel: TeamDetailViewModel = viewModel(factory = TeamDetailViewModel.factory(teamId)),
) {
    val state by viewModel.detail.flow.collectAsStateWithLifecycle()
    TeamDetailScreen(
        state = state,
        onRetry = viewModel.detail::retry,
        onBack = onBack,
        onSaveTeam = viewModel::saveTeam,
        onDeleteTeam = viewModel::deleteTeam,
        onSavePlayer = viewModel::savePlayer,
        onDeletePlayer = viewModel::deletePlayer,
    )
}

/** 状態だけを受け取る本体。[state] の中身が null（チームが無い）なら一覧へ戻る。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    state: Stored<TeamDetail?>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onSaveTeam: suspend (Team) -> Unit,
    onDeleteTeam: suspend () -> Unit,
    onSavePlayer: suspend (Player) -> Unit,
    onDeletePlayer: suspend (PlayerId) -> Unit,
) {
    // 保存状態に自前の class を入れない。配布版は class の名前が版ごとに変わり、更新した後の復元で落ちる。
    var isEditingTeam by rememberSaveable { mutableStateOf(false) }
    var isAddingPlayer by rememberSaveable { mutableStateOf(false) }
    var editingPlayerId by rememberSaveable { mutableStateOf<PlayerId?>(null) }
    val detail = (state as? Stored.Ready)?.value
    if (state is Stored.Ready && detail == null) LaunchedEffect(Unit) { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.team?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = onBack) { Text("戻る") } },
                actions = {
                    if (detail != null) {
                        IconButton(onClick = { isEditingTeam = true }) {
                            Icon(painterResource(R.drawable.ic_edit), contentDescription = "チームを編集")
                        }
                        IconButton(onClick = { isAddingPlayer = true }) {
                            Icon(painterResource(R.drawable.ic_add), contentDescription = "選手を登録")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            StoredContent(state, onRetry) {
                val players = it?.players.orEmpty()
                if (players.isEmpty()) {
                    EmptyGuide("選手がいません。右上の「＋」から登録できます。")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(players, key = { player -> player.id.toString() }) { player ->
                            PlayerRow(player, onClick = { editingPlayerId = player.id })
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (detail == null) return
    if (isEditingTeam) {
        TeamDialog(
            team = detail.team,
            onSave = onSaveTeam,
            onDismiss = { isEditingTeam = false },
            deletion = Deletion(
                title = "チームを削除しますか？",
                message = "「${detail.team.name}」と所属選手 ${detail.players.size} 人を削除します。",
                delete = onDeleteTeam,
            ),
        )
    }
    if (isAddingPlayer) {
        PlayerDialog(teamId = detail.team.id, onSave = onSavePlayer, onDismiss = { isAddingPlayer = false })
    }
    detail.players.find { it.id == editingPlayerId }?.let { player ->
        PlayerDialog(
            teamId = detail.team.id,
            player = player,
            onSave = onSavePlayer,
            onDismiss = { editingPlayerId = null },
            deletion = Deletion(
                title = "選手を削除しますか？",
                message = "「${player.displayName}」を削除します。",
                delete = { onDeletePlayer(player.id) },
            ),
        )
    }
}

@Composable
private fun PlayerRow(player: Player, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        // 背番号の無い選手も、名前の頭を揃える。
        leadingContent = {
            Text(
                text = player.jerseyNumber?.let { "#$it" }.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 44.dp),
            )
        },
    ) { Text(player.nameBesideJersey.orEmpty()) }
}
