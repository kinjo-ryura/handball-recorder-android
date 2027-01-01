package com.handplus.handballrecorder

import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.PlayerId
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.TeamId
import io.github.kinjoryura.handballtoolkit.TeamWriteRepository
import io.github.kinjoryura.handballtoolkit.recordDeletePlayer
import io.github.kinjoryura.handballtoolkit.recordDeleteTeam
import io.github.kinjoryura.handballtoolkit.recordSavePlayer
import io.github.kinjoryura.handballtoolkit.recordSaveTeam

/** チームと選手の書く口。断られたら（試合で使っているチームの削除など）`CoreWriteException` を投げる。 */
class TeamWriter(private val repository: TeamWriteRepository) {

    suspend fun saveTeam(team: Team) = coreWrite { recordSaveTeam(repository, team) }

    suspend fun deleteTeam(id: TeamId) = coreWrite { recordDeleteTeam(repository, id) }

    suspend fun savePlayer(player: Player) = coreWrite { recordSavePlayer(repository, player) }

    suspend fun deletePlayer(id: PlayerId) = coreWrite { recordDeletePlayer(repository, id) }
}
