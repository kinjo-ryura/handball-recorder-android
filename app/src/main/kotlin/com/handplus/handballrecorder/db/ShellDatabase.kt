package com.handplus.handballrecorder.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TeamRow::class, PlayerRow::class, MatchRow::class, FactRow::class],
    // 配った後に形を変えるなら、上げて migration を足す（無いと、更新した端末でアプリが開けなくなる）。
    version = 1,
)
abstract class ShellDatabase : RoomDatabase() {
    abstract fun dao(): ShellDao

    companion object {
        @Volatile
        private var instance: ShellDatabase? = null

        fun get(context: Context): ShellDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShellDatabase::class.java,
                    "handball-shell.db",
                ).build().also { instance = it }
            }
    }
}
