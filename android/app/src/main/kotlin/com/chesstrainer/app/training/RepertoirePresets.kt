package com.chesstrainer.app.training

import com.chesstrainer.app.analysis.Sm2Scheduler
import com.chesstrainer.app.data.user.RepertoireLineEntity

data class StarterRepertoirePreset(
    val id: String,
    val name: String,
    val side: String, // "WHITE" or "BLACK"
    val eco: String,
    val uciMoves: String,
    val description: String,
)

object RepertoirePresets {
    val STARTERS: List<StarterRepertoirePreset> = listOf(
        StarterRepertoirePreset(
            id = "italian_giuoco_piano",
            name = "İtalyan Oyunu (Giuoco Piano)",
            side = "WHITE",
            eco = "C50",
            uciMoves = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3",
            description = "Klasik merkez kontrolü ve hızlı şah güvenliği.",
        ),
        StarterRepertoirePreset(
            id = "ruy_lopez",
            name = "İspanyol / Ruy Lopez",
            side = "WHITE",
            eco = "C65",
            uciMoves = "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1",
            description = "Uzun vadeli e5 baskısı ve esnek gelişim.",
        ),
        StarterRepertoirePreset(
            id = "queens_gambit_declined",
            name = "Vezir Gambiti Reddedilmiş",
            side = "WHITE",
            eco = "D30",
            uciMoves = "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3",
            description = "d4 oyuncuları için sağlam, pozisyonel ana hat.",
        ),
        StarterRepertoirePreset(
            id = "london_system",
            name = "Londra Sistemi",
            side = "WHITE",
            eco = "D02",
            uciMoves = "d2d4 d7d5 g1f3 g8f6 c1f4 e7e6 e2e3 c7c5 c2c3",
            description = "Her kurguya karşı güvenilir fil-piramit yapısı.",
        ),
        StarterRepertoirePreset(
            id = "sicilian_najdorf",
            name = "Sicilya Najdorf",
            side = "BLACK",
            eco = "B90",
            uciMoves = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6",
            description = "Keskin karşı saldırı ve b5/e5 fikirleri.",
        ),
        StarterRepertoirePreset(
            id = "sicilian_dragon",
            name = "Sicilya Ejderha",
            side = "BLACK",
            eco = "B70",
            uciMoves = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6",
            description = "g7 filiyle uzun çaprazda güçlü baskı.",
        ),
        StarterRepertoirePreset(
            id = "french_advance",
            name = "Fransız Savunması (İlerleme)",
            side = "BLACK",
            eco = "C02",
            uciMoves = "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3",
            description = "Kapalı merkezde d4 zincirine c5 karşı saldırısı.",
        ),
        StarterRepertoirePreset(
            id = "caro_kann_advance",
            name = "Caro-Kann Savunması",
            side = "BLACK",
            eco = "B12",
            uciMoves = "e2e4 c7c6 d2d4 d7d5 e4e5 c8f5 g1f3 e7e6",
            description = "Sağlam piyon yapısı ve aktif c8 fili.",
        ),
        StarterRepertoirePreset(
            id = "kings_indian_defense",
            name = "Şah-Hint Savunması",
            side = "BLACK",
            eco = "E61",
            uciMoves = "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8",
            description = "d4'e karşı dinamik ve şah kanadı atak odaklı kurgu.",
        ),
    )

    fun toEntity(preset: StarterRepertoirePreset, nowMs: Long = System.currentTimeMillis()): RepertoireLineEntity =
        RepertoireLineEntity(
            name = preset.name,
            side = preset.side,
            eco = preset.eco,
            uciMoves = preset.uciMoves,
            nextReviewEpochMs = nowMs,
        )
}

object RepertoireSm2 {
    fun applyResult(
        line: RepertoireLineEntity,
        cleanRun: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): RepertoireLineEntity {
        val next = Sm2Scheduler.nextSchedule(
            currentEase = line.easeFactor,
            currentIntervalDays = line.intervalDays,
            currentRepetitions = line.repetitions,
            correct = cleanRun,
            nowMs = nowMs,
        )
        return line.copy(
            easeFactor = next.easeFactor,
            intervalDays = next.intervalDays,
            repetitions = next.repetitions,
            nextReviewEpochMs = next.nextReviewEpochMs,
        )
    }
}
