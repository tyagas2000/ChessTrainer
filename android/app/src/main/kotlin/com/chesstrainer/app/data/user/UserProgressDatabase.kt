package com.chesstrainer.app.data.user

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        PuzzleAttemptEntity::class,
        SavedGameEntity::class,
        ReviewCardEntity::class,
        CustomEngineEntity::class,
        GameAnalysisSummaryEntity::class,
        RepertoireLineEntity::class,
        CompletedEndgameEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class UserProgressDatabase : RoomDatabase() {
    abstract fun userProgressDao(): UserProgressDao

    companion object {
        private const val DB_NAME = "user_progress.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `review_cards` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fen` TEXT NOT NULL,
                        `solution_uci` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `ease_factor` REAL NOT NULL,
                        `interval_days` INTEGER NOT NULL,
                        `repetitions` INTEGER NOT NULL,
                        `next_review_epoch_ms` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_review_cards_next_review` ON `review_cards` (`next_review_epoch_ms`)"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `auto_add_mistakes` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `theme_mode` TEXT NOT NULL DEFAULT 'OLED'"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `full_width_board` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_engines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `port` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `board_theme` TEXT NOT NULL DEFAULT 'CHESS_GREEN'"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `sound_enabled` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `haptics_enabled` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `show_eval_bar_in_play` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `puzzle_attempts` ADD COLUMN `themes` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `game_analyses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `white_name` TEXT NOT NULL,
                        `black_name` TEXT NOT NULL,
                        `result` TEXT NOT NULL,
                        `eco` TEXT NOT NULL,
                        `opening_name` TEXT NOT NULL,
                        `white_accuracy` REAL NOT NULL,
                        `black_accuracy` REAL NOT NULL,
                        `user_accuracy` REAL NOT NULL,
                        `blunders` INTEGER NOT NULL,
                        `mistakes` INTEGER NOT NULL,
                        `misses` INTEGER NOT NULL,
                        `timestamp_ms` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `rush_best_3m` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `rush_best_5m` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `rush_best_survival` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `vision_best_score` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `repertoire_lines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `side` TEXT NOT NULL,
                        `eco` TEXT NOT NULL,
                        `uci_moves` TEXT NOT NULL,
                        `ease_factor` REAL NOT NULL,
                        `interval_days` INTEGER NOT NULL,
                        `repetitions` INTEGER NOT NULL,
                        `next_review_epoch_ms` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_repertoire_lines_next_review` ON `repertoire_lines` (`next_review_epoch_ms`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `completed_endgames` (
                        `drill_id` TEXT PRIMARY KEY NOT NULL,
                        `completed_at_ms` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: UserProgressDatabase? = null

        fun getInstance(context: Context): UserProgressDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserProgressDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
