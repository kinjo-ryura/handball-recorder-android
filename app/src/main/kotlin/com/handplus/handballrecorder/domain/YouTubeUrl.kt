package com.handplus.handballrecorder.domain

import android.net.Uri

/**
 * YouTube の URL から動画の ID を取り出す。読めなければ null。
 *
 * **受け付ける形は iOS の `YouTubeHelper` と揃える。** YouTube でないホストは、`v=` を持っていても通さない。
 * ID は 11 文字の決まった文字だけを通す（後でプレーヤーの JavaScript に渡る値なので）。
 */
fun youTubeVideoId(text: String): String? {
    // `java.net.URI` は使わない。チャンネル名などに記号が 1 つあるだけで、ID が正しくても読めなくなる。
    val uri = Uri.parse(text.trim())
    val path = uri.pathSegments
    val candidate = when (uri.host?.lowercase()) {
        "youtu.be" -> path.firstOrNull()
        in WATCH_HOSTS -> uri.getQueryParameter("v") ?: path.dropWhile { it !in ID_MARKERS }.getOrNull(1)
        else -> null
    }
    return candidate?.takeIf(VIDEO_ID::matches)
}

private val WATCH_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")

/** `/embed/<ID>` と `/live/<ID>`。 */
private val ID_MARKERS = setOf("embed", "live")

private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
