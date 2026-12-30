package com.chesstrainer.app

import com.chesstrainer.app.chess.ChessBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.sql.DriverManager

class DatabaseSchemaTest {
    private fun dbFile(): File {
        val envPath = System.getenv("CHESS_DATA_DB")?.takeIf { it.isNotBlank() }
        if (envPath != null) {
            val envFile = File(envPath)
            assumeTrue("CHESS_DATA_DB not found at ${envFile.absolutePath} (skipped in clean CI)", envFile.exists())
            return envFile
        }
        val direct = File("src/main/assets/databases/chess_data.db")
        if (direct.exists()) return direct
        val fromRoot = File("app/src/main/assets/databases/chess_data.db")
        assumeTrue("chess_data.db asset not found (skipped in clean CI)", fromRoot.exists())
        return fromRoot
    }

    @Test
    fun room_schema_matches_bundled_chess_data_db() {
        val url = "jdbc:sqlite:${dbFile().absolutePath}"
        DriverManager.getConnection(url).use { conn ->
            fun columnsOf(table: String): List<Triple<String, String, Int>> {
                val out = mutableListOf<Triple<String, String, Int>>()
                conn.createStatement().use { st ->
                    st.executeQuery("PRAGMA table_info($table)").use { rs ->
                        while (rs.next()) {
                            out.add(
                                Triple(
                                    rs.getString("name"),
                                    rs.getString("type"),
                                    rs.getInt("notnull"),
                                )
                            )
                        }
                    }
                }
                return out
            }

            assertEquals(
                listOf(
                    Triple("id", "TEXT", 1),
                    Triple("fen", "TEXT", 1),
                    Triple("moves", "TEXT", 1),
                    Triple("rating", "INTEGER", 1),
                    Triple("popularity", "INTEGER", 1),
                    Triple("themes", "TEXT", 1),
                ),
                columnsOf("puzzles"),
            )

            assertEquals(
                listOf(
                    Triple("puzzle_id", "TEXT", 1),
                    Triple("theme", "TEXT", 1),
                ),
                columnsOf("puzzle_themes"),
            )

            assertEquals(
                listOf(
                    Triple("epd", "TEXT", 1),
                    Triple("eco", "TEXT", 1),
                    Triple("name", "TEXT", 1),
                    Triple("pgn", "TEXT", 1),
                    Triple("uci", "TEXT", 1),
                ),
                columnsOf("openings"),
            )

            // Verify Room-expected rating index exists
            val indexes = mutableListOf<String>()
            conn.createStatement().use { st ->
                st.executeQuery("PRAGMA index_list(puzzles)").use { rs ->
                    while (rs.next()) {
                        indexes.add(rs.getString("name"))
                    }
                }
            }
            assertTrue("Missing index_puzzles_rating: $indexes", "index_puzzles_rating" in indexes)
        }
    }

    @Test
    fun normalized_epd_matches_openings_and_replays_puzzles() {
        val url = "jdbc:sqlite:${dbFile().absolutePath}"
        DriverManager.getConnection(url).use { conn ->
            val openingCases = listOf(
                listOf("e2e4", "c7c5") to "Sicilian Defense",
                listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5") to "Ruy Lopez",
                listOf("d2d4", "d7d5", "c2c4") to "Queen's Gambit",
            )
            conn.prepareStatement("SELECT name FROM openings WHERE epd = ?").use { ps ->
                for ((moves, expectedName) in openingCases) {
                    val board = ChessBoard.startpos()
                    moves.forEach { assertNotNull(board.makeUciMove(it)) }
                    ps.setString(1, board.toNormalizedEpd())
                    ps.executeQuery().use { rs ->
                        assertTrue("Opening not found for ${board.toNormalizedEpd()}", rs.next())
                        assertEquals(expectedName, rs.getString("name"))
                    }
                }
            }

            // Replay 20 real puzzles end-to-end with pure Kotlin ChessBoard
            conn.createStatement().use { st ->
                st.executeQuery("SELECT id, fen, moves FROM puzzles LIMIT 20").use { rs ->
                    var count = 0
                    while (rs.next()) {
                        val id = rs.getString("id")
                        val board = ChessBoard.fromFen(rs.getString("fen"))
                        val moves = rs.getString("moves").trim().split(Regex("\\s+"))
                        for (mv in moves) {
                            assertNotNull("Illegal puzzle move '$mv' in puzzle $id", board.makeUciMove(mv))
                        }
                        count++
                    }
                    assertEquals(20, count)
                }
            }
        }
    }
}
