package com.handplus.handballrecorder.ui.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.handplus.handballrecorder.RecorderServices
import com.handplus.handballrecorder.db.toDomain
import com.handplus.handballrecorder.recorderServices
import com.handplus.handballrecorder.ui.common.StoredState
import com.handplus.handballrecorder.ui.labels.sortedByJerseyNumber
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId
import kotlinx.coroutines.flow.combine

data class TeamDetail(val team: Team, val players: List<Player>)

/** チーム 1 つと所属選手。消してよいか（試合や記録で使っていないか）はコアが決める。 */
class TeamDetailViewModel(private val services: RecorderServices, private val teamId: TeamId) : ViewModel() {

    /** チームが無ければ（いま消した・消した後に画面が復元された）null。 */
    val detail = StoredState(
        viewModelScope,
        combine(
            services.queries.observeTeam(teamId.toString()),
            services.queries.observePlayersOfTeam(teamId.toString()),
        ) { team, players ->
            team?.let { TeamDetail(it.toDomain(), players.map { it.toDomain() }.sortedByJerseyNumber()) }
        },
    )

    suspend fun saveTeam(team: Team) = services.teamWriter.saveTeam(team)

    suspend fun deleteTeam() = services.teamWriter.deleteTeam(teamId)

    suspend fun savePlayer(player: Player) = services.teamWriter.savePlayer(player)

    suspend fun deletePlayer(playerId: PlayerId) = services.teamWriter.deletePlayer(playerId)

    companion object {
        fun factory(teamId: TeamId) = viewModelFactory {
            initializer { TeamDetailViewModel(recorderServices(), teamId) }
        }
    }
}
