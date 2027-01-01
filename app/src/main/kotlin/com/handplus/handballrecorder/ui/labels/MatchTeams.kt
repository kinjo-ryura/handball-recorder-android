package com.handplus.handballrecorder.ui.labels

import com.handplus.handballrecorder.db.MatchWithTeams
import com.handplus.handballrecorder.db.toDomain
import io.github.kinjoryura.handballtoolkit.Team
import java.util.UUID

fun MatchWithTeams.homeTeamOrUnknown(): Team = homeTeam?.toDomain() ?: unknownTeam(match.homeTeamId)

fun MatchWithTeams.awayTeamOrUnknown(): Team = awayTeam?.toDomain() ?: unknownTeam(match.awayTeamId)

/** 使用中のチームはコアが消させないので、普段は通らない。 */
private fun unknownTeam(id: String) = Team(UUID.fromString(id), ControlLabel.UNKNOWN_PLAYER)
