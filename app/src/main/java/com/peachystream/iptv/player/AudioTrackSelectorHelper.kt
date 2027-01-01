package com.peachystream.iptv.player

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import java.util.Locale

/**
 * Pure-Kotlin representation of an audio track candidate exposed by ExoPlayer,
 * enabling deterministic scoring, human-friendly formatting, and unit testing.
 */
data class AudioTrackCandidate(
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String?,
    val label: String?,
    val mimeType: String?,
    val codecs: String? = null,
    val channelCount: Int = -1,
    val bitrate: Int = -1,
    val roleFlags: Int = 0,
    val selectionFlags: Int = 0,
    val isSupported: Boolean = true,
    val isSelected: Boolean = false
)

object AudioTrackSelectorHelper {

    private val NON_MAIN_LABEL_REGEX = Regex(
        pattern = """\b(ad|sap|secondary\s*audio|audio\s*description|descriptive|visually\s*impaired|vision\s*impaired|commentary|director'?s?\s*commentary|narration|narrator|karaoke|isolated\s*score|music\s*only)\b""",
        option = RegexOption.IGNORE_CASE
    )

    private val ENGLISH_LABEL_REGEX = Regex(
        pattern = """\b(english|eng)\b""",
        option = RegexOption.IGNORE_CASE
    )

    private val FOREIGN_LABEL_REGEX = Regex(
        pattern = """\b(spanish|espa[nñ]ol|esp|castellano|latino|french|fran[cç]ais|german|deutsch|russian|русский|italian|italiano|portuguese|portugu[eê]s|hindi|japanese|korean|chinese|mandarin|cantonese|polish|polski|turkish|t[uü]rk[cç]e|arabic|dutch|nederlands|swedish|svenska|norwegian|danish|finnish|czech|hungarian|greek|romanian|ukrainian|thai|vietnamese|indonesian|hebrew|farsi|persian)\b""",
        option = RegexOption.IGNORE_CASE
    )

    fun isEnglish(language: String?, label: String?): Boolean {
        val normLang = normalizeLang(language)
        if (normLang == "en" || normLang == "eng") return true
        val lbl = label?.trim().orEmpty()
        if (lbl.isNotEmpty() && ENGLISH_LABEL_REGEX.containsMatchIn(lbl)) {
            return true
        }
        return false
    }

    fun isUndetermined(language: String?): Boolean {
        val normLang = normalizeLang(language)
        return normLang.isEmpty() || normLang == "und" || normLang == "unknown" || normLang == "mul" || normLang == "zxx"
    }

    fun isClearlyForeign(language: String?, label: String?): Boolean {
        if (isEnglish(language, label)) return false
        val normLang = normalizeLang(language)
        if (normLang.isNotEmpty() && !isUndetermined(normLang)) {
            return true
        }
        val lbl = label?.trim().orEmpty()
        return lbl.isNotEmpty() && FOREIGN_LABEL_REGEX.containsMatchIn(lbl)
    }

    fun isNonMainOrSpecialTrack(roleFlags: Int, label: String?): Boolean {
        val nonMainRoles = C.ROLE_FLAG_DESCRIBES_VIDEO or
            C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND or
            C.ROLE_FLAG_COMMENTARY or
            C.ROLE_FLAG_DUB or
            C.ROLE_FLAG_SUPPLEMENTARY
        if ((roleFlags and nonMainRoles) != 0) return true
        val lbl = label?.trim().orEmpty()
        return lbl.isNotEmpty() && NON_MAIN_LABEL_REGEX.containsMatchIn(lbl)
    }

    fun friendlyCodecName(mimeType: String?, codecs: String? = null): String? {
        val mime = mimeType?.lowercase(Locale.US).orEmpty()
        val codecLower = codecs?.lowercase(Locale.US).orEmpty()
        return when {
            mime == MimeTypes.AUDIO_E_AC3_JOC || codecLower.contains("ec+3") -> "Dolby Atmos"
            mime == MimeTypes.AUDIO_E_AC3 || codecLower.startsWith("ec-3") -> "Dolby Digital+"
            mime == MimeTypes.AUDIO_AC3 || codecLower.startsWith("ac-3") -> "Dolby Digital"
            mime == MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
            mime == MimeTypes.AUDIO_DTS || mime == MimeTypes.AUDIO_DTS_EXPRESS || mime == MimeTypes.AUDIO_DTS_X -> "DTS"
            mime == MimeTypes.AUDIO_TRUEHD -> "TrueHD"
            mime == MimeTypes.AUDIO_AAC || codecLower.startsWith("mp4a") -> "AAC"
            mime == MimeTypes.AUDIO_OPUS -> "Opus"
            mime == MimeTypes.AUDIO_VORBIS -> "Vorbis"
            mime == MimeTypes.AUDIO_FLAC -> "FLAC"
            mime == MimeTypes.AUDIO_MPEG -> "MP3"
            mime == MimeTypes.AUDIO_MPEG_L2 -> "MP2"
            mime == MimeTypes.AUDIO_ALAC -> "ALAC"
            mime == MimeTypes.AUDIO_RAW -> "PCM"
            mime.startsWith("audio/") -> mime.removePrefix("audio/").uppercase(Locale.US)
            else -> null
        }
    }

    fun friendlyChannelLayout(channelCount: Int): String? {
        return when {
            channelCount <= 0 -> null
            channelCount == 1 -> "Mono"
            channelCount == 2 -> "Stereo"
            channelCount == 6 -> "5.1"
            channelCount == 8 -> "7.1"
            else -> "${channelCount}ch"
        }
    }

    fun friendlyLanguageName(language: String?): String {
        val raw = language?.trim().orEmpty()
        val norm = normalizeLang(raw)
        return when (norm) {
            "", "und", "unknown", "mul", "zxx" -> "Original"
            "en", "eng" -> "English"
            "es", "spa", "esp" -> "Spanish"
            "fr", "fra", "fre" -> "French"
            "de", "deu", "ger" -> "German"
            "it", "ita" -> "Italian"
            "pt", "por" -> "Portuguese"
            "ru", "rus" -> "Russian"
            "ja", "jpn" -> "Japanese"
            "ko", "kor" -> "Korean"
            "zh", "zho", "chi" -> "Chinese"
            "hi", "hin" -> "Hindi"
            "ar", "ara" -> "Arabic"
            "pl", "pol" -> "Polish"
            "tr", "tur" -> "Turkish"
            "nl", "nld", "dut" -> "Dutch"
            else -> {
                val display = runCatching {
                    Locale.forLanguageTag(raw).getDisplayLanguage(Locale.ENGLISH)
                }.getOrNull().orEmpty()
                if (display.isNotBlank() && !display.equals(raw, ignoreCase = true)) {
                    display
                } else {
                    raw.uppercase(Locale.US)
                }
            }
        }
    }

    fun formatTrackLabel(candidate: AudioTrackCandidate): String {
        val parts = mutableListOf<String>()
        val langName = friendlyLanguageName(candidate.language)
        val rawLabel = candidate.label?.trim().orEmpty()

        if (rawLabel.isNotBlank() && !rawLabel.equals(langName, ignoreCase = true) && !rawLabel.equals(candidate.language, ignoreCase = true)) {
            if (isEnglish(candidate.language, rawLabel) && !rawLabel.contains("english", ignoreCase = true)) {
                parts.add("$langName ($rawLabel)")
            } else {
                parts.add(rawLabel)
            }
        } else {
            parts.add(langName)
        }

        friendlyCodecName(candidate.mimeType, candidate.codecs)?.let { parts.add(it) }
        friendlyChannelLayout(candidate.channelCount)?.let { parts.add(it) }

        if ((candidate.roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO) != 0 &&
            !rawLabel.contains("description", ignoreCase = true)
        ) {
            parts.add("Audio Description")
        } else if ((candidate.roleFlags and C.ROLE_FLAG_COMMENTARY) != 0 &&
            !rawLabel.contains("commentary", ignoreCase = true)
        ) {
            parts.add("Commentary")
        } else if ((candidate.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0) {
            parts.add("Default")
        }

        if (!candidate.isSupported) {
            parts.add("Unsupported")
        }

        return parts.distinct().joinToString(" • ").ifBlank { "Audio Track ${candidate.trackIndex + 1}" }
    }

    /**
     * Scores all supported audio tracks and returns the best primary English / original track,
     * avoiding Audio Description, Commentary, Foreign dubs, and unsupported formats.
     */
    fun pickBestAudioTrack(candidates: List<AudioTrackCandidate>): AudioTrackCandidate? {
        val supported = candidates.filter { it.isSupported }
        if (supported.isEmpty()) return null

        return supported.maxWithOrNull(
            compareBy<AudioTrackCandidate> { scoreTrack(it) }
                .thenByDescending { it.groupIndex }
                .thenByDescending { it.trackIndex }
        )
    }

    fun scoreTrack(candidate: AudioTrackCandidate): Int {
        if (!candidate.isSupported) return Int.MIN_VALUE

        var score = 0
        val english = isEnglish(candidate.language, candidate.label)
        val undetermined = isUndetermined(candidate.language) && !isClearlyForeign(candidate.language, candidate.label)
        val foreign = isClearlyForeign(candidate.language, candidate.label)
        val nonMain = isNonMainOrSpecialTrack(candidate.roleFlags, candidate.label)

        score += when {
            english -> 4_000
            undetermined -> 1_200
            foreign -> -2_000
            else -> 0
        }

        if (nonMain) {
            score -= 3_500
        } else {
            if ((candidate.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0) {
                score += 900
            }
            if ((candidate.roleFlags and C.ROLE_FLAG_MAIN) != 0) {
                score += 500
            }
        }

        // Mild codec preference: prefer widely compatible standard codecs over exotic/heavy formats
        val mime = candidate.mimeType?.lowercase(Locale.US).orEmpty()
        score += when (mime) {
            MimeTypes.AUDIO_AAC,
            MimeTypes.AUDIO_AC3,
            MimeTypes.AUDIO_E_AC3,
            MimeTypes.AUDIO_E_AC3_JOC,
            MimeTypes.AUDIO_OPUS,
            MimeTypes.AUDIO_VORBIS,
            MimeTypes.AUDIO_MPEG -> 300
            MimeTypes.AUDIO_DTS,
            MimeTypes.AUDIO_DTS_HD,
            MimeTypes.AUDIO_FLAC,
            MimeTypes.AUDIO_RAW -> 220
            MimeTypes.AUDIO_TRUEHD -> 160
            else -> 100
        }

        // Mild channel layout preference: 5.1 primary broadcast/VOD slightly ahead of stereo/7.1
        score += when (candidate.channelCount) {
            6 -> 210
            2 -> 180
            8 -> 140
            1 -> 40
            else -> 0
        }

        return score
    }

    private fun normalizeLang(language: String?): String {
        val clean = language?.trim()?.lowercase(Locale.US).orEmpty()
        if (clean.isEmpty()) return ""
        return clean.substringBefore('-').substringBefore('_')
    }
}
