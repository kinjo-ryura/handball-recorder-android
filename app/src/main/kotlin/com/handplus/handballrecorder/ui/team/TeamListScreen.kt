package com.handplus.handballrecorder.ui.team

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handplus.handballrecorder.R
import com.handplus.handballrecorder.ui.common.EmptyGuide
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId

/** 「チーム」タブ。行を押すと、選手の登録と名前の直しができる [TeamDetailScreen] へ進む。 */
@Composable
fun TeamListScreen(
    onOpen: (TeamId) -> Unit,
    bottomBar: @Composable () -> Unit,
    viewModel: TeamListViewModel = viewModel(factory = TeamListViewModel.Factory),
) {
    val teams by viewModel.teams.flow.collectAsStateWithLifecycle()
    TeamListScreen(
        teams = teams,
        onRetry = viewModel.teams::retry,
        onOpen = onOpen,
        onCreate = viewModel::saveTeam,
        bottomBar = bottomBar,
    )
}

/** 状態だけを受け取る本体。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamListScreen(
    teams: Stored<List<TeamListItem>>,
    onRetry: () -> Unit,
    onOpen: (TeamId) -> Unit,
    onCreate: suspend (Team) -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    var isCreating by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("チーム") },
                actions = {
                    IconButton(onClick = { isCreating = true }) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = "チームを作成")
                    }
                },
            )
        },
        bottomBar = bottomBar,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            StoredContent(teams, onRetry) { items ->
                if (items.isEmpty()) {
                    EmptyGuide("チームがありません。右上の「＋」からチームを作成しましょう。")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(items, key = { it.team.id.toString() }) { item ->
                            ListItem(
                                onClick = { onOpen(item.team.id) },
                                supportingContent = { Text("${item.playerCount}人") },
                            ) { Text(item.team.name) }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
    if (isCreating) TeamDialog(onSave = onCreate, onDismiss = { isCreating = false })
}
