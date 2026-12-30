package com.chesstrainer.app.data.content

import androidx.room.Dao
import androidx.room.Query

@Dao
interface PuzzleDao {
    @Query(
        """
        SELECT * FROM puzzles
        WHERE rating BETWEEN :minRating AND :maxRating
        ORDER BY RANDOM()
        LIMIT 1
        """
    )
    suspend fun getRandomPuzzle(minRating: Int, maxRating: Int): PuzzleEntity?

    @Query(
        """
        SELECT p.* FROM puzzle_themes pt
        INNER JOIN puzzles p ON p.id = pt.puzzle_id
        WHERE pt.theme = :theme
          AND p.rating BETWEEN :minRating AND :maxRating
        ORDER BY RANDOM()
        LIMIT 1
        """
    )
    suspend fun getRandomPuzzleByTheme(
        theme: String,
        minRating: Int,
        maxRating: Int,
    ): PuzzleEntity?

    @Query(
        """
        SELECT * FROM puzzles
        WHERE rating BETWEEN :minRating AND :maxRating
        ORDER BY RANDOM()
        LIMIT :limit
        """
    )
    suspend fun getRandomPuzzlesInRange(
        minRating: Int,
        maxRating: Int,
        limit: Int = 20,
    ): List<PuzzleEntity>

    @Query("SELECT COUNT(*) FROM puzzles")
    suspend fun countPuzzles(): Int

    @Query(
        """
        SELECT p.* FROM puzzles p
        WHERE p.id = :id
        LIMIT 1
        """
    )
    suspend fun getById(id: String): PuzzleEntity?
}

@Dao
interface OpeningDao {
    @Query("SELECT * FROM openings WHERE epd = :epd LIMIT 1")
    suspend fun findByEpd(epd: String): OpeningEntity?

    @Query(
        """
        SELECT * FROM openings
        WHERE eco LIKE '%' || :query || '%'
           OR name LIKE '%' || :query || '%'
        ORDER BY eco ASC, LENGTH(uci) ASC
        LIMIT :limit
        """
    )
    suspend fun searchOpenings(query: String, limit: Int = 30): List<OpeningEntity>

    @Query("SELECT COUNT(*) FROM openings")
    suspend fun countOpenings(): Int
}
