package com.peachystream.iptv.data.parser

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class ParsedM3uPlaylist(
    val detectedEpgUrl: String?,
    val liveChannels: List<ParsedM3uChannel>,
    val vodMovies: List<ParsedM3uVod>,
    val vodSeries: List<ParsedM3uSeriesEpisode>
)

data class ParsedM3uChannel(
    val name: String,
    val normalizedName: String,
    val streamUrl: String,
    val logoUrl: String?,
    val groupTitle: String,
    val tvgId: String,
    val tvgName: String,
    val channelNumber: Int,
    val userAgent: String?,
    val referrer: String?,
    val isAdult: Boolean,
    val catchupDays: Int,
    val catchupType: String = "",
    val catchupSource: String = ""
)

data class ParsedM3uVod(
    val name: String,
    val streamUrl: String,
    val posterUrl: String?,
    val categoryName: String,
    val releaseYear: String,
    val isAdult: Boolean,
    val containerExtension: String
)

data class ParsedM3uSeriesEpisode(
    val seriesName: String,
    val episodeTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val streamUrl: String,
    val posterUrl: String?,
    val categoryName: String,
    val isAdult: Boolean
)

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*"([^"]*)"""")
    private val headerEpgRegex = Regex("""(?:url-tvg|x-tvg-url)\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val seriesEpisodeRegex = Regex("""^(.*?)[\s._-]+[Ss](\d{1,2})[\s._-]*[Ee](\d{1,3})(.*)$""")
    private val seriesSeasonEpAltRegex = Regex("""^(.*?)[\s._-]+(?:Season|Ssn)\s*(\d{1,2})[\s._,-]*(?:Episode|Ep)\.?\s*(\d{1,3})(.*)$""", RegexOption.IGNORE_CASE)
    private val seriesXFormatRegex = Regex("""^(.*?)[\s._-]+(\d{1,2})x(\d{1,3})(?:\b(.*))?$""", RegexOption.IGNORE_CASE)
    private val yearRegex = Regex("""\((\d{4})\)""")

    private val adultKeywords = listOf(
        "adult", "xxx", "18+", "porn", "erotic", "nsfw", "for adults", "playboy", "brazzers"
    )

    private val movieGroupHints = listOf(
        "vod", "movie", "movies", "cinema", "film", "films", "4k movies", "uhd movies"
    )

    private val seriesGroupHints = listOf(
        "series", "tv show", "tv shows", "shows", "episodes", "boxset", "seasons", "miniseries", "mini-series", "docuseries"
    )

    private val videoExtensions = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v")

    fun parse(content: String): ParsedM3uPlaylist {
        return parse(content.byteInputStream(Charsets.UTF_8))
    }

    fun parse(inputStream: InputStream): ParsedM3uPlaylist {
        val liveChannels = mutableListOf<ParsedM3uChannel>()
        val vodMovies = mutableListOf<ParsedM3uVod>()
        val vodSeries = mutableListOf<ParsedM3uSeriesEpisode>()
        var detectedEpgUrl: String? = null

        parseStreaming(
            inputStream = inputStream,
            onEpgUrl = { if (detectedEpgUrl == null) detectedEpgUrl = it },
            onChannel = { liveChannels.add(it) },
            onMovie = { vodMovies.add(it) },
            onSeriesEpisode = { vodSeries.add(it) }
        )

        return ParsedM3uPlaylist(
            detectedEpgUrl = detectedEpgUrl,
            liveChannels = liveChannels,
            vodMovies = vodMovies,
            vodSeries = vodSeries
        )
    }

    /**
     * Streams an M3U/M3U8 input line-by-line, emitting each parsed Live channel, Movie, or Series
     * episode immediately so initial sign-in can enter the app after the first batch without waiting
     * for the entire playlist to download or fit in RAM.
     */
    fun parseStreaming(
        inputStream: InputStream,
        onEpgUrl: (String) -> Unit = {},
        onChannel: (ParsedM3uChannel) -> Unit = {},
        onMovie: (ParsedM3uVod) -> Unit = {},
        onSeriesEpisode: (ParsedM3uSeriesEpisode) -> Unit = {}
    ) {
        var pendingExtInf: String? = null
        var pendingUserAgent: String? = null
        var pendingReferrer: String? = null
        var autoChannelNum = 1

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var line = reader.readLine()
            while (line != null) {
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    when {
                        trimmed.startsWith("#EXTM3U", ignoreCase = true) -> {
                            val match = headerEpgRegex.find(trimmed)
                            val found = match?.groupValues?.get(1)?.split(",")?.firstOrNull()?.trim()
                            if (!found.isNullOrBlank()) {
                                onEpgUrl(found)
                            }
                        }

                        trimmed.startsWith("#EXTINF", ignoreCase = true) -> {
                            pendingExtInf = trimmed
                        }

                        trimmed.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                            val opt = trimmed.substringAfter(":").trim()
                            when {
                                opt.startsWith("http-user-agent=", ignoreCase = true) ->
                                    pendingUserAgent = opt.substringAfter("=").trim()

                                opt.startsWith("http-referrer=", ignoreCase = true) ->
                                    pendingReferrer = opt.substringAfter("=").trim()
                            }
                        }

                        trimmed.startsWith("#KODIPROP:", ignoreCase = true) -> {
                            // Ignore Kodi-specific metadata for now
                        }

                        !trimmed.startsWith("#") -> {
                            val extInf = pendingExtInf
                            if (extInf != null) {
                                processEntry(
                                    extInf = extInf,
                                    streamUrl = trimmed,
                                    userAgent = pendingUserAgent,
                                    referrer = pendingReferrer,
                                    fallbackChannelNum = autoChannelNum,
                                    onChannel = onChannel,
                                    onMovie = onMovie,
                                    onSeriesEpisode = onSeriesEpisode
                                )
                                autoChannelNum++
                            }
                            pendingExtInf = null
                            pendingUserAgent = null
                            pendingReferrer = null
                        }
                    }
                }
                line = reader.readLine()
            }
        }
    }

    private fun processEntry(
        extInf: String,
        streamUrl: String,
        userAgent: String?,
        referrer: String?,
        fallbackChannelNum: Int,
        onChannel: (ParsedM3uChannel) -> Unit,
        onMovie: (ParsedM3uVod) -> Unit,
        onSeriesEpisode: (ParsedM3uSeriesEpisode) -> Unit
    ) {
        val commaIndex = findDisplayNameComma(extInf)
        val metaPart = if (commaIndex >= 0) extInf.substring(0, commaIndex) else extInf
        val displayName = if (commaIndex >= 0) {
            extInf.substring(commaIndex + 1).trim()
        } else {
            "Channel $fallbackChannelNum"
        }

        val attrs = mutableMapOf<String, String>()
        for (match in attrRegex.findAll(metaPart)) {
            attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
        }

        val tvgId = attrs["tvg-id"].orEmpty()
        val tvgName = attrs["tvg-name"].orEmpty().ifBlank { displayName }
        val logoUrl = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
        val groupTitle = attrs["group-title"]?.takeIf { it.isNotBlank() } ?: "Uncategorized"
        val chNo = attrs["tvg-chno"]?.toIntOrNull() ?: fallbackChannelNum
        val rawCatchupType = (attrs["catchup"] ?: attrs["catchup-type"]).orEmpty().trim()
        val catchupSource = attrs["catchup-source"].orEmpty().trim()
        val parsedCatchupDays = attrs["catchup-days"]?.toIntOrNull()
            ?: attrs["tvg-rec"]?.toIntOrNull()
            ?: attrs["timeshift"]?.toIntOrNull()
            ?: 0
        val explicitDisabled = rawCatchupType.equals("none", ignoreCase = true) ||
            rawCatchupType == "0" ||
            rawCatchupType.equals("false", ignoreCase = true)
        val hasCatchupSupport = !explicitDisabled && (
            parsedCatchupDays > 0 ||
                catchupSource.isNotBlank() ||
                rawCatchupType.isNotBlank()
            )
        val catchupDays = if (hasCatchupSupport) {
            if (parsedCatchupDays > 0) parsedCatchupDays else 3
        } else {
            0
        }
        val catchupType = if (hasCatchupSupport) {
            rawCatchupType.ifBlank { if (catchupSource.isNotBlank()) "default" else "shift" }
        } else {
            ""
        }

        val lowerGroup = groupTitle.lowercase()
        val lowerName = displayName.lowercase()
        val lowerUrl = streamUrl.lowercase()

        val isAdult = adultKeywords.any { kw ->
            lowerGroup.contains(kw) || lowerName.contains(kw)
        }

        val ext = extractExtension(lowerUrl)
        val isSeriesUrl = lowerUrl.contains("/series/")
        val isMovieUrl = lowerUrl.contains("/movie/")
        val isSeriesGroup = seriesGroupHints.any { lowerGroup.contains(it) } && !lowerGroup.contains("24/7")
        val seriesMatch = seriesEpisodeRegex.find(displayName)
            ?: seriesSeasonEpAltRegex.find(displayName)
            ?: seriesXFormatRegex.find(displayName)

        when {
            isSeriesUrl ||
                (seriesMatch != null && !lowerGroup.contains("live")) ||
                (isSeriesGroup && !isMovieUrl && (ext in videoExtensions || !lowerUrl.endsWith(".m3u8"))) -> {
                val seriesName = seriesMatch?.groupValues?.get(1)?.trim()?.trimEnd('-', ':', '|', ' ')
                    ?.ifBlank { displayName } ?: displayName
                val season = seriesMatch?.groupValues?.get(2)?.toIntOrNull() ?: 1
                val episode = seriesMatch?.groupValues?.get(3)?.toIntOrNull() ?: 1
                val trailingTitle = seriesMatch?.groupValues?.getOrNull(4)?.trim()?.trimStart('-', ':', ' ')
                val epTitle = if (!trailingTitle.isNullOrBlank()) {
                    "S%02dE%02d - %s".format(season, episode, trailingTitle)
                } else {
                    "S%02dE%02d".format(season, episode)
                }
                onSeriesEpisode(
                    ParsedM3uSeriesEpisode(
                        seriesName = seriesName,
                        episodeTitle = epTitle,
                        seasonNumber = season,
                        episodeNumber = episode,
                        streamUrl = streamUrl,
                        posterUrl = logoUrl,
                        categoryName = groupTitle,
                        isAdult = isAdult
                    )
                )
            }

            isMovieUrl || (ext in videoExtensions && !lowerGroup.contains("live")) ||
                (movieGroupHints.any { lowerGroup.contains(it) } && !lowerUrl.endsWith(".m3u8")) -> {
                val year = yearRegex.find(displayName)?.groupValues?.get(1).orEmpty()
                onMovie(
                    ParsedM3uVod(
                        name = displayName,
                        streamUrl = streamUrl,
                        posterUrl = logoUrl,
                        categoryName = groupTitle,
                        releaseYear = year,
                        isAdult = isAdult,
                        containerExtension = ext.ifBlank { "mp4" }
                    )
                )
            }

            else -> {
                onChannel(
                    ParsedM3uChannel(
                        name = displayName,
                        normalizedName = normalizeChannelName(displayName),
                        streamUrl = streamUrl,
                        logoUrl = logoUrl,
                        groupTitle = groupTitle,
                        tvgId = tvgId,
                        tvgName = tvgName,
                        channelNumber = chNo,
                        userAgent = userAgent,
                        referrer = referrer,
                        isAdult = isAdult,
                        catchupDays = catchupDays,
                        catchupType = catchupType,
                        catchupSource = catchupSource
                    )
                )
            }
        }
    }

    private fun findDisplayNameComma(extInf: String): Int {
        var inQuotes = false
        for (i in extInf.indices) {
            when (extInf[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }

    private fun extractExtension(url: String): String {
        val clean = url.substringBefore("?").substringBefore("#")
        val lastDot = clean.lastIndexOf('.')
        val lastSlash = clean.lastIndexOf('/')
        if (lastDot > lastSlash && lastDot < clean.length - 1) {
            return clean.substring(lastDot + 1)
        }
        return ""
    }

    fun normalizeChannelName(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\b(us|usa|uk|ca|au|de|fr|es|hd|fhd|uhd|4k|sd|hevc|h265|raw|60fps|vip|backup|east|west|hd\+|tv)\b"""), " ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }
}
