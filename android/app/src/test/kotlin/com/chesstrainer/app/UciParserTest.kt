package com.chesstrainer.app

import com.chesstrainer.app.engine.UciInfoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UciParserTest {
    @Test
    fun parses_cp_and_multipv_and_pv() {
        val line =
            "info depth 10 seldepth 24 multipv 2 score cp 55 nodes 1010886 nps 3800323 hashfull 154 time 266 pv d2d4 d7d5 c2c4"
        val parsed = UciInfoParser.parseInfoLine(line)
        assertNotNull(parsed)
        assertEquals(10, parsed!!.depth)
        assertEquals(24, parsed.seldepth)
        assertEquals(2, parsed.multiPv)
        assertEquals(55, parsed.scoreCp)
        assertNull(parsed.mateIn)
        assertEquals(1010886L, parsed.nodes)
        assertEquals(3800323L, parsed.nps)
        assertEquals(154, parsed.hashfull)
        assertEquals(listOf("d2d4", "d7d5", "c2c4"), parsed.pv)
        assertEquals("+0.55", parsed.formatScore())
    }

    @Test
    fun parses_positive_and_negative_mate_scores() {
        val win = UciInfoParser.parseInfoLine("info depth 6 seldepth 6 score mate 3 nodes 1200 nps 500000 pv f7h6 g8h8 d5g8")
        assertNotNull(win)
        assertEquals(3, win!!.mateIn)
        assertNull(win.scoreCp)
        assertEquals("M3", win.formatScore())

        val lose = UciInfoParser.parseInfoLine("info depth 4 seldepth 4 score mate -1 nodes 40 nps 40000 pv a2a3")
        assertNotNull(lose)
        assertEquals(-1, lose!!.mateIn)
        assertEquals("-M1", lose.formatScore())
    }

    @Test
    fun ignores_info_string_and_parses_bestmove() {
        assertNull(UciInfoParser.parseInfoLine("info string Using embedded NNUE network"))
        assertEquals("e2e4", UciInfoParser.parseBestMove("bestmove e2e4 ponder e7e5"))
        assertNull(UciInfoParser.parseBestMove("bestmove 0000"))
        assertNull(UciInfoParser.parseBestMove("bestmove (none)"))
    }
}
