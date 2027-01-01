package com.handplus.handballrecorder.ui.common

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StoredStateTest {

    @Test
    fun `読めなかったら失敗にし、再試行で読み直す`() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        var attempts = 0
        val state = StoredState(
            scope,
            flow {
                attempts++
                if (attempts == 1) throw SQLiteException("disk full")
                emit("読めた")
            },
        )

        withTimeout(5_000) {
            state.flow.first { it == Stored.Failed }
            state.retry()
            assertEquals(Stored.Ready("読めた"), state.flow.first { it is Stored.Ready })
        }
        assertEquals(2, attempts)
        scope.cancel()
    }
}
