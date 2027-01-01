package com.handplus.handballrecorder.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 受け付ける形は iOS の `YouTubeHelperTests` と同じ。 */
@RunWith(RobolectricTestRunner::class)
class YouTubeUrlTest {

    @Test
    fun `YouTube の動画の URL から ID を取り出す`() {
        for (url in listOf(
            "https://www.youtube.com/watch?v=$ID",
            "https://youtube.com/watch?v=$ID",
            "https://m.youtube.com/watch?v=$ID",
            "https://music.youtube.com/watch?v=$ID",
            "https://WWW.YouTube.com/watch?v=$ID",
            "https://www.youtube.com/watch?v=$ID&t=90s&list=PLxxxx",
            "https://www.youtube.com/watch?app=desktop&v=$ID",
            "https://www.youtube.com/watch?v=$ID&ab_channel=A|B [C] 50%",
            "https://youtu.be/$ID",
            "https://youtu.be/$ID?si=abc&t=30",
            "https://www.youtube.com/embed/$ID",
            "https://www.youtube.com/live/$ID?feature=share",
            "  https://youtu.be/$ID\n",
        )) assertEquals(url, ID, youTubeVideoId(url))
    }

    @Test
    fun `YouTube の動画でないものは通さない`() {
        for (url in listOf(
            "",
            ID,
            "mailto:$ID@youtube.com?v=$ID",
            "https://example.com/?v=$ID",
            "https://youtube.com@evil.com/watch?v=$ID",
            "https://youtube.com.evil.com/watch?v=$ID",
            "https://notyoutube.com/watch?v=$ID",
            "https://evil.com/embed/$ID",
            "https://www.youtube.com/watch?v=short",
            "https://www.youtube.com/watch?v=waytoolongvideoid123",
            "https://www.youtube.com/watch",
            "https://www.youtube.com/@channel",
            "https://youtu.be/",
            "https://youtu.be/abc!'()*;:@",
            "https://youtu.be/x'); alert(1); ('",
        )) assertNull(url, youTubeVideoId(url))
    }

    private companion object {
        const val ID = "a_b-c1234XY"
    }
}
