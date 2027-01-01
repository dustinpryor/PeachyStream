package com.peachystream.iptv.data.catchup

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.local.PlaylistSourceType
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CatchupProgram(
    val id: String,
    val title: String,
    val description: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long,
    val serverStartRaw: String? = null,
    val hasArchive: Boolean = true,
    val isNowPlaying: Boolean = false,
    val isSyntheticSlot: Boolean = false
) {
    val durationMs: Long get() = (endTimeMs - startTimeMs).coerceAtLeast(60_000L)
}

data class CatchupPlaybackRequest(
    val primaryUrl: String,
    val fallbackUrl: String? = null,
    val durationMs: Long
)

object CatchupUrlBuilder {

    private val xtreamStartRegex = Regex("""^(\d{4}-\d{2}-\d{2})[\sT:](\d{2}):(\d{2})(?::\d{2})?$""")
    private val xtreamStreamUrlRegex = Regex(
        """^(https?://[^/]+)(?:/live)?/([^/]+)/([^/]+)/([^/?#.]+)(?:\.[a-zA-Z0-9]+)?(?:\?.*)?$"""
    )

    /**
     * Builds the catch-up / timeshift playback URL (plus an optional fallback URL) for Xtream Codes
     * and standard M3U catch-up modes (`default`, `append`, `shift`, `flussonic`, `xc`).
     */
    fun buildPlaybackRequest(
        channel: ChannelEntity,
        profile: PlaylistProfileEntity?,
        program: CatchupProgram,
        nowMs: Long = System.currentTimeMillis()
    ): CatchupPlaybackRequest? {
        if (channel.catchupDays <= 0) return null

        val startMs = program.startTimeMs
        val endMs = program.endTimeMs.coerceAtLeast(startMs + 60_000L)
        val durationSec = ((endMs - startMs) / 1000L).coerceAtLeast(60L)
        val durationMin = ((durationSec + 59L) / 60L).coerceAtLeast(1L)
        val startSec = startMs / 1000L
        val endSec = endMs / 1000L
        val nowSec = nowMs / 1000L
        val durationMs = durationSec * 1000L

        val mode = channel.catchupType.trim().lowercase(Locale.US)
        val isXtreamProfile = profile?.sourceType == PlaylistSourceType.XTREAM.name &&
            !profile.xtreamServerUrl.isNullOrBlank() &&
            !profile.xtreamUsername.isNullOrBlank() &&
            !profile.xtreamPassword.isNullOrBlank() &&
            channel.streamId.isNotBlank()

        // 1. Xtream Codes native timeshift URL
        if (isXtreamProfile && channel.catchupSource.isBlank() && (mode.isBlank() || mode == "xc" || mode == "default")) {
            val base = profile!!.xtreamServerUrl!!.trim().trimEnd('/')
            val encUser = enc(profile.xtreamUsername!!.trim())
            val encPass = enc(profile.xtreamPassword!!.trim())
            val startSlug = formatXtreamStartSlug(program.serverStartRaw, startMs)
            val streamId = enc(channel.streamId.trim())
            return CatchupPlaybackRequest(
                primaryUrl = "$base/timeshift/$encUser/$encPass/$durationMin/$startSlug/$streamId.ts",
                fallbackUrl = "$base/timeshift/$encUser/$encPass/$durationMin/$startSlug/$streamId.m3u8",
                durationMs = durationMs
            )
        }

        // 2. M3U explicit Xtream mode (`catchup="xc"`)
        if (mode == "xc" && channel.catchupSource.isBlank()) {
            val match = xtreamStreamUrlRegex.find(channel.streamUrl.trim())
            if (match != null) {
                val (base, user, pass, id) = match.destructured
                val startSlug = formatXtreamStartSlug(program.serverStartRaw, startMs)
                return CatchupPlaybackRequest(
                    primaryUrl = "$base/timeshift/$user/$pass/$durationMin/$startSlug/$id.ts",
                    fallbackUrl = "$base/timeshift/$user/$pass/$durationMin/$startSlug/$id.m3u8",
                    durationMs = durationMs
                )
            }
        }

        // 3. M3U `append` with `catchup-source`
        if (mode == "append" && channel.catchupSource.isNotBlank()) {
            val expanded = expandTemplate(channel.catchupSource, startMs, endMs, nowSec)
            val joined = joinUrlSuffix(channel.streamUrl, expanded)
            return CatchupPlaybackRequest(primaryUrl = joined, durationMs = durationMs)
        }

        // 4. M3U `default` / custom `catchup-source` template
        if (channel.catchupSource.isNotBlank()) {
            val expanded = expandTemplate(channel.catchupSource, startMs, endMs, nowSec)
            val resolved = if (expanded.startsWith("http://", true) || expanded.startsWith("https://", true)) {
                expanded
            } else {
                joinUrlSuffix(channel.streamUrl, expanded)
            }
            return CatchupPlaybackRequest(primaryUrl = resolved, durationMs = durationMs)
        }

        // 5. Flussonic (`flussonic`, `flussonic-hls`, `flussonic-ts`, `fs`)
        if (mode == "flussonic" || mode == "flussonic-hls" || mode == "flussonic-ts" || mode == "fs") {
            val primary = buildFlussonicUrl(channel.streamUrl, startSec, durationSec, useTimeshiftAbs = false)
            val fallback = buildFlussonicUrl(channel.streamUrl, startSec, durationSec, useTimeshiftAbs = true)
            return CatchupPlaybackRequest(
                primaryUrl = primary,
                fallbackUrl = fallback.takeIf { it != primary },
                durationMs = durationMs
            )
        }

        // 6. Standard `shift` (and fallback for M3U channels with `catchup-days` / `tvg-rec` only)
        val sep = if ("?" in channel.streamUrl) "&" else "?"
        return CatchupPlaybackRequest(
            primaryUrl = "${channel.streamUrl}${sep}utc=$startSec&lutc=$nowSec",
            fallbackUrl = "${channel.streamUrl}${sep}utc=$startSec&duration=$durationSec",
            durationMs = durationMs
        )
    }

    /**
     * Generates clean 1-hour catch-up time slots backwards across [catchupDays] when a provider
     * supports catch-up on a channel but has no past EPG program metadata.
     */
    fun buildHourlyFallbackSlots(
        catchupDays: Int,
        nowMs: Long = System.currentTimeMillis()
    ): List<CatchupProgram> {
        val days = catchupDays.coerceIn(1, 7)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val hourFmt = SimpleDateFormat("h:mm a", Locale.US)
        val slots = ArrayList<CatchupProgram>(days * 24)
        val currentHourStart = cal.timeInMillis

        // Current in-progress hour (timeshift back to top of the hour)
        if (nowMs - currentHourStart >= 2 * 60_000L) {
            slots.add(
                CatchupProgram(
                    id = "slot_$currentHourStart",
                    title = "Watch from ${hourFmt.format(Date(currentHourStart))}",
                    description = "Hourly catch-up replay (EPG guide unavailable for this channel)",
                    startTimeMs = currentHourStart,
                    endTimeMs = currentHourStart + 3600_000L,
                    isNowPlaying = true,
                    isSyntheticSlot = true
                )
            )
        }

        val totalPastHours = days * 24
        for (h in 1..totalPastHours) {
            val start = currentHourStart - h * 3600_000L
            val end = start + 3600_000L
            slots.add(
                CatchupProgram(
                    id = "slot_$start",
                    title = "${hourFmt.format(Date(start))} – ${hourFmt.format(Date(end))}",
                    description = "Hourly catch-up replay (EPG guide unavailable for this channel)",
                    startTimeMs = start,
                    endTimeMs = end,
                    isSyntheticSlot = true
                )
            )
        }
        return slots
    }

    internal fun formatXtreamStartSlug(serverStartRaw: String?, startMs: Long): String {
        val raw = serverStartRaw?.trim().orEmpty()
        val match = xtreamStartRegex.find(raw)
        if (match != null) {
            val (datePart, hourPart, minPart) = match.destructured
            return "$datePart:$hourPart-$minPart"
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(startMs))
    }

    internal fun expandTemplate(
        template: String,
        startMs: Long,
        endMs: Long,
        nowSec: Long
    ): String {
        val startSec = startMs / 1000L
        val endSec = endMs / 1000L
        val durationSec = (endSec - startSec).coerceAtLeast(60L)
        val offsetSec = (nowSec - startSec).coerceAtLeast(0L)

        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = startMs }
        val endCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = endMs }

        fun pad2(v: Int): String = "%02d".format(Locale.US, v)

        val replacements = linkedMapOf(
            "\${start}" to startSec.toString(),
            "{utc}" to startSec.toString(),
            "{start}" to startSec.toString(),
            "\${end}" to endSec.toString(),
            "{utcend}" to endSec.toString(),
            "{end}" to endSec.toString(),
            "\${timestamp}" to nowSec.toString(),
            "{lutc}" to nowSec.toString(),
            "{now}" to nowSec.toString(),
            "\${duration}" to durationSec.toString(),
            "{duration}" to durationSec.toString(),
            "\${offset}" to offsetSec.toString(),
            "{offset}" to offsetSec.toString(),
            "{Y}" to "%04d".format(Locale.US, utcCal.get(Calendar.YEAR)),
            "{m}" to pad2(utcCal.get(Calendar.MONTH) + 1),
            "{d}" to pad2(utcCal.get(Calendar.DAY_OF_MONTH)),
            "{H}" to pad2(utcCal.get(Calendar.HOUR_OF_DAY)),
            "{M}" to pad2(utcCal.get(Calendar.MINUTE)),
            "{S}" to pad2(utcCal.get(Calendar.SECOND)),
            "{eY}" to "%04d".format(Locale.US, endCal.get(Calendar.YEAR)),
            "{em}" to pad2(endCal.get(Calendar.MONTH) + 1),
            "{ed}" to pad2(endCal.get(Calendar.DAY_OF_MONTH)),
            "{eH}" to pad2(endCal.get(Calendar.HOUR_OF_DAY)),
            "{eM}" to pad2(endCal.get(Calendar.MINUTE)),
            "{eS}" to pad2(endCal.get(Calendar.SECOND))
        )

        var out = template
        for ((token, value) in replacements) {
            if (out.contains(token)) {
                out = out.replace(token, value)
            }
        }
        return out
    }

    private fun joinUrlSuffix(baseUrl: String, suffix: String): String {
        val cleanBase = baseUrl.trim()
        val cleanSuffix = suffix.trim()
        return when {
            cleanSuffix.startsWith("?") && "?" in cleanBase -> "$cleanBase&${cleanSuffix.removePrefix("?")}"
            cleanSuffix.startsWith("&") && "?" !in cleanBase -> "$cleanBase?${cleanSuffix.removePrefix("&")}"
            else -> "$cleanBase$cleanSuffix"
        }
    }

    private fun buildFlussonicUrl(
        streamUrl: String,
        startSec: Long,
        durationSec: Long,
        useTimeshiftAbs: Boolean
    ): String {
        val queryIndex = streamUrl.indexOf('?')
        val pathPart = if (queryIndex >= 0) streamUrl.substring(0, queryIndex) else streamUrl
        val queryPart = if (queryIndex >= 0) streamUrl.substring(queryIndex) else ""

        val replacement = if (useTimeshiftAbs) {
            "timeshift_abs-$startSec.m3u8"
        } else {
            "archive-$startSec-$durationSec.m3u8"
        }

        val updatedPath = when {
            pathPart.endsWith("/index.m3u8", true) ->
                pathPart.substringBeforeLast('/') + "/$replacement"
            pathPart.endsWith("/mono.m3u8", true) ->
                pathPart.substringBeforeLast('/') + "/$replacement"
            pathPart.endsWith("/mpegts", true) ->
                pathPart.substringBeforeLast('/') + "/timeshift_abs-$startSec.ts"
            pathPart.endsWith(".m3u8", true) ->
                pathPart.substringBeforeLast('/') + "/$replacement"
            else ->
                "${pathPart.trimEnd('/')}/$replacement"
        }
        return "$updatedPath$queryPart"
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
