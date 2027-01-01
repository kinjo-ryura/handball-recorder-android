package com.handplus.handballrecorder.ui.match

import com.handplus.handballrecorder.ui.video.YouTubePlayerController
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.StoppageKind
import io.github.kinjoryura.handballtoolkit.TeamId
import kotlinx.coroutines.withTimeoutOrNull

/** ある瞬間の動画。 */
data class VideoMoment(val seconds: Double, val isPlaying: Boolean)

/** 記録する内容のうち、位置のほか。 */
data class Play(
    val kind: PlayEventKind,
    val teamId: TeamId?,
    val playerId: PlayerId?,
    val title: String? = null,
    val note: String? = null,
)

/** 自分の試合に記録を足す口。断られたら `CoreWriteException` を投げる。秒はどれも動画の位置。 */
interface MatchRecorder {

    /** @param moment ボタンを押した瞬間。再生中なら、見てから押すまでの遅れの分だけ手前に記録する */
    suspend fun recordPlay(play: Play, moment: VideoMoment): FactId

    /** 次の前後半を始める。 */
    suspend fun startPhase(seconds: Double)

    /** [seconds] を含む前後半を、そこで終わらせる。 */
    suspend fun endPhase(seconds: Double)

    suspend fun recordStoppage(kind: StoppageKind, seconds: Double, note: String? = null)

    suspend fun deleteFact(id: FactId)

    suspend fun savePlayer(player: Player)
}

/**
 * いまの動画。位置が着地していない・プレーヤーが答えないときは null。
 *
 * **記録には、押すたびにこれを読む。** 画面の時計のために読んである位置は、0.5 秒まで古い。
 */
suspend fun YouTubePlayerController.currentMoment(): VideoMoment? {
    val isPlaying = state.value.isPlaying
    return withTimeoutOrNull(1_000) { currentTimeSeconds() }?.let { VideoMoment(it, isPlaying) }
}
