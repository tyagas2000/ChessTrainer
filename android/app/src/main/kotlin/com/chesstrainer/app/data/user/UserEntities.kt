package com.chesstrainer.app.data.user

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "puzzle_rating")
    val puzzleRating: Int = 1200,
    @ColumnInfo(name = "current_streak")
    val currentStreak: Int = 0,
    @ColumnInfo(name = "best_streak")
    val bestStreak: Int = 0,
    @ColumnInfo(name = "solved_count")
    val solvedCount: Int = 0,
    @ColumnInfo(name = "failed_count")
    val failedCount: Int = 0,
    @ColumnInfo(name = "engine_threads")
    val engineThreads: Int = 2,
    @ColumnInfo(name = "engine_hash_mb")
    val engineHashMb: Int = 32,
    @ColumnInfo(name = "selected_engine_id")
    val selectedEngineId: String = "tyagas",
    @ColumnInfo(name = "auto_add_mistakes")
    val autoAddMistakes: Boolean = false,
    @ColumnInfo(name = "theme_mode")
    val themeMode: String = "OLED",
    @ColumnInfo(name = "full_width_board")
    val fullWidthBoard: Boolean = false,
    @ColumnInfo(name = "board_theme")
    val boardTheme: String = "CHESS_GREEN",
    @ColumnInfo(name = "sound_enabled")
    val soundEnabled: Boolean = true,
    @ColumnInfo(name = "haptics_enabled")
    val hapticsEnabled: Boolean = true,
    @ColumnInfo(name = "show_eval_bar_in_play")
    val showEvalBarInPlay: Boolean = false,
    @ColumnInfo(name = "rush_best_3m")
    val rushBest3m: Int = 0,
    @ColumnInfo(name = "rush_best_5m")
    val rushBest5m: Int = 0,
    @ColumnInfo(name = "rush_best_survival")
    val rushBestSurvival: Int = 0,
    @ColumnInfo(name = "vision_best_score")
    val visionBestScore: Int = 0,
)

@Entity(tableName = "puzzle_attempts")
data class PuzzleAttemptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "puzzle_id")
    val puzzleId: String,
    @ColumnInfo(name = "puzzle_rating")
    val puzzleRating: Int,
    @ColumnInfo(name = "solved")
    val solved: Boolean,
    @ColumnInfo(name = "rating_delta")
    val ratingDelta: Int,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "themes")
    val themes: String = "",
)

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "white_name")
    val whiteName: String,
    @ColumnInfo(name = "black_name")
    val blackName: String,
    @ColumnInfo(name = "result")
    val result: String,
    @ColumnInfo(name = "eco")
    val eco: String,
    @ColumnInfo(name = "opening_name")
    val openingName: String,
    @ColumnInfo(name = "pgn")
    val pgn: String,
    @ColumnInfo(name = "uci_moves")
    val uciMoves: String,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "review_cards",
    indices = [
        androidx.room.Index(
            value = ["next_review_epoch_ms"],
            name = "index_review_cards_next_review",
        )
    ],
)
data class ReviewCardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "fen")
    val fen: String,
    @ColumnInfo(name = "solution_uci")
    val solutionUci: String,
    @ColumnInfo(name = "source_type")
    val sourceType: String, // "PUZZLE" or "GAME_MISTAKE"
    @ColumnInfo(name = "label")
    val label: String,
    @ColumnInfo(name = "ease_factor")
    val easeFactor: Double = 2.5,
    @ColumnInfo(name = "interval_days")
    val intervalDays: Int = 0,
    @ColumnInfo(name = "repetitions")
    val repetitions: Int = 0,
    @ColumnInfo(name = "next_review_epoch_ms")
    val nextReviewEpochMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "custom_engines")
data class CustomEngineEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "host")
    val host: String,
    @ColumnInfo(name = "port")
    val port: Int,
)

@Entity(tableName = "game_analyses")
data class GameAnalysisSummaryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "white_name")
    val whiteName: String,
    @ColumnInfo(name = "black_name")
    val blackName: String,
    @ColumnInfo(name = "result")
    val result: String,
    @ColumnInfo(name = "eco")
    val eco: String,
    @ColumnInfo(name = "opening_name")
    val openingName: String,
    @ColumnInfo(name = "white_accuracy")
    val whiteAccuracy: Double,
    @ColumnInfo(name = "black_accuracy")
    val blackAccuracy: Double,
    @ColumnInfo(name = "user_accuracy")
    val userAccuracy: Double,
    @ColumnInfo(name = "blunders")
    val blunders: Int,
    @ColumnInfo(name = "mistakes")
    val mistakes: Int,
    @ColumnInfo(name = "misses")
    val misses: Int,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "repertoire_lines",
    indices = [
        androidx.room.Index(
            value = ["next_review_epoch_ms"],
            name = "index_repertoire_lines_next_review",
        )
    ],
)
data class RepertoireLineEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "side")
    val side: String, // "WHITE" or "BLACK"
    @ColumnInfo(name = "eco")
    val eco: String,
    @ColumnInfo(name = "uci_moves")
    val uciMoves: String,
    @ColumnInfo(name = "ease_factor")
    val easeFactor: Double = 2.5,
    @ColumnInfo(name = "interval_days")
    val intervalDays: Int = 0,
    @ColumnInfo(name = "repetitions")
    val repetitions: Int = 0,
    @ColumnInfo(name = "next_review_epoch_ms")
    val nextReviewEpochMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "completed_endgames")
data class CompletedEndgameEntity(
    @PrimaryKey
    @ColumnInfo(name = "drill_id")
    val drillId: String,
    @ColumnInfo(name = "completed_at_ms")
    val completedAtMs: Long = System.currentTimeMillis(),
)
