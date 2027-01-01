package com.handplus.handballrecorder.db

import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** 画面が観測する問い合わせ。書き込みと検証の材料を持つ [ShellDao] から、画面に渡してよいものだけを分けてある。 */
interface StoredQueries {

    @Query("SELECT * FROM team WHERE id = :teamId")
    fun observeTeam(teamId: String): Flow<TeamRow?>

    /** 並べるのは画面の側（日本語の名前順は SQLite では作れない）。 */
    @Query(
        """
        SELECT team.*, COUNT(player.id) AS playerCount
        FROM team LEFT JOIN player ON player.teamId = team.id
        GROUP BY team.id
        """,
    )
    fun observeTeamsWithPlayerCount(): Flow<List<TeamWithPlayerCount>>

    @Query("SELECT * FROM player WHERE teamId = :teamId")
    fun observePlayersOfTeam(teamId: String): Flow<List<PlayerRow>>

    /** 新しい試合が先。 */
    @Transaction
    @Query("SELECT * FROM match ORDER BY dateEpochSecond DESC, dateNano DESC")
    fun observeMatches(): Flow<List<MatchWithFacts>>

    @Transaction
    @Query("SELECT * FROM match WHERE id = :matchId")
    fun observeMatch(matchId: String): Flow<MatchWithTeams?>

    /** 両チームの選手。 */
    @Query(
        """
        SELECT player.* FROM player
        JOIN match ON player.teamId IN (match.homeTeamId, match.awayTeamId)
        WHERE match.id = :matchId
        """,
    )
    fun observePlayersOfMatch(matchId: String): Flow<List<PlayerRow>>

    /** **永続化順**（[FACT_PERSISTENCE_ORDER]）。 */
    @Query("SELECT * FROM fact WHERE matchId = :matchId ORDER BY $FACT_PERSISTENCE_ORDER")
    fun observeFactLog(matchId: String): Flow<List<FactRow>>
}
