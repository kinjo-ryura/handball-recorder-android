package com.handplus.handballrecorder.ui.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.handplus.handballrecorder.RecorderServices
import com.handplus.handballrecorder.recorderServices
import com.handplus.handballrecorder.ui.common.StoredState
import com.handplus.handballrecorder.ui.team.observeTeamItems
import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchConfiguration
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.RosterSelection
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId
import io.github.kinjoryura.handballtoolkit.VideoProvider
import io.github.kinjoryura.handballtoolkit.VideoSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 試合を作る画面で入れたもの。 */
data class NewMatch(
    val id: MatchId,
    val date: LocalDate,
    val homeTeamId: TeamId,
    val awayTeamId: TeamId,
    /** YouTube の動画の ID。 */
    val videoId: String,
)

internal fun youTubeConfiguration(videoId: String) = MatchConfiguration.Video(VideoSource(VideoProvider.YOUTUBE, videoId))

/** 試合を作る画面。選べるチームと、作ったチーム・試合の保存。 */
class CreateMatchViewModel(private val services: RecorderServices) : ViewModel() {

    val teams = StoredState(viewModelScope, services.queries.observeTeamItems())

    suspend fun saveTeam(team: Team) = services.teamWriter.saveTeam(team)

    suspend fun createMatch(new: NewMatch) = services.matchWriter.createMatch(
        Match(
            id = new.id,
            title = null,
            // 時刻は画面に出さないが、同じ日の試合を作った順に並べるのに使う。
            date = new.date.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant(),
            homeTeamId = new.homeTeamId,
            awayTeamId = new.awayTeamId,
            configuration = youTubeConfiguration(new.videoId),
            rosterSelection = RosterSelection(emptyList(), emptyList()),
            isHomeOnLeft = true,
        ),
    )

    companion object {
        val Factory = viewModelFactory { initializer { CreateMatchViewModel(recorderServices()) } }
    }
}
