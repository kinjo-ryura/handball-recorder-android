package com.handplus.handballrecorder.ui.match

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handplus.handballrecorder.ui.common.DeleteButton
import com.handplus.handballrecorder.ui.common.Deletion
import com.handplus.handballrecorder.ui.common.DeletionDialog
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import com.handplus.handballrecorder.ui.detail.MatchDetailBody
import com.handplus.handballrecorder.ui.detail.MatchDetailContent
import com.handplus.handballrecorder.ui.video.YouTubePlayerController
import io.github.kinjoryura.handballtoolkit.MatchId

/** 自分の試合 1 つの画面。 */
@Composable
fun OwnMatchScreen(
    matchId: MatchId,
    onBack: () -> Unit,
    player: YouTubePlayerController,
    viewModel: OwnMatchViewModel = viewModel(factory = OwnMatchViewModel.factory(matchId)),
) {
    val state by viewModel.detail.flow.collectAsStateWithLifecycle()
    OwnMatchScreen(
        state = state,
        onRetry = viewModel.detail::retry,
        onBack = onBack,
        onDelete = viewModel::deleteMatch,
        player = player,
    )
}

/** 状態だけを受け取る本体。[state] の中身が null（試合が無い）なら一覧へ戻る。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnMatchScreen(
    state: Stored<MatchDetailContent?>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onDelete: suspend () -> Unit,
    player: YouTubePlayerController,
) {
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val content = (state as? Stored.Ready)?.value
    if (state is Stored.Ready && content == null) LaunchedEffect(Unit) { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(content?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = onBack) { Text("戻る") } },
                actions = {
                    if (content != null) {
                        // メニューにまとめない。開くと、すぐ下の YouTube の枠に重なる（規約で枠は覆えない）。
                        DeleteButton(enabled = true) { isDeleting = true }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            StoredContent(state, onRetry) { if (it != null) MatchDetailBody(it, player::seek, player) }
        }
    }

    if (content != null && isDeleting) {
        DeletionDialog(
            Deletion(
                title = "試合を削除しますか？",
                message = "「${content.title}」を削除します。この試合の記録は元に戻せません。",
                delete = onDelete,
            ),
            onDeleted = { isDeleting = false },
            onCancel = { isDeleting = false },
        )
    }
}
