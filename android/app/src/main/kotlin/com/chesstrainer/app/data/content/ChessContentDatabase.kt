package com.chesstrainer.app.data.content

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PuzzleEntity::class, PuzzleThemeEntity::class, OpeningEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ChessContentDatabase : RoomDatabase() {
    abstract fun puzzleDao(): PuzzleDao
    abstract fun openingDao(): OpeningDao

    companion object {
        private const val DB_NAME = "chess_data.db"
        private const val ASSET_PATH = "databases/chess_data.db"

        @Volatile
        private var instance: ChessContentDatabase? = null

        fun getInstance(context: Context): ChessContentDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChessContentDatabase::class.java,
                    DB_NAME,
                )
                    .createFromAsset(ASSET_PATH)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
