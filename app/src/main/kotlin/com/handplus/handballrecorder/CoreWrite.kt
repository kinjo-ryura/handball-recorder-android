package com.handplus.handballrecorder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * コアの書き込みを、呼んだ画面が閉じても最後まで通す（書き込みを途中で止められることに頼らない。toolkit の ADR 0005 決定 6）。
 *
 * メインスレッドから外すのは、コアの最初の呼び出しが `.so` の読み込みを含むため。
 */
internal suspend fun coreWrite(block: suspend () -> Unit) =
    withContext(NonCancellable + Dispatchers.Default) { block() }
