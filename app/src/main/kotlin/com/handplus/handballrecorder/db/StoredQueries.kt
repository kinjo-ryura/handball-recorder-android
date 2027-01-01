package com.handplus.handballrecorder.db

import androidx.room.Query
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
}
