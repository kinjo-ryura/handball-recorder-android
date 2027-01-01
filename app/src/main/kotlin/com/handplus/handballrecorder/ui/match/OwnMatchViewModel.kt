package com.handplus.handballrecorder.ui.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.handplus.handballrecorder.RecorderServices
import com.handplus.handballrecorder.db.toDomain
import com.handplus.handballrecorder.domain.MatchViewBuilder
import com.handplus.handballrecorder.recorderServices
import com.handplus.handballrecorder.ui.common.StoredState
import com.handplus.handballrecorder.ui.detail.buildContent
import com.handplus.handballrecorder.ui.labels.awayTeamOrUnknown
import com.handplus.handballrecorder.ui.labels.homeTeamOrUnknown
import io.github.kinjoryura.handballtoolkit.MatchId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** 端末に保存した試合 1 つ。 */
class OwnMatchViewModel(private val services: RecorderServices, private val matchId: MatchId) : ViewModel() {

    /** 試合が無ければ（いま消した・消した後に画面が復元された）null。 */
    val detail = StoredState(
        viewModelScope,
        combine(
            services.queries.observeMatch(matchId.toString()),
            services.queries.observePlayersOfMatch(matchId.toString()),
            services.queries.observeFactLog(matchId.toString()),
        ) { row, players, facts ->
            row?.let {
                MatchViewBuilder.build(
                    match = it.match.toDomain(),
                    homeTeam = it.homeTeamOrUnknown(),
                    awayTeam = it.awayTeamOrUnknown(),
                    players = players.map { player -> player.toDomain() },
                    facts = facts.map { fact -> fact.toDomain() },
                ).use(::buildContent)
            }
        }.flowOn(Dispatchers.Default),
    )

    suspend fun deleteMatch() = services.matchWriter.deleteMatch(matchId)

    companion object {
        fun factory(matchId: MatchId) = viewModelFactory {
            initializer { OwnMatchViewModel(recorderServices(), matchId) }
        }
    }
}
