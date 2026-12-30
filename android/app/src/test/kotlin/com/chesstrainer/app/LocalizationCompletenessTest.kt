package com.chesstrainer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationCompletenessTest {

    private fun parseStringsXml(file: File): LinkedHashMap<String, String> {
        assertTrue("Missing string resource file: ${file.absolutePath}", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val name = el.getAttribute("name")
            assertTrue("Duplicate key '$name' in ${file.name}", name !in map)
            val value = el.textContent ?: ""
            assertTrue("Blank value for key '$name' in ${file.path}", value.isNotBlank())
            map[name] = value
        }
        return map
    }

    private fun extractFormatSpecifiers(value: String): List<String> =
        Regex("""%(?:\d+\$)?[sdif]""").findAll(value).map { it.value }.sorted().toList()

    @Test
    fun englishAndTurkishStringsHaveExactKeyAndFormatParity() {
        val enFile = File("src/main/res/values/strings.xml")
        val trFile = File("src/main/res/values-tr/strings.xml")

        val en = parseStringsXml(enFile)
        val tr = parseStringsXml(trFile)

        val missingInTr = en.keys - tr.keys
        val extraInTr = tr.keys - en.keys
        assertTrue("Keys missing in values-tr/strings.xml: $missingInTr", missingInTr.isEmpty())
        assertTrue("Extra keys in values-tr/strings.xml: $extraInTr", extraInTr.isEmpty())
        assertEquals(en.size, tr.size)

        for ((key, enVal) in en) {
            val trVal = tr.getValue(key)
            val enSpecs = extractFormatSpecifiers(enVal)
            val trSpecs = extractFormatSpecifiers(trVal)
            assertEquals(
                "Format specifier mismatch for '$key': en='$enVal' vs tr='$trVal'",
                enSpecs,
                trSpecs,
            )
        }
    }

    @Test
    fun localesConfigDeclaresEnglishAndTurkish() {
        val cfg = File("src/main/res/xml/locales_config.xml")
        assertTrue("Missing locales_config.xml at ${cfg.absolutePath}", cfg.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(cfg)
        val nodes = doc.getElementsByTagName("locale")
        val tags = mutableSetOf<String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            tags += el.getAttribute("android:name")
        }
        assertTrue("locales_config.xml must declare 'en' and 'tr', got $tags", tags.containsAll(setOf("en", "tr")))
    }
}
