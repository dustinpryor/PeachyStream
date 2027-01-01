package com.peachystream.iptv

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import com.peachystream.iptv.player.AudioTrackCandidate
import com.peachystream.iptv.player.AudioTrackSelectorHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AudioTrackSelectorHelperTest {

    @Test
    fun prefersMainEnglishDolbyOverEnglishAudioDescriptionAac() {
        val tracks = listOf(
            AudioTrackCandidate(
                groupIndex = 0,
                trackIndex = 0,
                language = "eng",
                label = "English",
                mimeType = MimeTypes.AUDIO_E_AC3,
                channelCount = 6,
                selectionFlags = C.SELECTION_FLAG_DEFAULT,
                isSupported = true
            ),
            AudioTrackCandidate(
                groupIndex = 1,
                trackIndex = 0,
                language = "en",
                label = "English (Audio Description)",
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                roleFlags = C.ROLE_FLAG_DESCRIBES_VIDEO,
                isSupported = true,
                isSelected = true
            )
        )

        val best = AudioTrackSelectorHelper.pickBestAudioTrack(tracks)
        assertNotNull(best)
        assertEquals(0, best!!.groupIndex)
    }

    @Test
    fun prefersEnglishTrackOverForeignDefaultTrack() {
        val tracks = listOf(
            AudioTrackCandidate(
                groupIndex = 0,
                trackIndex = 0,
                language = "rus",
                label = "Russian",
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                selectionFlags = C.SELECTION_FLAG_DEFAULT,
                isSupported = true,
                isSelected = true
            ),
            AudioTrackCandidate(
                groupIndex = 1,
                trackIndex = 0,
                language = "en-US",
                label = "English 5.1",
                mimeType = MimeTypes.AUDIO_AC3,
                channelCount = 6,
                isSupported = true
            )
        )

        val best = AudioTrackSelectorHelper.pickBestAudioTrack(tracks)
        assertNotNull(best)
        assertEquals(1, best!!.groupIndex)
    }

    @Test
    fun avoidsCommentaryAndUnlabeledAudioDescriptionTracks() {
        val tracks = listOf(
            AudioTrackCandidate(
                groupIndex = 0,
                trackIndex = 0,
                language = "en",
                label = "Director's Commentary",
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                isSupported = true
            ),
            AudioTrackCandidate(
                groupIndex = 1,
                trackIndex = 0,
                language = "en",
                label = "English - AD",
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                isSupported = true
            ),
            AudioTrackCandidate(
                groupIndex = 2,
                trackIndex = 0,
                language = "en",
                label = "English Main",
                mimeType = MimeTypes.AUDIO_DTS,
                channelCount = 6,
                isSupported = true
            )
        )

        val best = AudioTrackSelectorHelper.pickBestAudioTrack(tracks)
        assertNotNull(best)
        assertEquals(2, best!!.groupIndex)
    }

    @Test
    fun skipsUnsupportedTracksAndPicksBestSupportedEnglishTrack() {
        val tracks = listOf(
            AudioTrackCandidate(
                groupIndex = 0,
                trackIndex = 0,
                language = "eng",
                label = "English Atmos",
                mimeType = MimeTypes.AUDIO_TRUEHD,
                channelCount = 8,
                selectionFlags = C.SELECTION_FLAG_DEFAULT,
                isSupported = false
            ),
            AudioTrackCandidate(
                groupIndex = 1,
                trackIndex = 0,
                language = "eng",
                label = "English",
                mimeType = MimeTypes.AUDIO_AC3,
                channelCount = 6,
                isSupported = true
            ),
            AudioTrackCandidate(
                groupIndex = 2,
                trackIndex = 0,
                language = "spa",
                label = "Spanish",
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                isSupported = true
            )
        )

        val best = AudioTrackSelectorHelper.pickBestAudioTrack(tracks)
        assertNotNull(best)
        assertEquals(1, best!!.groupIndex)
    }

    @Test
    fun tieBreakerPrefersFirstStreamTrackOrder() {
        val tracks = listOf(
            AudioTrackCandidate(
                groupIndex = 0,
                trackIndex = 0,
                language = "en",
                label = null,
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                isSupported = true
            ),
            AudioTrackCandidate(
                groupIndex = 1,
                trackIndex = 0,
                language = "en",
                label = null,
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                isSupported = true
            )
        )

        val best = AudioTrackSelectorHelper.pickBestAudioTrack(tracks)
        assertNotNull(best)
        assertEquals(0, best!!.groupIndex)
        assertNull(AudioTrackSelectorHelper.pickBestAudioTrack(emptyList()))
    }

    @Test
    fun formatsReadableCodecChannelAndBadgeLabels() {
        val dolbyTrack = AudioTrackCandidate(
            groupIndex = 0,
            trackIndex = 0,
            language = "eng",
            label = null,
            mimeType = MimeTypes.AUDIO_E_AC3,
            channelCount = 6,
            selectionFlags = C.SELECTION_FLAG_DEFAULT,
            isSupported = true
        )
        assertEquals(
            "English • Dolby Digital+ • 5.1 • Default",
            AudioTrackSelectorHelper.formatTrackLabel(dolbyTrack)
        )

        val adTrack = AudioTrackCandidate(
            groupIndex = 1,
            trackIndex = 0,
            language = "en",
            label = null,
            mimeType = MimeTypes.AUDIO_AAC,
            channelCount = 2,
            roleFlags = C.ROLE_FLAG_DESCRIBES_VIDEO,
            isSupported = true
        )
        assertEquals(
            "English • AAC • Stereo • Audio Description",
            AudioTrackSelectorHelper.formatTrackLabel(adTrack)
        )
    }

    @Test
    fun prefersEnglishPrimaryOverSpanishSapOnLiveBroadcast() {
        val liveTracks = listOf(
            AudioTrackCandidate(
                groupIndex = 0,
                trackIndex = 0,
                language = "esp",
                label = "SAP",
                mimeType = MimeTypes.AUDIO_AAC,
                channelCount = 2,
                isSupported = true,
                isSelected = true
            ),
            AudioTrackCandidate(
                groupIndex = 1,
                trackIndex = 0,
                language = "eng",
                label = null,
                mimeType = MimeTypes.AUDIO_AC3,
                channelCount = 6,
                isSupported = true
            )
        )

        val best = AudioTrackSelectorHelper.pickBestAudioTrack(liveTracks)
        assertNotNull(best)
        assertEquals(1, best!!.groupIndex)
        assertEquals("Spanish", AudioTrackSelectorHelper.friendlyLanguageName("esp"))
    }
}
