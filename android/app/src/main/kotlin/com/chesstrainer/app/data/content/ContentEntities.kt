package com.chesstrainer.app.data.content

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "puzzles",
    indices = [Index(value = ["rating"], name = "index_puzzles_rating")],
)
data class PuzzleEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "fen")
    val fen: String,
    @ColumnInfo(name = "moves")
    val moves: String,
    @ColumnInfo(name = "rating")
    val rating: Int,
    @ColumnInfo(name = "popularity")
    val popularity: Int,
    @ColumnInfo(name = "themes")
    val themes: String,
)

@Entity(
    tableName = "puzzle_themes",
    primaryKeys = ["theme", "puzzle_id"],
)
data class PuzzleThemeEntity(
    @ColumnInfo(name = "puzzle_id")
    val puzzleId: String,
    @ColumnInfo(name = "theme")
    val theme: String,
)

@Entity(tableName = "openings")
data class OpeningEntity(
    @PrimaryKey
    @ColumnInfo(name = "epd")
    val epd: String,
    @ColumnInfo(name = "eco")
    val eco: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "pgn")
    val pgn: String,
    @ColumnInfo(name = "uci")
    val uci: String,
)
