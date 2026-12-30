package com.chesstrainer.app.data.user

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProgressDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Insert
    suspend fun insertAttempt(attempt: PuzzleAttemptEntity)

    @Query("SELECT * FROM puzzle_attempts ORDER BY timestamp_ms DESC LIMIT 50")
    fun observeRecentAttempts(): Flow<List<PuzzleAttemptEntity>>

    @Query("SELECT * FROM puzzle_attempts ORDER BY timestamp_ms DESC")
    fun observeAllAttempts(): Flow<List<PuzzleAttemptEntity>>

    @Insert
    suspend fun insertSavedGame(game: SavedGameEntity): Long

    @Query("SELECT * FROM saved_games ORDER BY timestamp_ms DESC LIMIT 50")
    fun observeSavedGames(): Flow<List<SavedGameEntity>>

    @Query("SELECT COUNT(*) FROM saved_games")
    fun observeSavedGamesCount(): Flow<Int>

    @Insert
    suspend fun insertGameAnalysis(summary: GameAnalysisSummaryEntity): Long

    @Query("SELECT * FROM game_analyses ORDER BY timestamp_ms DESC LIMIT 30")
    fun observeRecentGameAnalyses(): Flow<List<GameAnalysisSummaryEntity>>

    @Query("SELECT COUNT(*) FROM review_cards WHERE next_review_epoch_ms <= :nowMs")
    fun observeDueCount(nowMs: Long): Flow<Int>

    @Query(
        """
        SELECT * FROM review_cards
        WHERE next_review_epoch_ms <= :nowMs
        ORDER BY next_review_epoch_ms ASC, id ASC
        LIMIT 1
        """
    )
    suspend fun getNextDueCard(nowMs: Long): ReviewCardEntity?

    @Query("SELECT * FROM review_cards ORDER BY next_review_epoch_ms ASC, id ASC")
    suspend fun getAllReviewCards(): List<ReviewCardEntity>

    @Query(
        """
        SELECT * FROM review_cards
        WHERE fen = :fen AND solution_uci = :solutionUci
        LIMIT 1
        """
    )
    suspend fun findReviewCard(fen: String, solutionUci: String): ReviewCardEntity?

    @Insert
    suspend fun insertReviewCard(card: ReviewCardEntity): Long

    @Update
    suspend fun updateReviewCard(card: ReviewCardEntity)

    @Delete
    suspend fun deleteReviewCard(card: ReviewCardEntity)

    @Query("SELECT * FROM custom_engines ORDER BY id ASC")
    fun observeCustomEngines(): Flow<List<CustomEngineEntity>>

    @Query("SELECT * FROM custom_engines ORDER BY id ASC")
    suspend fun getCustomEngines(): List<CustomEngineEntity>

    @Insert
    suspend fun insertCustomEngine(engine: CustomEngineEntity): Long

    @Query("DELETE FROM custom_engines WHERE id = :id")
    suspend fun deleteCustomEngineById(id: Long)

    // Opening Repertoire (SM-2)
    @Query("SELECT * FROM repertoire_lines ORDER BY side ASC, eco ASC, name ASC")
    fun observeRepertoireLines(): Flow<List<RepertoireLineEntity>>

    @Query("SELECT * FROM repertoire_lines ORDER BY side ASC, eco ASC, name ASC")
    suspend fun getAllRepertoireLines(): List<RepertoireLineEntity>

    @Query("SELECT COUNT(*) FROM repertoire_lines WHERE next_review_epoch_ms <= :nowMs")
    fun observeDueRepertoireCount(nowMs: Long): Flow<Int>

    @Query(
        """
        SELECT * FROM repertoire_lines
        WHERE next_review_epoch_ms <= :nowMs
        ORDER BY next_review_epoch_ms ASC, id ASC
        LIMIT 1
        """
    )
    suspend fun getNextDueRepertoireLine(nowMs: Long): RepertoireLineEntity?

    @Query(
        """
        SELECT * FROM repertoire_lines
        WHERE name = :name AND side = :side AND uci_moves = :uciMoves
        LIMIT 1
        """
    )
    suspend fun findRepertoireLine(
        name: String,
        side: String,
        uciMoves: String,
    ): RepertoireLineEntity?

    @Insert
    suspend fun insertRepertoireLine(line: RepertoireLineEntity): Long

    @Update
    suspend fun updateRepertoireLine(line: RepertoireLineEntity)

    @Delete
    suspend fun deleteRepertoireLine(line: RepertoireLineEntity)

    // Endgame Workshop progress
    @Query("SELECT drill_id FROM completed_endgames")
    fun observeCompletedEndgameIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markEndgameCompleted(entity: CompletedEndgameEntity)
}
