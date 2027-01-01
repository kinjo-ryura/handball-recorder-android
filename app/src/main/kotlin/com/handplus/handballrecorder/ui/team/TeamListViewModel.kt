package com.handplus.handballrecorder.ui.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.handplus.handballrecorder.RecorderServices
import com.handplus.handballrecorder.db.StoredQueries
import com.handplus.handballrecorder.db.toDomain
import com.handplus.handballrecorder.recorderServices
import com.handplus.handballrecorder.ui.common.StoredState
import com.handplus.handballrecorder.ui.labels.PlayerOrdering
import io.github.kinjoryura.handballtoolkit.Team
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** チームの一覧の 1 行。 */
data class TeamListItem(val team: Team, val playerCount: Int)

/** 全チームを名前順で。 */
internal fun StoredQueries.observeTeamItems(): Flow<List<TeamListItem>> = observeTeamsWithPlayerCount().map { rows ->
    rows.map { TeamListItem(it.team.toDomain(), it.playerCount) }
        .sortedWith(compareBy(PlayerOrdering.byName) { it.team.name })
}

/** 端末に保存したチームの一覧。チームと選手を書き換えると、DB の観測から自分で更新される。 */
class TeamListViewModel(private val services: RecorderServices) : ViewModel() {

    val teams = StoredState(viewModelScope, services.queries.observeTeamItems())

    suspend fun saveTeam(team: Team) = services.teamWriter.saveTeam(team)

    companion object {
        val Factory = viewModelFactory { initializer { TeamListViewModel(recorderServices()) } }
    }
}
