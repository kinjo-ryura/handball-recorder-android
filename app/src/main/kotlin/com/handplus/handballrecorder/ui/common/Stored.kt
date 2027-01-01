package com.handplus.handballrecorder.ui.common

import android.database.SQLException
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn

/** 端末の DB から読んでいるもの。 */
sealed interface Stored<out T> {
    data object Loading : Stored<Nothing>

    /** 読めなかった（空き容量が無くて DB を作れないなど）。 */
    data object Failed : Stored<Nothing>

    data class Ready<T>(val value: T) : Stored<T>
}

/** [source]（DB の観測）を画面の状態にする。読めなかったら [Stored.Failed] にして、[retry] で読み直す。 */
class StoredState<T>(scope: CoroutineScope, source: Flow<T>) {

    private val retries = Channel<Unit>(Channel.CONFLATED)

    val flow: StateFlow<Stored<T>> = source
        .map<T, Stored<T>> { Stored.Ready(it) }
        .retryWhen { cause, _ ->
            if (cause !is SQLException) return@retryWhen false
            emit(Stored.Failed)
            retries.receive()
            true
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), Stored.Loading)

    fun retry() {
        retries.trySend(Unit)
    }
}

/** 読めたときだけ [content] を描く。読み込みは一瞬なので、途中の印は出さない。 */
@Composable
fun <T> StoredContent(state: Stored<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    when (state) {
        Stored.Loading -> Unit
        Stored.Failed -> LoadFailure(
            message = "端末に保存したデータを読み込めませんでした。空き容量を確かめてから、もう一度お試しください。",
            onRetry = onRetry,
        )
        is Stored.Ready -> content(state.value)
    }
}
