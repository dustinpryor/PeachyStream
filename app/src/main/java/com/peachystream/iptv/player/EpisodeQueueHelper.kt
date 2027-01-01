package com.peachystream.iptv.player

import com.peachystream.iptv.data.local.SeriesEpisodeEntity

/**
 * Resolves the next playable episode in proper season/episode order for automatic
 * continuous playback when an episode finishes or when the user skips end credits.
 */
object EpisodeQueueHelper {

    fun sortPlayableOrder(episodes: List<SeriesEpisodeEntity>): List<SeriesEpisodeEntity> {
        return episodes.sortedWith(
            compareBy<SeriesEpisodeEntity> { if (it.seasonNumber <= 0) Int.MAX_VALUE else it.seasonNumber }
                .thenBy { it.episodeNumber }
                .thenBy { it.id }
        )
    }

    /**
     * Returns the next episode after the current one, supporting cross-season transitions
     * (e.g., S01E10 -> S02E01) while avoiding accidentally jumping from a regular season
     * finale into Season 0 ("Specials").
     */
    fun findNextEpisode(
        episodes: List<SeriesEpisodeEntity>,
        currentEpisodeId: Long,
        currentSeason: Int = 0,
        currentEpisodeNumber: Int = 0
    ): SeriesEpisodeEntity? {
        if (episodes.isEmpty()) return null
        val ordered = sortPlayableOrder(episodes)
        val currentIdx = ordered.indexOfFirst { it.id == currentEpisodeId }
            .takeIf { it >= 0 }
            ?: ordered.indexOfFirst {
                it.seasonNumber == currentSeason && it.episodeNumber == currentEpisodeNumber
            }
        if (currentIdx < 0 || currentIdx + 1 >= ordered.size) return null

        val current = ordered[currentIdx]
        val next = ordered[currentIdx + 1]
        // Do not auto-jump from a regular season into Season 0 (Specials)
        if (current.seasonNumber > 0 && next.seasonNumber <= 0) {
            return null
        }
        return next
    }
}
