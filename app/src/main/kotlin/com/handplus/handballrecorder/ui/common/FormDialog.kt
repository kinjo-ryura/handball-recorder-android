package com.handplus.handballrecorder.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.kinjoryura.handballtoolkit.userMessage

/** 削除 1 つ分。[title] と [message] で確かめてから [delete] を呼ぶ。 */
class Deletion(val title: String, val message: String, val delete: suspend () -> Unit)

/**
 * 短い入力のダイアログ。保存に失敗したら、入れた文字を残したまま理由を出す。
 *
 * @param deletion 渡すと、入力の下に「削除」を出す
 */
@Composable
fun FormDialog(
    title: String,
    canSave: Boolean,
    onSave: suspend () -> Unit,
    onDismiss: () -> Unit,
    deletion: Deletion? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val write = rememberWriteState()
    var isConfirmingDeletion by rememberSaveable { mutableStateOf(false) }
    if (deletion != null && isConfirmingDeletion) {
        DeletionDialog(deletion, onCancel = { isConfirmingDeletion = false }, onDeleted = onDismiss)
        return
    }
    AlertDialog(
        // 保存の途中で閉じると、失敗の理由を出す場所が無くなる。
        onDismissRequest = { if (!write.isRunning) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
                WriteError(write)
                if (deletion != null) DeleteButton(enabled = !write.isRunning) { isConfirmingDeletion = true }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { write.run(onSave, onDone = onDismiss) },
                enabled = canSave && !write.isRunning,
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !write.isRunning) { Text("キャンセル") }
        },
    )
}

/** 削除の確認。断られたら（試合で使われているチームなど）、同じ窓に理由を出す。 */
@Composable
fun DeletionDialog(deletion: Deletion, onCancel: () -> Unit, onDeleted: () -> Unit = onCancel) {
    val write = rememberWriteState()
    val error = write.error?.userMessage(LocalContext.current)
    AlertDialog(
        onDismissRequest = { if (!write.isRunning) onCancel() },
        title = { Text(error?.title ?: deletion.title) },
        text = { Text(error?.body ?: deletion.message) },
        confirmButton = {
            if (error == null) {
                DeleteButton(enabled = !write.isRunning) { write.run(deletion.delete, onDone = onDeleted) }
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !write.isRunning) {
                Text(if (error == null) "キャンセル" else "閉じる")
            }
        },
    )
}

/** 保存を断られた理由。 */
@Composable
fun WriteError(write: WriteState, modifier: Modifier = Modifier) {
    val error = write.error ?: return
    Text(
        text = error.userMessage(LocalContext.current).body,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
fun DeleteButton(enabled: Boolean, label: String = "削除", onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(label) }
}
