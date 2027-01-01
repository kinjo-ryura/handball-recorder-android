package com.handplus.handballrecorder

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.handplus.handballrecorder.db.ShellDatabase
import com.handplus.handballrecorder.db.StoredQueries

/**
 * 端末に保存したデータの入口。**repository を組み立てるのはここだけ**（toolkit の ADR 0005 決定 3）。
 *
 * 画面に渡すのは、読む口（[queries]）とコアを通る書く口（[teamWriter]・[matchWriter]）だけ。検証を飛ばして保存するコードを書けなくする。
 */
class RecorderServices(db: ShellDatabase) {
    val queries: StoredQueries = db.dao()
    val teamWriter = TeamWriter(RoomTeamWriteRepository(db))
    val matchWriter = MatchWriter(RoomMatchWriteRepository(db))
}

/** ViewModel の factory の中で使う。 */
fun CreationExtras.recorderServices() = RecorderServices(ShellDatabase.get(checkNotNull(this[APPLICATION_KEY])))
