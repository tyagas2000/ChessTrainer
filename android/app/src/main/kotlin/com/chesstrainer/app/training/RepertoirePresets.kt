package com.chesstrainer.app.training

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import com.chesstrainer.app.analysis.Sm2Scheduler
import com.chesstrainer.app.data.user.RepertoireLineEntity

data class StarterRepertoirePreset(
    val id: String,
    @param:StringRes val nameRes: Int,
    val side: String, // "WHITE" or "BLACK"
    val eco: String,
    val uciMoves: String,
    @param:StringRes val descriptionRes: Int,
)

object RepertoirePresets {
    val STARTERS: List<StarterRepertoirePreset> = listOf(
        StarterRepertoirePreset(
            id = "italian_giuoco_piano",
            nameRes = R.string.preset_italian_name,
            side = "WHITE",
            eco = "C50",
            uciMoves = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3",
            descriptionRes = R.string.preset_italian_desc,
        ),
        StarterRepertoirePreset(
            id = "ruy_lopez",
            nameRes = R.string.preset_ruy_lopez_name,
            side = "WHITE",
            eco = "C65",
            uciMoves = "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1",
            descriptionRes = R.string.preset_ruy_lopez_desc,
        ),
        StarterRepertoirePreset(
            id = "queens_gambit_declined",
            nameRes = R.string.preset_qgd_name,
            side = "WHITE",
            eco = "D30",
            uciMoves = "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3",
            descriptionRes = R.string.preset_qgd_desc,
        ),
        StarterRepertoirePreset(
            id = "london_system",
            nameRes = R.string.preset_london_name,
            side = "WHITE",
            eco = "D02",
            uciMoves = "d2d4 d7d5 g1f3 g8f6 c1f4 e7e6 e2e3 c7c5 c2c3",
            descriptionRes = R.string.preset_london_desc,
        ),
        StarterRepertoirePreset(
            id = "sicilian_najdorf",
            nameRes = R.string.preset_najdorf_name,
            side = "BLACK",
            eco = "B90",
            uciMoves = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6",
            descriptionRes = R.string.preset_najdorf_desc,
        ),
        StarterRepertoirePreset(
            id = "sicilian_dragon",
            nameRes = R.string.preset_dragon_name,
            side = "BLACK",
            eco = "B70",
            uciMoves = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6",
            descriptionRes = R.string.preset_dragon_desc,
        ),
        StarterRepertoirePreset(
            id = "french_advance",
            nameRes = R.string.preset_french_name,
            side = "BLACK",
            eco = "C02",
            uciMoves = "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3",
            descriptionRes = R.string.preset_french_desc,
        ),
        StarterRepertoirePreset(
            id = "caro_kann_advance",
            nameRes = R.string.preset_caro_kann_name,
            side = "BLACK",
            eco = "B12",
            uciMoves = "e2e4 c7c6 d2d4 d7d5 e4e5 c8f5 g1f3 e7e6",
            descriptionRes = R.string.preset_caro_kann_desc,
        ),
        StarterRepertoirePreset(
            id = "kings_indian_defense",
            nameRes = R.string.preset_kid_name,
            side = "BLACK",
            eco = "E61",
            uciMoves = "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8",
            descriptionRes = R.string.preset_kid_desc,
        ),
    )

    fun toEntity(
        preset: StarterRepertoirePreset,
        localizedName: String = preset.id,
        nowMs: Long = System.currentTimeMillis(),
    ): RepertoireLineEntity =
        RepertoireLineEntity(
            name = localizedName,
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
