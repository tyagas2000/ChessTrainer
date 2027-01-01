package com.chesstrainer.app

import com.chesstrainer.app.ui.about.LicenseDocument
import com.chesstrainer.app.ui.about.OpenSourceLicenses
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OpenSourceLicensesTest {

    @Test
    fun offlineLicenseAssetsExistAndContainFullTexts() {
        val gplFile = File("src/main/assets/${LicenseDocument.GPL_V3.assetPath}")
        assertTrue("Missing GPLv3 asset: ${gplFile.absolutePath}", gplFile.exists())
        val gplText = gplFile.readText(Charsets.UTF_8)
        assertTrue("GPLv3 text appears truncated (${gplText.length} chars)", gplText.length > 30_000)
        assertTrue(gplText.contains("GNU GENERAL PUBLIC LICENSE"))
        assertTrue(gplText.contains("Version 3"))

        val mitFile = File("src/main/assets/${LicenseDocument.MIT.assetPath}")
        assertTrue("Missing MIT asset: ${mitFile.absolutePath}", mitFile.exists())
        val mitText = mitFile.readText(Charsets.UTF_8)
        assertTrue("MIT text is blank", mitText.isNotBlank())
        assertTrue(mitText.contains("MIT License"))
        assertTrue(mitText.contains("Permission is hereby granted"))
    }

    @Test
    fun bundledEnginesIncludeAllGplAttributionsAndSourceUrls() {
        val engines = OpenSourceLicenses.BUNDLED_ENGINES
        val ids = engines.map { it.id }.toSet()
        assertTrue("Expected tyagas, stockfish, weiss; got $ids", ids == setOf("tyagas", "stockfish", "weiss"))

        for (eng in engines) {
            assertTrue("${eng.name} must carry GPLv3 badge", eng.licenseBadge.contains("GPL v3"))
            assertTrue("${eng.name} must have copyright notice", eng.copyright.isNotBlank())
            assertTrue("${eng.name} must have https source URL", eng.url.startsWith("https://"))
            assertTrue("${eng.name} must link offline GPLv3 doc", eng.licenseDocument == LicenseDocument.GPL_V3)
        }
    }

    @Test
    fun datasetsAndPrivacyLinksAreConfigured() {
        assertTrue(OpenSourceLicenses.APP_REPO_URL.startsWith("https://github.com/"))
        assertTrue(OpenSourceLicenses.PRIVACY_POLICY_URL.endsWith("/PRIVACY.md"))

        val puzzleEntry = OpenSourceLicenses.DATASETS_AND_ASSETS.firstOrNull { it.id == "lichess_puzzles" }
        assertTrue("Missing Lichess Puzzle Database entry", puzzleEntry != null)
        assertTrue(puzzleEntry!!.url == "https://database.lichess.org/#puzzles")
        assertTrue(puzzleEntry.licenseBadge.contains("CC0"))
        assertTrue(OpenSourceLicenses.OPEN_SOURCE_LIBRARIES.size >= 2)
    }
}
