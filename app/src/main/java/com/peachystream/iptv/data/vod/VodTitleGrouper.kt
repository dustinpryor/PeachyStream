package com.peachystream.iptv.data.vod

import com.peachystream.iptv.data.local.VodItemEntity
import java.util.Locale

data class VodFormatVariant(
    val item: VodItemEntity,
    val qualityBadge: String,
    val formatDetails: String,
    val qualityRank: Int
)

data class VodTitleGroup(
    val groupKey: String,
    val displayTitle: String,
    val primaryItem: VodItemEntity,
    val variants: List<VodFormatVariant>
) {
    val variantCount: Int get() = variants.size
    val hasMultipleFormats: Boolean get() = variants.size > 1
    val anyFavorite: Boolean get() = variants.any { it.item.isFavorite }
}

/**
 * Groups duplicate Movies & TV Shows listed in multiple resolutions/formats/categories into a single
 * clean listing while keeping every playable variant selectable via a Format Picker dialog.
 */
object VodTitleGrouper {

    private val LEADING_PREFIX_REGEX = Regex(
        """^\s*(?:\[[^\]]{1,24}]|\([^)]{1,16}\)|(?:[A-Z]{2,4}|4K|UHD|FHD|HD|SD|HEVC|H265|CAM|VIP|TOP|NEW|MULTI|RAW|DOLBY|HDR|IMAX|NF|AMZ|NETFLIX|DISNEY|APPLE|HBO|MAX|EN|ENG|US|USA|UK|CA|ES|FR|DE|IT|PT|LAT|LATINO|AR|IN)\s*[:|\-–—/>]+)\s*""",
        RegexOption.IGNORE_CASE
    )

    private val BRACKET_TAG_REGEX = Regex("""\[[^\]]*]""")
    private val PAREN_YEAR_REGEX = Regex("""\(((?:19|20)\d{2})\)""")
    private val TRAILING_YEAR_REGEX = Regex("""(?:^|[\s\-–—._|])((?:19|20)\d{2})(?:\s*$)""")
    private val NON_YEAR_PAREN_FORMAT_REGEX = Regex(
        """\(([^)]*(?:4k|uhd|2160p|1080p|fhd|720p|480p|\bhd\b|\bsd\b|hevc|h\.?265|x265|h\.?264|x264|hdr10?|dolby|atmos|bluray|blu-ray|web-?dl|webrip|remux|cam|hdcam|telesync|\bts\b|dvdrip|multi|dual|sub|dub|eng|english|60fps|3d|imax|raw)[^)]*)\)""",
        RegexOption.IGNORE_CASE
    )

    private val INLINE_FORMAT_TOKEN_REGEX = Regex(
        """(?i)(?:^|[\s._\-–—|/]+)(?:4k|uhd|2160p|1080p|fhd|full\s*hd|720p|480p|hd|sd|hevc|h\.?265|x265|h\.?264|x264|av1|hdr10\+?|hdr|dolby\s*vision|dv|dolby\s*atmos|atmos|bluray|blu-ray|bdrip|brrip|web-?dl|webrip|remux|hdcam|camrip|cam|telesync|ts|dvdrip|multi-?sub|multisub|multi|dual\s*audio|hardsub|subbed|dubbed|eng|english|60fps|3d|imax|raw)(?=$|[\s._\-–—|/]+)""",
        RegexOption.IGNORE_CASE
    )

    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val PUNCT_STRIP_REGEX = Regex("""[^a-z0-9\s]""")

    fun extractYear(name: String, releaseYear: String = ""): String {
        val fromField = Regex("""(?:19|20)\d{2}""").find(releaseYear)?.value
        if (!fromField.isNullOrBlank()) return fromField
        val fromParens = PAREN_YEAR_REGEX.find(name)?.groupValues?.getOrNull(1)
        if (!fromParens.isNullOrBlank()) return fromParens
        return TRAILING_YEAR_REGEX.find(name.trim())?.groupValues?.getOrNull(1).orEmpty()
    }

    /**
     * Produces a human-readable cleaned title with provider prefixes & quality tags removed.
     */
    fun cleanDisplayTitle(rawName: String): String {
        var s = rawName.trim()
        // Strip stacked leading provider prefixes (e.g. "US | 4K - Dune: Part Two")
        repeat(4) {
            val next = LEADING_PREFIX_REGEX.replace(s, "")
            if (next == s || next.isBlank()) return@repeat
            s = next.trim()
        }
        s = BRACKET_TAG_REGEX.replace(s, " ")
        s = NON_YEAR_PAREN_FORMAT_REGEX.replace(s, " ")
        // Strip trailing year in parens or bare so displayTitle is crisp (year is shown in metadata)
        s = PAREN_YEAR_REGEX.replace(s, " ")
        // Strip trailing format/quality tokens iteratively
        repeat(5) {
            val cleaned = stripTrailingFormatToken(s)
            if (cleaned == s || cleaned.isBlank()) return@repeat
            s = cleaned
        }
        s = s.trim(' ', '-', '–', '—', '|', ':', '/', '.', '_')
        s = MULTI_SPACE_REGEX.replace(s, " ").trim()
        return s.ifBlank { rawName.trim() }
    }

    private fun stripTrailingFormatToken(input: String): String {
        val trimmed = input.trim().trimEnd('-', '–', '—', '|', ':', '/', '.', '_')
        // Only strip quality tokens from the tail or after separators so words inside real titles
        // (like "The Man from Earth") stay intact.
        val tailRegex = Regex(
            """(?i)[\s._\-–—|/]+(?:4k|uhd|2160p|1080p|fhd|full\s*hd|720p|480p|hd|sd|hevc|h\.?265|x265|h\.?264|x264|av1|hdr10\+?|hdr|dolby\s*vision|dv|dolby\s*atmos|atmos|bluray|blu-ray|bdrip|brrip|web-?dl|webrip|remux|hdcam|camrip|cam|telesync|dvdrip|multi-?sub|multisub|multi|dual\s*audio|hardsub|subbed|dubbed|60fps|3d|imax|raw|eng|english|us|uk)$"""
        )
        val result = tailRegex.replace(trimmed, "").trim()
        return if (result.isNotBlank()) result else input
    }

    /**
     * Normalized title key used for matching duplicate listings across formats & categories.
     */
    fun normalizeTitleKey(rawName: String): String {
        var cleaned = cleanDisplayTitle(rawName).lowercase(Locale.US)
        cleaned = INLINE_FORMAT_TOKEN_REGEX.replace(cleaned, " ")
        cleaned = cleaned.replace("&", " and ")
        cleaned = PUNCT_STRIP_REGEX.replace(cleaned, " ")
        cleaned = MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
        return cleaned.ifBlank {
            PUNCT_STRIP_REGEX.replace(rawName.lowercase(Locale.US), " ")
                .let { MULTI_SPACE_REGEX.replace(it, " ").trim() }
        }
    }

    /**
     * Extracts a clear quality badge, secondary format details, and sorting rank for a VOD item.
     */
    fun extractFormatVariant(item: VodItemEntity): VodFormatVariant {
        val combined = "${item.name} ${item.categoryName}".lowercase(Locale.US)
        val urlLower = item.streamUrl.lowercase(Locale.US)

        val (badge, rank) = when {
            Regex("""\b(4k|uhd|2160p)\b""").containsMatchIn(combined) -> "4K UHD" to 500
            Regex("""\b(1080p|fhd|full\s*hd|remux|bluray|blu-ray)\b""").containsMatchIn(combined) -> "1080p FHD" to 400
            Regex("""\b(720p|hd|web-?dl|webrip)\b""").containsMatchIn(combined) -> "720p HD" to 300
            Regex("""\b(hdcam|camrip|cam|telesync|ts)\b""").containsMatchIn(combined) -> "CAM / TS" to 100
            Regex("""\b(480p|sd|dvdrip)\b""").containsMatchIn(combined) -> "SD" to 200
            else -> "Standard" to 250
        }

        val extras = mutableListOf<String>()
        if (Regex("""\b(dolby\s*vision|dv)\b""").containsMatchIn(combined)) extras += "Dolby Vision"
        else if (Regex("""\bhdr10\+?\b""").containsMatchIn(combined)) extras += "HDR10"
        else if (Regex("""\bhdr\b""").containsMatchIn(combined)) extras += "HDR"

        if (Regex("""\b(hevc|h\.?265|x265)\b""").containsMatchIn(combined)) extras += "HEVC"
        else if (Regex("""\bav1\b""").containsMatchIn(combined)) extras += "AV1"

        if (Regex("""\batmos\b""").containsMatchIn(combined)) extras += "Atmos"
        if (Regex("""\b60\s*fps\b""").containsMatchIn(combined)) extras += "60fps"
        if (Regex("""\b3d\b""").containsMatchIn(combined)) extras += "3D"
        if (Regex("""\bimax\b""").containsMatchIn(combined)) extras += "IMAX"
        if (Regex("""\b(multi-?sub|multisub|multi)\b""").containsMatchIn(combined)) extras += "Multi"
        if (Regex("""\bdual\s*audio\b""").containsMatchIn(combined)) extras += "Dual Audio"

        val ext = when {
            urlLower.endsWith(".mkv") || urlLower.contains(".mkv?") -> "MKV"
            urlLower.endsWith(".mp4") || urlLower.contains(".mp4?") -> "MP4"
            urlLower.endsWith(".m3u8") || urlLower.contains(".m3u8?") -> "HLS"
            urlLower.endsWith(".avi") -> "AVI"
            else -> null
        }
        if (ext != null) extras += ext
        if (item.categoryName.isNotBlank()) extras += item.categoryName

        val details = extras.distinct().joinToString(" • ").ifBlank { "Default stream" }
        return VodFormatVariant(
            item = item,
            qualityBadge = badge,
            formatDetails = details,
            qualityRank = rank + (if ("HDR" in details || "Dolby Vision" in details) 15 else 0) +
                (if ("HEVC" in details) 5 else 0)
        )
    }

    /**
     * Groups a list of VOD items preserving the original first-seen order of the input list
     * (so user sort order like A-Z, Recently Added, Rating, etc. stays intact!).
     */
    fun groupItems(items: List<VodItemEntity>): List<VodTitleGroup> {
        if (items.isEmpty()) return emptyList()

        // Step 1: bucket by (vodType, normalizedTitleKey) preserving insertion order
        val titleBuckets = LinkedHashMap<String, MutableList<VodItemEntity>>()
        for (item in items) {
            val normTitle = normalizeTitleKey(item.name)
            val bucketKey = "${item.vodType.uppercase(Locale.US)}|$normTitle"
            titleBuckets.getOrPut(bucketKey) { mutableListOf() }.add(item)
        }

        val groups = ArrayList<VodTitleGroup>(titleBuckets.size)
        for ((bucketKey, bucketItems) in titleBuckets) {
            if (bucketItems.size == 1) {
                val only = bucketItems.first()
                val variant = extractFormatVariant(only)
                groups.add(
                    VodTitleGroup(
                        groupKey = bucketKey,
                        displayTitle = cleanDisplayTitle(only.name),
                        primaryItem = only,
                        variants = listOf(variant)
                    )
                )
                continue
            }

            // Check if this bucket contains distinct remakes with different years (e.g. Dune 1984 vs Dune 2021)
            val distinctYears = bucketItems
                .map { extractYear(it.name, it.releaseYear) }
                .filter { it.isNotBlank() }
                .distinct()

            if (distinctYears.size <= 1) {
                groups.add(buildGroup(bucketKey, bucketItems))
            } else {
                // Separate by explicit year; yearless items stay in their own bucket so remakes never collide
                val byYear = LinkedHashMap<String, MutableList<VodItemEntity>>()
                for (item in bucketItems) {
                    val y = extractYear(item.name, item.releaseYear)
                    byYear.getOrPut("$bucketKey|$y") { mutableListOf() }.add(item)
                }
                byYear.forEach { (yk, subItems) ->
                    groups.add(buildGroup(yk, subItems))
                }
            }
        }
        return groups
    }

    /**
     * Convenience helper that finds all format variants matching [target] inside [candidates].
     */
    fun findVariantsFor(target: VodItemEntity, candidates: List<VodItemEntity>): List<VodFormatVariant> {
        val targetNorm = normalizeTitleKey(target.name)
        val targetYear = extractYear(target.name, target.releaseYear)
        val matched = candidates.filter { cand ->
            if (!cand.vodType.equals(target.vodType, ignoreCase = true)) return@filter false
            if (normalizeTitleKey(cand.name) != targetNorm) return@filter false
            val candYear = extractYear(cand.name, cand.releaseYear)
            targetYear.isBlank() || candYear.isBlank() || targetYear == candYear
        }
        val effective = if (matched.any { it.id == target.id }) matched else matched + target
        return sortVariants(effective.distinctBy { it.id }.map { extractFormatVariant(it) })
    }

    private fun buildGroup(groupKey: String, items: List<VodItemEntity>): VodTitleGroup {
        val sortedVariants = sortVariants(items.map { extractFormatVariant(it) })
        // Choose best primary representative: prefer watched/favorited with poster/year, else highest quality
        val primary = sortedVariants.maxWithOrNull(
            compareBy<VodFormatVariant>(
                { it.item.lastWatchedAt > 0L },
                { it.item.isFavorite },
                { !it.item.posterUrl.isNullOrBlank() },
                { it.item.releaseYear.isNotBlank() },
                { it.qualityRank }
            )
        )?.item ?: items.first()

        val displayTitle = cleanDisplayTitle(primary.name)
        // Aggregate favorite & best resume state onto primary display entity if needed while keeping its real ID
        val anyFav = items.any { it.isFavorite }
        val latestWatched = items.maxByOrNull { it.lastWatchedAt }
        val bestPoster = primary.posterUrl?.takeIf { it.isNotBlank() }
            ?: items.firstNotNullOfOrNull { it.posterUrl?.takeIf { u -> u.isNotBlank() } }
        val bestYear = primary.releaseYear.ifBlank {
            items.firstNotNullOfOrNull { extractYear(it.name, it.releaseYear).takeIf { y -> y.isNotBlank() } }.orEmpty()
        }
        val bestRating = primary.rating.ifBlank {
            items.firstNotNullOfOrNull { it.rating.takeIf { r -> r.isNotBlank() } }.orEmpty()
        }
        val mergedPrimary = primary.copy(
            isFavorite = anyFav,
            posterUrl = bestPoster,
            releaseYear = bestYear,
            rating = bestRating,
            lastWatchedAt = maxOf(primary.lastWatchedAt, latestWatched?.lastWatchedAt ?: 0L),
            resumePositionMs = if (primary.resumePositionMs > 0L) primary.resumePositionMs else (latestWatched?.resumePositionMs ?: 0L),
            durationMs = if (primary.durationMs > 0L) primary.durationMs else (latestWatched?.durationMs ?: 0L)
        )
        return VodTitleGroup(
            groupKey = groupKey,
            displayTitle = displayTitle,
            primaryItem = mergedPrimary,
            variants = sortedVariants
        )
    }

    private fun sortVariants(variants: List<VodFormatVariant>): List<VodFormatVariant> {
        return variants.sortedWith(
            compareByDescending<VodFormatVariant> { it.qualityRank }
                .thenByDescending { it.item.lastWatchedAt }
                .thenBy { it.item.name.lowercase(Locale.US) }
        )
    }
}
