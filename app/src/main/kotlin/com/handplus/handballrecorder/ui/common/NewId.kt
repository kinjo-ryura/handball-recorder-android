package com.handplus.handballrecorder.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.UUID

/**
 * 入力の画面が保存するものの ID。[existing] が null なら新しく作る。
 *
 * **画面を開いた時点で決める。** 保存の途中で画面が作り直されて、もう一度「保存」が押されても、
 * 同じ 1 件への上書きになる（押すたびに決めると 2 件できる）。
 */
@Composable
fun rememberFormId(existing: UUID? = null): UUID = rememberSaveable { existing ?: UUID.randomUUID() }
