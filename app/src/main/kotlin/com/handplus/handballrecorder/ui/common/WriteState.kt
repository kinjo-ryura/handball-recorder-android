package com.handplus.handballrecorder.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.kinjoryura.handballtoolkit.CoreWriteException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** 保存・削除の 1 回分の状態。走っている間の二度押しを捨て、コアに断られたら理由を [error] に残す。 */
@Stable
class WriteState(private val scope: CoroutineScope) {

    var isRunning: Boolean by mutableStateOf(false)
        private set

    var error: CoreWriteException? by mutableStateOf(null)
        private set

    /** [write] が成功し、画面がまだ開いているときだけ [onDone] を呼ぶ。 */
    fun run(write: suspend () -> Unit, onDone: () -> Unit) {
        if (isRunning) return
        isRunning = true
        error = null
        scope.launch {
            try {
                write()
                // 書き込みは画面が閉じても最後まで走る。閉じた後に終わった分で、次に開いた窓を閉じない。
                ensureActive()
                onDone()
            } catch (e: CoreWriteException) {
                error = e
            } finally {
                isRunning = false
            }
        }
    }
}

@Composable
fun rememberWriteState(): WriteState {
    val scope = rememberCoroutineScope()
    return remember(scope) { WriteState(scope) }
}
