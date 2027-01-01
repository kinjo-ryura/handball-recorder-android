package com.handplus.handballrecorder.ui.match

import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.Player
import io.github.kinjoryura.handballtoolkit.StoppageKind
import java.util.UUID

/** 呼ばれたことを [log] に残すだけの記録先。 */
class FakeMatchRecorder : MatchRecorder {
    val log = mutableListOf<Any>()

    override suspend fun recordPlay(play: Play, moment: VideoMoment): FactId {
        log += play to moment.seconds
        return UUID.randomUUID()
    }

    override suspend fun startPhase(seconds: Double) {
        log += "start $seconds"
    }

    override suspend fun endPhase(seconds: Double) {
        log += "end $seconds"
    }

    override suspend fun recordStoppage(kind: StoppageKind, seconds: Double, note: String?) {
        log += "$kind $seconds $note"
    }

    override suspend fun updateFact(fact: MatchFact) {
        log += fact
    }

    override suspend fun deleteFact(id: FactId) {
        log += "delete $id"
    }

    override suspend fun savePlayer(player: Player) {
        log += player
    }
}
