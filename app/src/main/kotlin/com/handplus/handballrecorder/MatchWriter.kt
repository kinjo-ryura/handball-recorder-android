package com.handplus.handballrecorder

import io.github.kinjoryura.handballtoolkit.FactId
import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchFact
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.MatchWriteRepository
import io.github.kinjoryura.handballtoolkit.recordAppendFact
import io.github.kinjoryura.handballtoolkit.recordDeleteFact
import io.github.kinjoryura.handballtoolkit.recordDeleteMatch
import io.github.kinjoryura.handballtoolkit.recordEndPhase
import io.github.kinjoryura.handballtoolkit.recordSaveMatch
import io.github.kinjoryura.handballtoolkit.recordUpdateFact
import io.github.kinjoryura.handballtoolkit.recordUpdateMatch

/** 試合の書く口。断られたら `CoreWriteException` を投げる。 */
class MatchWriter(private val repository: MatchWriteRepository) {

    /** 新しく作るときだけ使う。在る試合の書き換えに使うと、消えた試合が記録の無いまま作り直されうる。 */
    suspend fun createMatch(match: Match) = coreWrite { recordSaveMatch(repository, match) }

    suspend fun updateMatch(match: Match) = coreWrite { recordUpdateMatch(repository, match) }

    suspend fun deleteMatch(id: MatchId) = coreWrite { recordDeleteMatch(repository, id) }

    suspend fun appendFact(id: MatchId, fact: MatchFact) = coreWrite { recordAppendFact(repository, id, fact) }

    suspend fun updateFact(id: MatchId, fact: MatchFact) = coreWrite { recordUpdateFact(repository, id, fact) }

    suspend fun deleteFact(id: MatchId, factId: FactId) = coreWrite { recordDeleteFact(repository, id, factId) }

    /** 動画の [videoSeconds] を含む前後半を、そこで終わらせる。次の前後半は始めない（ハーフタイムは、どちらにも入らない）。 */
    suspend fun endPhase(id: MatchId, videoSeconds: Double) = coreWrite { recordEndPhase(repository, id, videoSeconds) }
}
