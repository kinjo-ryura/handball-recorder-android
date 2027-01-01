package com.handplus.handballrecorder.ui.match

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch

/**
 * YouTube の URL を入れる欄。長い URL も折り返して全部見せ、読めないときは入れた文字を残したまま理由を出す。
 *
 * @param isReadable 動画の ID を取り出せたか（`youTubeVideoId`）
 */
@Composable
fun YouTubeUrlField(url: String, isReadable: Boolean, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val isUnreadable = url.isNotBlank() && !isReadable
    OutlinedTextField(
        value = url,
        onValueChange = { onChange(it.replace("\n", "")) },
        label = { Text("YouTube の URL（必須）") },
        placeholder = { Text("https://www.youtube.com/watch?v=...") },
        trailingIcon = {
            TextButton(
                onClick = {
                    scope.launch {
                        val pasted = clipboard.getClipEntry()?.clipData?.getItemAt(0)?.text ?: return@launch
                        onChange(pasted.trim().toString())
                    }
                },
            ) { Text("貼り付け") }
        },
        supportingText = if (isUnreadable) {
            { Text("URL が認識できません。YouTube の動画の URL（youtube.com/watch?v=... や youtu.be/... など）を入れてください。") }
        } else {
            null
        },
        isError = isUnreadable,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        maxLines = 4,
        modifier = modifier,
    )
}
