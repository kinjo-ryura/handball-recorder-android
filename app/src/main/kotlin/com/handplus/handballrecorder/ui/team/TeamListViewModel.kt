package com.handplus.handballrecorder.ui.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.handplus.handballrecorder.RecorderServices
import com.handplus.handballrecorder.db.toDomain
import com.handplus.handballrecorder.recorderServices
import com.handplus.handballrecorder.ui.common.StoredState
import com.handplus.handballrecorder.ui.labels.PlayerOrdering
import io.github.kinjoryura.handballtoolkit.Team
import kotlinx.coroutines.flow.map

/** チームの一覧の 1 行。 */
data class TeamListItem(val team: Team, val playerCount: Int)

/** 端末に保存したチームの一覧。チームと選手を書き換えると、DB の観測から自分で更新される。 */
class TeamListViewModel(private val services: RecorderServices) : ViewModel() {

    /** 名前順。 */
    val teams = StoredState(
        viewModelScope,
        services.queries.observeTeamsWithPlayerCount().map { rows ->
            rows.map { TeamListItem(it.team.toDomain(), it.playerCount) }
                .sortedWith(compareBy(PlayerOrdering.byName) { it.team.name })
        },
    )

    suspend fun saveTeam(team: Team) = services.teamWriter.saveTeam(team)

    companion object {
        val Factory = viewModelFactory { initializer { TeamListViewModel(recorderServices()) } }
    }
}
