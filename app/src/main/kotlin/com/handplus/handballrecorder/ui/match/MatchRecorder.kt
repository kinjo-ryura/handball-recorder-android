package com.handplus.handballrecorder.ui.match

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.handplus.handballrecorder.ui.common.WriteState
import com.handplus.handballrecorder.ui.common.rememberWriteState
import com.handplus.handballrecorder.ui.video.YouTubePlayerController
import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.MatchFact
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

/** 自分の試合の記録を足す・直す・消す口。断られたら `CoreWriteException` を投げる。秒はどれも動画の位置。 */
interface MatchRecorder {

    /** @param moment ボタンを押した瞬間。再生中なら、見てから押すまでの遅れの分だけ手前に記録する */
    suspend fun recordPlay(play: Play, moment: VideoMoment): FactId

    /** 次の前後半を始める。 */
    suspend fun startPhase(seconds: Double)

    /** [seconds] を含む前後半を、そこで終わらせる。 */
    suspend fun endPhase(seconds: Double)

    suspend fun recordStoppage(kind: StoppageKind, seconds: Double, note: String? = null)

    /** 同じ ID の記録を [fact] で置き換える。 */
    suspend fun updateFact(fact: MatchFact)

    suspend fun deleteFact(id: FactId)

    suspend fun savePlayer(player: Player)
}

/**
 * 記録と行き来する間の、動画の操作。
 *
 * @param readMoment いまの動画の位置を読む。取れなければ null
 * @param playFrom その秒から再生する
 * @param showFrame その秒のコマで止める
 */
class VideoControls(
    val readMoment: suspend () -> VideoMoment?,
    val playFrom: (Double) -> Unit,
    val showFrame: (Double) -> Unit,
)

/** ボタンを押した瞬間の位置を読む。読めなければ [isMissing] を立てて、何もしない。 */
@Stable
class MomentCapture(private val write: WriteState, private val video: VideoControls) {

    var isMissing: Boolean by mutableStateOf(false)
        private set

    /** [record] の保存まで済んだら [then] を呼ぶ。 */
    fun run(record: suspend (VideoMoment) -> Unit = {}, then: (VideoMoment) -> Unit) {
        var moment: VideoMoment? = null
        write.run({ moment = video.readMoment()?.also { record(it) } }) {
            isMissing = moment == null
            moment?.let(then)
        }
    }
}

@Composable
fun rememberMomentCapture(video: VideoControls, write: WriteState = rememberWriteState()): MomentCapture =
    remember(write, video) { MomentCapture(write, video) }

/**
 * いまの動画。位置が着地していない・プレーヤーが答えないときは null。
 *
 * **記録には、押すたびにこれを読む。** 画面の時計のために読んである位置は、0.5 秒まで古い。
 */
suspend fun YouTubePlayerController.currentMoment(): VideoMoment? {
    val isPlaying = state.value.isPlaying
    return withTimeoutOrNull(1_000) { currentTimeSeconds() }?.let { VideoMoment(it, isPlaying) }
}
