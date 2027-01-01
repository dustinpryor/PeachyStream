package com.peachystream.iptv

import com.peachystream.iptv.data.parser.XmltvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class XmltvParserTest {

    @Test
    fun parsesPlainAndGzipXmltvFeeds() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="espn.us">
                <display-name>ESPN HD</display-name>
              </channel>
              <programme start="20261230180000 +0000" stop="20261230200000 +0000" channel="espn.us">
                <title>NBA Live: Lakers vs Celtics</title>
                <desc>Primetime basketball showdown.</desc>
                <category>Sports</category>
              </programme>
            </tv>
        """.trimIndent()

        val startMs = XmltvParser.parseXmltvTimestamp("20261230180000 +0000")
        assertTrue(startMs > 0L)

        val plainPrograms = XmltvParser.parse(
            inputStream = xml.byteInputStream(Charsets.UTF_8),
            profileId = 1L,
            keepFromMs = startMs - 3600_000L,
            keepUntilMs = startMs + 7200_000L
        )
        assertEquals(1, plainPrograms.size)
        assertEquals("NBA Live: Lakers vs Celtics", plainPrograms[0].title)
        assertEquals("ESPN HD", plainPrograms[0].channelDisplayName)
        assertEquals("Sports", plainPrograms[0].category)

        // Verify GZIP-compressed .xml.gz support
        val gzipBytes = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { it.write(xml.toByteArray(Charsets.UTF_8)) }
            bos.toByteArray()
        }
        val gzipPrograms = XmltvParser.parse(
            inputStream = gzipBytes.inputStream(),
            profileId = 1L,
            keepFromMs = startMs - 3600_000L,
            keepUntilMs = startMs + 7200_000L
        )
        assertEquals(1, gzipPrograms.size)
        assertEquals("espn.us", gzipPrograms[0].channelTvgId)
    }
}
