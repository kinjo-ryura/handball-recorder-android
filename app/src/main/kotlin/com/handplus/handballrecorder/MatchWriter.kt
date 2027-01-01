package com.handplus.handballrecorder

import io.github.kinjoryura.handballtoolkit.Match
import io.github.kinjoryura.handballtoolkit.MatchId
import io.github.kinjoryura.handballtoolkit.MatchWriteRepository
import io.github.kinjoryura.handballtoolkit.recordDeleteMatch
import io.github.kinjoryura.handballtoolkit.recordSaveMatch

/** 試合の書く口。断られたら `CoreWriteException` を投げる。 */
class MatchWriter(private val repository: MatchWriteRepository) {

    /** 新しく作るときだけ使う。在る試合の書き換えに使うと、消えた試合が記録の無いまま作り直されうる。 */
    suspend fun createMatch(match: Match) = coreWrite { recordSaveMatch(repository, match) }

    suspend fun deleteMatch(id: MatchId) = coreWrite { recordDeleteMatch(repository, id) }
}
