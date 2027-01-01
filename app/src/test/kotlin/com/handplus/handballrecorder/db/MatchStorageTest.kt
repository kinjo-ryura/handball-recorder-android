package com.handplus.handballrecorder.db

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.handplus.handballrecorder.RoomMatchWriteRepository
import com.handplus.handballrecorder.RoomTeamWriteRepository
import io.github.kinjoryura.handballtoolkit.FactAnchor
import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchConfiguration
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchFactPayload
import io.github.kinjoryura.handballtoolkit.PlayEventKind
import io.github.kinjoryura.handballtoolkit.PlayFact
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.RosterSelection
import io.github.kinjoryura.handballtoolkit.Team
import io.github.kinjoryura.handballtoolkit.VideoClock
import io.github.kinjoryura.handballtoolkit.VideoProvider
import io.github.kinjoryura.handballtoolkit.VideoSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.util.UUID

/** 試合の保存と、画面が観測する問い合わせ（コアの `.so` は JVM で読めないので、コアの入口は通らない）。 */
@RunWith(RobolectricTestRunner::class)
class MatchStorageTest {

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        ShellDatabase::class.java,
    ).build()
    private val matches = RoomMatchWriteRepository(db)
    private val teams = RoomTeamWriteRepository(db)
    private val a = Team(UUID(0, 1), "A高校")
    private val b = Team(UUID(0, 2), "B高校")
    private val c = Team(UUID(0, 3), "C高校")

    @After
    fun close() = db.close()

    @Test
    fun `一覧は新しい試合が先で、両チームの名前とその試合の記録だけが付く`() = runBlocking {
        listOf(a, b, c).forEach { teams.saveTeam(it) }
        matches.saveMatch(match(1, a, b, "2026-04-10T01:00:00Z"))
        matches.saveMatch(match(2, c, a, "2026-04-10T02:00:00Z"))
        matches.appendFact(UUID(0, 1), goal(11, 60.0))

        val rows = db.dao().observeMatches().first()
        assertEquals(listOf("C高校" to "A高校", "A高校" to "B高校"), rows.map { it.match.homeTeam?.name to it.match.awayTeam?.name })
        assertEquals(listOf(0, 1), rows.map { it.facts.size })
    }

    @Test
    fun `試合の選手は、両チームの分だけ`() = runBlocking {
        listOf(a, b, c).forEach {
            teams.saveTeam(it)
            teams.savePlayer(Player(UUID(1, it.id.leastSignificantBits), it.id, "${it.name}の選手"))
        }
        matches.saveMatch(match(1, a, b))

        val players = db.dao().observePlayersOfMatch(UUID(0, 1).toString()).first()
        assertEquals(setOf("A高校の選手", "B高校の選手"), players.map { it.name }.toSet())
    }

    @Test
    fun `試合を消すと記録も消え、ほかの試合は残る`() = runBlocking {
        listOf(a, b).forEach { teams.saveTeam(it) }
        for (n in 1L..2L) {
            matches.saveMatch(match(n, a, b))
            matches.appendFact(UUID(0, n), goal(10 + n, 60.0))
        }
        matches.deleteMatch(UUID(0, 1))

        assertNull(db.dao().observeMatch(UUID(0, 1).toString()).first())
        assertEquals(0, db.dao().observeFactLog(UUID(0, 1).toString()).first().size)
        assertEquals(1, db.dao().observeFactLog(UUID(0, 2).toString()).first().size)
    }

    @Test
    fun `保存した試合は、読み直しても同じ`() = runBlocking {
        val saved = match(1, a, b)
        matches.saveMatch(saved)
        assertEquals(saved, db.dao().observeMatch(saved.id.toString()).first()?.match?.toDomain())
    }

    private fun match(id: Long, home: Team, away: Team, date: String = "2026-04-10T01:00:00Z") = Match(
        id = UUID(0, id),
        title = null,
        date = Instant.parse(date),
        homeTeamId = home.id,
        awayTeamId = away.id,
        configuration = MatchConfiguration.Video(VideoSource(VideoProvider.YOUTUBE, "a_b-c1234XY")),
        rosterSelection = RosterSelection(emptyList(), emptyList()),
        isHomeOnLeft = true,
    )

    private fun goal(id: Long, seconds: Double) = MatchFact(
        id = UUID(0, id),
        recordedAt = Instant.EPOCH,
        payload = MatchFactPayload.Play(
            PlayFact(
                kind = PlayEventKind.GOAL,
                teamId = a.id,
                playerId = null,
                relatedPlayerId = null,
                anchor = FactAnchor.VideoClock(VideoClock(seconds)),
                title = null,
                note = null,
            ),
        ),
    )
}
