package com.peachystream.iptv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
data class BuiltPeachyPlayer(
    val player: ExoPlayer,
    val hlsMediaSourceFactory: HlsMediaSource.Factory
)

@OptIn(UnstableApi::class)
object PeachyPlayerBuilder {

    fun build(
        appContext: Context,
        okHttpClient: OkHttpClient,
        isLiveContent: Boolean,
        userAgent: String?,
        referrer: String?
    ): BuiltPeachyPlayer {
        val safeContext = appContext.applicationContext
        val headers = buildMap {
            if (!referrer.isNullOrBlank()) put("Referer", referrer)
        }
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(userAgent?.takeIf { it.isNotBlank() } ?: "PeachyStream/1.0 (Android; IPTV)")
            .setDefaultRequestProperties(headers)

        // Discover all embedded MPEG-TS / HLS audio PIDs (AC-3, E-AC-3, DTS, HDMV, English + SAP)
        // even when IPTV HLS playlists omit alternate audio tracks in the manifest.
        val tsExtractorFlags = DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS or
            DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
        val extractorsFactory = DefaultExtractorsFactory()
            .setTsExtractorFlags(tsExtractorFlags)
            .setConstantBitrateSeekingEnabled(true)
        val hlsMediaSourceFactory = HlsMediaSource.Factory(dataSourceFactory)
            .setExtractorFactory(DefaultHlsExtractorFactory(tsExtractorFlags, true))
            .setAllowChunklessPreparation(false)

        // Enable bundled FFmpeg software audio decoding (AC-3, E-AC-3, Atmos/JOC, DTS, TrueHD, MP2, etc.)
        // while keeping native hardware video decoding untouched and falling back cleanly on codec errors.
        val renderersFactory = DefaultRenderersFactory(safeContext)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val trackSelector = DefaultTrackSelector(safeContext).apply {
            parameters = buildUponParameters()
                .setPreferredAudioLanguages("en", "eng")
                .setPreferredAudioRoleFlags(C.ROLE_FLAG_MAIN)
                .setExceedAudioConstraintsIfNecessary(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(if (isLiveContent) C.AUDIO_CONTENT_TYPE_SPEECH else C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val player = ExoPlayer.Builder(safeContext, renderersFactory)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
            .build()

        return BuiltPeachyPlayer(
            player = player,
            hlsMediaSourceFactory = hlsMediaSourceFactory
        )
    }

    fun disableSubtitles(player: ExoPlayer) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun prepareMedia(
        player: ExoPlayer,
        hlsFactory: HlsMediaSource.Factory?,
        url: String,
        startPositionMs: Long = 0L
    ) {
        if (url.isBlank()) return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .build()
        val mediaItem = MediaItem.fromUri(url)
        if (hlsFactory != null && url.contains(".m3u8", ignoreCase = true)) {
            player.setMediaSource(hlsFactory.createMediaSource(mediaItem))
        } else {
            player.setMediaItem(mediaItem)
        }
        if (startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    /**
     * Automatically ensures the best supported primary English / default audio track is active.
     * Re-evaluates whenever the discovered audio track set changes (e.g. late-arriving AC-3 English
     * PIDs in live MPEG-TS / HLS broadcasts). Returns the latest evaluated track signature.
     */
    fun autoSelectPreferredEnglishAudio(
        player: ExoPlayer,
        tracks: Tracks,
        lastSignature: String
    ): String {
        val audioCandidates = mutableListOf<Pair<AudioTrackCandidate, Tracks.Group>>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val candidate = AudioTrackCandidate(
                        groupIndex = groupIdx,
                        trackIndex = i,
                        language = fmt.language,
                        label = fmt.label,
                        mimeType = fmt.sampleMimeType,
                        codecs = fmt.codecs,
                        channelCount = fmt.channelCount,
                        bitrate = fmt.bitrate,
                        roleFlags = fmt.roleFlags,
                        selectionFlags = fmt.selectionFlags,
                        isSupported = group.isTrackSupported(i),
                        isSelected = group.isTrackSelected(i)
                    )
                    audioCandidates.add(candidate to group)
                }
            }
        }
        if (audioCandidates.isEmpty()) return lastSignature
        val signature = audioCandidates.joinToString("|") { (c, _) ->
            "${c.groupIndex}:${c.trackIndex}:${c.language}:${c.label}:${c.mimeType}:${c.channelCount}:${c.isSupported}"
        }
        if (signature != lastSignature) {
            val best = AudioTrackSelectorHelper.pickBestAudioTrack(audioCandidates.map { it.first })
            if (best != null && !best.isSelected) {
                val targetGroup = audioCandidates.firstOrNull {
                    it.first.groupIndex == best.groupIndex && it.first.trackIndex == best.trackIndex
                }?.second
                if (targetGroup != null) {
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setOverrideForType(
                            TrackSelectionOverride(
                                targetGroup.mediaTrackGroup,
                                listOf(best.trackIndex)
                            )
                        )
                        .build()
                }
            }
        }
        return signature
    }
}
