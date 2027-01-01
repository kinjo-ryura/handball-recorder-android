package com.handplus.handballrecorder.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handplus.handballrecorder.R
import com.handplus.handballrecorder.Routes
import com.handplus.handballrecorder.ui.common.EmptyGuide
import com.handplus.handballrecorder.ui.common.LoadFailure
import com.handplus.handballrecorder.ui.common.Stored
import com.handplus.handballrecorder.ui.common.StoredContent
import com.handplus.handballrecorder.ui.labels.DateLabel
import com.handplus.handballrecorder.ui.labels.FeedErrorLabel
import com.handplus.handballrecorder.ui.labels.FeedSubject
import com.handplus.handballrecorder.ui.theme.HandballRecorderTheme
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.SampleHighlightSummaryV2
import io.github.kinjoryura.handballtoolkit.SampleMatchSummaryV2
import io.github.kinjoryura.handballtoolkit.videoSource
import java.time.Instant

/**
 * 一覧画面。自分の試合・配信の試合・ハイライトをタブで出す。
 *
 * 状態は [MatchListViewModel] が持ち、この Composable は**受け取って描くだけ**。
 */
@Composable
fun MatchListScreen(
    onOpen: (kind: String, slug: String) -> Unit,
    onOpenOwn: (MatchId) -> Unit,
    onCreate: () -> Unit,
    bottomBar: @Composable () -> Unit,
    viewModel: MatchListViewModel = viewModel(factory = MatchListViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ownMatches by viewModel.ownMatches.flow.collectAsStateWithLifecycle()
    MatchListScreen(
        state = state,
        ownMatches = ownMatches,
        onSelectTab = viewModel::selectTab,
        onSelectVideoFilter = viewModel::selectVideoFilter,
        onRetry = viewModel::retry,
        onRefresh = viewModel::refresh,
        onOpen = onOpen,
        onOpenOwn = onOpenOwn,
        onCreate = {
            // 作った試合は「自分の試合」に入るので、戻ってきたときに見える所へ移しておく。
            viewModel.selectTab(ListTab.OWN)
            onCreate()
        },
        bottomBar = bottomBar,
    )
}

/** 状態だけを受け取る本体（Preview と、状態を差し替えたい呼び出し用）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchListScreen(
    state: MatchListUiState,
    ownMatches: Stored<List<OwnMatchItem>>,
    onSelectTab: (ListTab) -> Unit,
    onSelectVideoFilter: (VideoFilter) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (kind: String, slug: String) -> Unit,
    onOpenOwn: (MatchId) -> Unit,
    onCreate: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ハンド記録") },
                actions = {
                    IconButton(onClick = onCreate) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = "試合を作成")
                    }
                    AppMenu()
                },
            )
        },
        bottomBar = bottomBar,
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = state.tab.ordinal) {
                ListTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(tab.title) },
                    )
                }
            }

            when (state.tab) {
                // 端末の中の試合は、変わればすぐ出るので、引っぱって更新は要らない。
                ListTab.OWN -> StoredContent(ownMatches, onRetry) { items -> OwnMatchList(items, onOpenOwn) }
                ListTab.MATCH -> {
                    // 絞りは配信の試合だけ。ハイライトは全件動画つきなので出さない。
                    VideoFilterRow(selected = state.videoFilter, onSelect = onSelectVideoFilter)
                    RefreshableFeed(state.isRefreshing, onRefresh) {
                        MatchTabContent(state = state, onRetry = onRetry, onOpen = onOpen)
                    }
                }
                ListTab.HIGHLIGHT -> RefreshableFeed(state.isRefreshing, onRefresh) {
                    HighlightTabContent(state = state, onRetry = onRetry, onOpen = onOpen)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshableFeed(isRefreshing: Boolean, onRefresh: () -> Unit, content: @Composable () -> Unit) {
    PullToRefreshBox(isRefreshing, onRefresh, modifier = Modifier.fillMaxSize()) { content() }
}

/**
 * 右上のメニュー。いまは「OSS ライセンス」だけ（handball-project#654）。
 *
 * 設定画面を持たないので、アプリ全体に関わる入口はここに置く。ページは端末のブラウザで開く
 * （iOS 版の設定タブ →「オープンソースライセンス」が Safari で開くのと同じ）。
 */
@Composable
private fun AppMenu() {
    var expanded by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    Box {
        IconButton(onClick = { expanded = true }) {
            // 読み上げは記号ではなく「メニュー」にする（Icon の contentDescription と同じ役）。
            Text(
                text = MENU_MARK,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "メニュー" },
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("OSS ライセンス") },
                onClick = {
                    expanded = false
                    // ブラウザが 1 つも無い端末では開けず、IllegalArgumentException になる。
                    // 開けないだけなので落とさない（それ以外の例外までは畳まない）。
                    try {
                        uriHandler.openUri(LICENSES_URL)
                    } catch (_: IllegalArgumentException) {
                    }
                },
            )
        }
    }
}

/** 「すべて / 動画あり / 動画なし」。現在の選択がその場で読めるよう、メニューではなくチップで出す。 */
@Composable
private fun VideoFilterRow(selected: VideoFilter, onSelect: (VideoFilter) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VideoFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(filter.title) },
            )
        }
    }
}

@Composable
private fun OwnMatchList(items: List<OwnMatchItem>, onOpen: (MatchId) -> Unit) {
    if (items.isEmpty()) {
        EmptyGuide("試合がありません。「チーム」でチームと選手を登録してから、右上の「＋」で試合を作成しましょう。")
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(items, key = { it.match.id.toString() }) { item ->
            MatchRow(
                date = item.match.date,
                description = item.match.title,
                hasVideo = item.match.configuration.videoSource != null,
                name = "${item.homeTeamName} vs ${item.awayTeamName}",
                score = "${item.homeScore} - ${item.awayScore}",
                onClick = { onOpen(item.match.id) },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun MatchTabContent(
    state: MatchListUiState,
    onRetry: () -> Unit,
    onOpen: (kind: String, slug: String) -> Unit,
) {
    when (val matches = state.matches) {
        is FeedUiState.Loading -> LoadingList("試合を読み込んでいます…")
        is FeedUiState.Error -> ErrorList(
            message = FeedErrorLabel.message(matches.failure, FeedSubject.MATCH),
            onRetry = onRetry,
        )

        is FeedUiState.Success -> {
            val items = state.visibleMatches
            if (items.isEmpty()) {
                // 配信は読めているがフィルタで 0 件になった（iOS の「該当する試合がありません」）。
                EmptyList(
                    if (matches.items.isEmpty()) "配信中の試合がありません。" else "該当する試合がありません。",
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items, key = { it.slug }) { summary ->
                        // 本体の JSON は開くまで取りに行かない。
                        MatchRow(
                            date = summary.date,
                            description = summary.description,
                            hasVideo = summary.hasVideo,
                            name = summary.displayName,
                            score = "${summary.homeScore} - ${summary.awayScore}",
                            onClick = { onOpen(Routes.KIND_MATCH, summary.slug) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightTabContent(
    state: MatchListUiState,
    onRetry: () -> Unit,
    onOpen: (kind: String, slug: String) -> Unit,
) {
    when (val highlights = state.highlights) {
        is FeedUiState.Loading -> LoadingList("ハイライトを読み込んでいます…")
        is FeedUiState.Error -> ErrorList(
            message = FeedErrorLabel.message(highlights.failure, FeedSubject.HIGHLIGHT),
            onRetry = onRetry,
        )

        is FeedUiState.Success ->
            if (highlights.items.isEmpty()) {
                EmptyList("配信中のハイライトがありません。")
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(highlights.items, key = { it.slug }) { summary ->
                        HighlightRow(
                            summary = summary,
                            onClick = { onOpen(Routes.KIND_HIGHLIGHT, summary.slug) },
                        )
                        HorizontalDivider()
                    }
                }
            }
    }
}

/** 試合 1 件。上段に日付（+ 動画あり）、下段に名前とスコア。 */
@Composable
private fun MatchRow(
    date: Instant,
    description: String?,
    hasVideo: Boolean,
    name: String,
    score: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = DateLabel.ymd(date),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (hasVideo) {
                Text(
                    text = VIDEO_MARK,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = score,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** ハイライト 1 件。上段に日付とカード（`A vs B`）、下段にタイトルとシーン数。 */
@Composable
private fun HighlightRow(summary: SampleHighlightSummaryV2, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "${DateLabel.ymd(summary.date)}・${summary.homeTeamName} vs ${summary.awayTeamName}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = summary.displayName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$VIDEO_MARK ${summary.factCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LoadingList(message: String) {
    // **引っぱって更新を殺さないよう LazyColumn に載せる。** 中央寄せの Box に置くと
    // スクロールできる祖先が無くなり、読み込み中に引っぱっても何も起きない。
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator()
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ErrorList(message: String, onRetry: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { LoadFailure(message, onRetry) }
    }
}

@Composable
private fun EmptyList(message: String) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { EmptyGuide(message) }
    }
}

/**
 * 「動画あり」を表すしるし。
 *
 * アイコンフォント（`material-icons-*`）を足さずに済ませるため記号にしてある。
 * web デモも同じ ▶ を「押すと動画が飛ぶ」目印に使っている。
 */
private const val VIDEO_MARK = "▶"

/** メニューのしるし。[VIDEO_MARK] と同じく、アイコンフォントを足さずに記号で済ませる。 */
private const val MENU_MARK = "⋮"

/**
 * OSS ライセンスの案内ページ。依存のライセンス本文は APK に同梱しており、このページは
 * MPL-2.0 / GPL の「ソースの入手方法を知らせる」を担う。**URL を変えない**（配った APK が開き続ける）。
 */
private const val LICENSES_URL = "https://hand-plus.com/handball-recorder/licenses/"

@Preview(showBackground = true)
@Composable
private fun MatchListPreview() {
    HandballRecorderTheme {
        MatchListScreen(
            state = MatchListUiState(
                tab = ListTab.MATCH,
                matches = FeedUiState.Success(
                    listOf(
                        SampleMatchSummaryV2(
                            slug = "sample-a",
                            displayName = "A高校 vs B高校",
                            description = "県大会 準決勝",
                            date = Instant.parse("2026-04-10T00:00:00Z"),
                            homeScore = 28,
                            awayScore = 25,
                            hasVideo = true,
                        ),
                    ),
                ),
            ),
            ownMatches = Stored.Loading,
            onSelectTab = {},
            onSelectVideoFilter = {},
            onRetry = {},
            onRefresh = {},
            onOpen = { _, _ -> },
            onOpenOwn = {},
            onCreate = {},
            bottomBar = {},
        )
    }
}
