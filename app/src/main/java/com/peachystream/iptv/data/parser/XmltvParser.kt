package com.peachystream.iptv.data.parser

import com.peachystream.iptv.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

object XmltvParser {

    /**
     * Convenience wrapper returning all parsed programs in a list (used by unit tests & small feeds).
     */
    fun parse(
        inputStream: InputStream,
        profileId: Long,
        keepFromMs: Long = System.currentTimeMillis() - 2L * 3600_000L,
        keepUntilMs: Long = System.currentTimeMillis() + 24L * 3600_000L,
        allowedChannelIds: Set<String>? = null
    ): List<EpgProgramEntity> {
        val all = mutableListOf<EpgProgramEntity>()
        parseStreaming(
            inputStream = inputStream,
            profileId = profileId,
            keepFromMs = keepFromMs,
            keepUntilMs = keepUntilMs,
            allowedChannelIds = allowedChannelIds
        ) { batch ->
            all.addAll(batch)
        }
        return all
    }

    /**
     * Streams XMLTV (plain XML or .xml.gz) in small batches so giant 50–150 MB provider EPG feeds
     * never exhaust heap memory. When [allowedChannelIds] is non-null and non-empty, only programs
     * belonging to channels present in the user's playlist are emitted.
     */
    fun parseStreaming(
        inputStream: InputStream,
        profileId: Long,
        keepFromMs: Long = System.currentTimeMillis() - 2L * 3600_000L,
        keepUntilMs: Long = System.currentTimeMillis() + 24L * 3600_000L,
        allowedChannelIds: Set<String>? = null,
        batchSize: Int = 500,
        maxTotalPrograms: Int = 60_000,
        onBatch: (List<EpgProgramEntity>) -> Unit
    ): Int {
        val buffered = BufferedInputStream(inputStream, 32 * 1024)
        buffered.mark(2)
        val b1 = buffered.read()
        val b2 = buffered.read()
        buffered.reset()

        val actualStream = if (b1 == 0x1F && b2 == 0x8B) {
            GZIPInputStream(buffered)
        } else {
            buffered
        }

        val normalizedAllowed = allowedChannelIds
            ?.map { it.lowercase() }
            ?.toHashSet()
            ?.takeIf { it.isNotEmpty() }

        val channelNames = HashMap<String, String>(512)
        val batch = ArrayList<EpgProgramEntity>(batchSize)
        var emittedTotal = 0

        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(actualStream, "UTF-8")

        // Reuse SimpleDateFormat instances per parse pass (much faster on 100k+ programmes)
        val formats = listOf(
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
            SimpleDateFormat("yyyyMMddHHmmssZ", Locale.US),
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        )

        var eventType = parser.eventType
        var currentChannelId: String? = null

        var inProgramme = false
        var skipCurrentProgramme = false
        var progChannelId = ""
        var progStart = 0L
        var progStop = 0L
        var progTitle = ""
        var progDesc = ""
        var progCategory = ""
        var progIcon: String? = null

        while (eventType != XmlPullParser.END_DOCUMENT && emittedTotal < maxTotalPrograms) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "channel" -> {
                            val id = parser.getAttributeValue(null, "id").orEmpty()
                            currentChannelId = if (normalizedAllowed == null || id.lowercase() in normalizedAllowed) {
                                id
                            } else {
                                null
                            }
                        }

                        "display-name" -> {
                            val chId = currentChannelId
                            if (!chId.isNullOrBlank() && !channelNames.containsKey(chId)) {
                                channelNames[chId] = safeNextText(parser).trim()
                            }
                        }

                        "programme" -> {
                            progChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                            val allowed = normalizedAllowed == null || progChannelId.lowercase() in normalizedAllowed
                            if (!allowed) {
                                inProgramme = true
                                skipCurrentProgramme = true
                            } else {
                                progStart = parseXmltvTimestampFast(parser.getAttributeValue(null, "start"), formats)
                                progStop = parseXmltvTimestampFast(parser.getAttributeValue(null, "stop"), formats)
                                val effectiveStop = if (progStop > progStart) progStop else progStart + 3600_000L
                                val inWindow = progStart > 0L && effectiveStop >= keepFromMs && progStart <= keepUntilMs
                                inProgramme = true
                                skipCurrentProgramme = !inWindow
                                if (inWindow) {
                                    progStop = effectiveStop
                                    progTitle = ""
                                    progDesc = ""
                                    progCategory = ""
                                    progIcon = null
                                }
                            }
                        }

                        "title" -> if (inProgramme && !skipCurrentProgramme && progTitle.isBlank()) {
                            progTitle = safeNextText(parser).trim()
                        }

                        "desc" -> if (inProgramme && !skipCurrentProgramme && progDesc.isBlank()) {
                            progDesc = safeNextText(parser).trim().take(300)
                        }

                        "category" -> if (inProgramme && !skipCurrentProgramme && progCategory.isBlank()) {
                            progCategory = safeNextText(parser).trim()
                        }

                        "icon" -> if (inProgramme && !skipCurrentProgramme && progIcon == null) {
                            progIcon = parser.getAttributeValue(null, "src")?.takeIf { it.isNotBlank() }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.name.lowercase()) {
                        "channel" -> currentChannelId = null
                        "programme" -> {
                            if (inProgramme && !skipCurrentProgramme && progChannelId.isNotBlank() && progTitle.isNotBlank()) {
                                batch.add(
                                    EpgProgramEntity(
                                        profileId = profileId,
                                        channelTvgId = progChannelId,
                                        channelDisplayName = channelNames[progChannelId].orEmpty(),
                                        title = progTitle,
                                        description = progDesc,
                                        category = progCategory,
                                        startTimeMs = progStart,
                                        endTimeMs = progStop,
                                        iconUrl = progIcon
                                    )
                                )
                                emittedTotal++
                                if (batch.size >= batchSize) {
                                    onBatch(batch.toList())
                                    batch.clear()
                                }
                            }
                            inProgramme = false
                            skipCurrentProgramme = false
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }
        return emittedTotal
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            parser.nextText().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseXmltvTimestampFast(raw: String?, formats: List<SimpleDateFormat>): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
        for (sdf in formats) {
            try {
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next
            }
        }
        return 0L
    }

    /**
     * Parses XMLTV timestamps such as "20261230193000 +0000" or "20261230193000 -0500" or "20261230193000".
     */
    fun parseXmltvTimestamp(raw: String?): Long {
        val formats = listOf(
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
            SimpleDateFormat("yyyyMMddHHmmssZ", Locale.US),
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        )
        return parseXmltvTimestampFast(raw, formats)
    }
}
