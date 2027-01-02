package com.chesstrainer.app.ui.about

import android.content.Context
import androidx.annotation.StringRes
import com.chesstrainer.app.R

enum class LicenseDocument(val assetPath: String, @param:StringRes val titleRes: Int) {
    GPL_V3("licenses/gpl-3.0.txt", R.string.about_doc_gplv3_title),
    MIT("licenses/mit.txt", R.string.about_doc_mit_title),
}

data class LicenseEntry(
    val id: String,
    val name: String,
    val licenseBadge: String,
    val copyright: String,
    val url: String,
    @param:StringRes val descriptionRes: Int? = null,
    val licenseDocument: LicenseDocument? = null,
)

object OpenSourceLicenses {
    const val APP_NAME = "ChessTrainer"
    const val APP_LICENSE_BADGE = "MIT License"
    const val APP_COPYRIGHT = "Copyright (c) 2026-2027 tyagas"
    const val APP_REPO_URL = "https://github.com/tyagas2000/ChessTrainer"
    const val PRIVACY_POLICY_URL = "https://github.com/tyagas2000/ChessTrainer/blob/main/PRIVACY.md"

    val BUNDLED_ENGINES: List<LicenseEntry> = listOf(
        LicenseEntry(
            id = "tyagas",
            name = "tyagas 8.0",
            licenseBadge = "GNU GPL v3.0",
            copyright = "Copyright (c) 2026-2027 tyagas",
            url = "https://github.com/tyagas2000/tyagas",
            descriptionRes = R.string.about_engine_tyagas_note,
            licenseDocument = LicenseDocument.GPL_V3,
        ),
        LicenseEntry(
            id = "stockfish",
            name = "Stockfish",
            licenseBadge = "GNU GPL v3.0",
            copyright = "Copyright (c) 2004–2026 The Stockfish developers",
            url = "https://github.com/official-stockfish/Stockfish",
            descriptionRes = R.string.about_engine_stockfish_note,
            licenseDocument = LicenseDocument.GPL_V3,
        ),
        LicenseEntry(
            id = "weiss",
            name = "Weiss",
            licenseBadge = "GNU GPL v3.0",
            copyright = "Copyright (c) 2019–2026 Terje Kirstihagen",
            url = "https://github.com/TerjeKir/weiss",
            descriptionRes = R.string.about_engine_weiss_note,
            licenseDocument = LicenseDocument.GPL_V3,
        ),
    )

    val DATASETS_AND_ASSETS: List<LicenseEntry> = listOf(
        LicenseEntry(
            id = "lichess_puzzles",
            name = "Lichess Puzzle Database",
            licenseBadge = "CC0 1.0",
            copyright = "Lichess.org (Public Domain)",
            url = "https://database.lichess.org/#puzzles",
            descriptionRes = R.string.about_asset_puzzles_note,
        ),
        LicenseEntry(
            id = "lichess_openings",
            name = "Lichess ECO Chess Openings",
            licenseBadge = "CC0 1.0",
            copyright = "Lichess.org (Public Domain)",
            url = "https://github.com/lichess-org/chess-openings",
            descriptionRes = R.string.about_asset_openings_note,
        ),
        LicenseEntry(
            id = "chess_piece_vectors",
            name = "Chess Piece Vector Art",
            licenseBadge = "MIT",
            copyright = "Copyright (c) 2026-2027 tyagas",
            url = APP_REPO_URL,
            descriptionRes = R.string.about_asset_pieces_note,
            licenseDocument = LicenseDocument.MIT,
        ),
    )

    val OPEN_SOURCE_LIBRARIES: List<LicenseEntry> = listOf(
        LicenseEntry(
            id = "kotlin",
            name = "Kotlin & Kotlin Coroutines",
            licenseBadge = "Apache 2.0",
            copyright = "Copyright (c) JetBrains s.r.o.",
            url = "https://github.com/JetBrains/kotlin",
        ),
        LicenseEntry(
            id = "androidx_compose_room",
            name = "AndroidX, Jetpack Compose, Material 3 & Room",
            licenseBadge = "Apache 2.0",
            copyright = "Copyright (c) The Android Open Source Project",
            url = "https://developer.android.com/jetpack",
        ),
    )
}

object LicenseAssetReader {
    fun readAsset(context: Context, doc: LicenseDocument): String =
        context.assets.open(doc.assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
