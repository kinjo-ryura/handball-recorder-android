package com.handplus.handballrecorder.db

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.handplus.handballrecorder.RoomTeamWriteRepository
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.Team
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/** チームと選手の保存と、画面が観測する問い合わせ（コアの `.so` は JVM で読めないので、コアの入口は通らない）。 */
@RunWith(RobolectricTestRunner::class)
class TeamStorageTest {

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        ShellDatabase::class.java,
    ).build()
    private val repository = RoomTeamWriteRepository(db)
    private val a = Team(UUID(0, 1), "A高校")
    private val b = Team(UUID(0, 2), "B高校")

    @After
    fun close() = db.close()

    @Test
    fun `選手の居ないチームも 0 人で数える`() = runBlocking {
        repository.saveTeam(a)
        repository.saveTeam(b)
        repository.savePlayer(Player(UUID(0, 11), a.id, "選手一", 7))
        repository.savePlayer(Player(UUID(0, 12), a.id, "選手二"))

        val counts = db.dao().observeTeamsWithPlayerCount().first().associate { it.team.name to it.playerCount }
        assertEquals(mapOf("A高校" to 2, "B高校" to 0), counts)
    }

    @Test
    fun `名前を変えても、所属選手は残る`() = runBlocking {
        repository.saveTeam(a)
        repository.savePlayer(Player(UUID(0, 11), a.id, "選手一", 7))
        repository.saveTeam(a.copy(name = "C高校"))

        assertEquals("C高校", db.dao().observeTeam(a.id.toString()).first()?.name)
        assertEquals(1, db.dao().observePlayersOfTeam(a.id.toString()).first().size)
    }

    @Test
    fun `チームを消すと所属選手も消え、ほかのチームは残る`() = runBlocking {
        repository.saveTeam(a)
        repository.saveTeam(b)
        repository.savePlayer(Player(UUID(0, 11), a.id, "選手一", 7))
        repository.savePlayer(Player(UUID(0, 21), b.id, "選手三", 3))
        repository.deleteTeam(a.id)

        assertNull(db.dao().observeTeam(a.id.toString()).first())
        assertEquals(0, db.dao().observePlayersOfTeam(a.id.toString()).first().size)
        assertEquals(1, db.dao().observePlayersOfTeam(b.id.toString()).first().size)
    }
}
