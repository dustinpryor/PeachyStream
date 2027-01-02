package com.peachystream.iptv.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM playlist_profiles ORDER BY isActive DESC, id ASC")
    fun observeAllProfiles(): Flow<List<PlaylistProfileEntity>>

    @Query("SELECT * FROM playlist_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<PlaylistProfileEntity?>

    @Query("SELECT * FROM playlist_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveProfile(): PlaylistProfileEntity?

    @Query("SELECT * FROM playlist_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getById(profileId: Long): PlaylistProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: PlaylistProfileEntity): Long

    @Update
    suspend fun update(profile: PlaylistProfileEntity)

    @Query("UPDATE playlist_profiles SET isActive = CASE WHEN id = :profileId THEN 1 ELSE 0 END")
    suspend fun setActiveProfile(profileId: Long)

    @Query("UPDATE playlist_profiles SET isActive = 0")
    suspend fun clearActiveProfile()

    @Query("SELECT * FROM playlist_profiles ORDER BY id ASC LIMIT 1")
    suspend fun getFirstProfile(): PlaylistProfileEntity?

    @Query("SELECT * FROM playlist_profiles ORDER BY id ASC")
    suspend fun getAllSnapshot(): List<PlaylistProfileEntity>

    @Query("DELETE FROM playlist_profiles WHERE id = :profileId")
    suspend fun deleteById(profileId: Long)

    @Query("SELECT COUNT(*) FROM playlist_profiles")
    suspend fun countProfiles(): Int
}

@Dao
interface ChannelDao {
    @Query(
        """
        SELECT DISTINCT groupTitle FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
        ORDER BY groupTitle ASC
        """
    )
    fun observeAllCategories(profileId: Long, hideAdult: Boolean): Flow<List<String>>

    @Query(
        """
        SELECT DISTINCT groupTitle FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        ORDER BY groupTitle ASC
        """
    )
    fun observeVisibleCategories(profileId: Long, hideAdult: Boolean): Flow<List<String>>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND (
            (:category = 'Favorites' AND isFavorite = 1)
            OR (:category = 'Recently Watched' AND lastWatchedAt > 0)
            OR (:category = 'Catch-Up' AND catchupDays > 0)
            OR (:category = 'All' AND (:favoritesOnly = 0 OR isFavorite = 1))
            OR (:category NOT IN ('Favorites', 'Recently Watched', 'Catch-Up', 'All')
                AND groupTitle = :category
                AND (:favoritesOnly = 0 OR isFavorite = 1))
          )
          AND (:query = '' OR name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%')
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        ORDER BY
          CASE WHEN :category = 'Favorites' AND favoriteOrder > 0 THEN 0 ELSE 1 END ASC,
          CASE WHEN :category = 'Favorites' THEN favoriteOrder ELSE 0 END ASC,
          CASE WHEN :category = 'Recently Watched' THEN lastWatchedAt ELSE 0 END DESC,
          CASE WHEN :sortOrder = 'FAVORITES_FIRST' THEN isFavorite ELSE 0 END DESC,
          CASE WHEN :sortOrder = 'RECENTLY_WATCHED' THEN lastWatchedAt ELSE 0 END DESC,
          CASE WHEN :sortOrder = 'NAME_ASC' THEN LOWER(name) ELSE '' END ASC,
          CASE WHEN :sortOrder = 'NAME_DESC' THEN LOWER(name) ELSE '' END DESC,
          channelNumber ASC,
          LOWER(name) ASC
        LIMIT :limit
        """
    )
    fun observeChannelsFiltered(
        profileId: Long,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean,
        sortOrder: String = "CHANNEL_NUMBER",
        limit: Int
    ): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND (
            (:category = 'Favorites' AND isFavorite = 1)
            OR (:category = 'Recently Watched' AND lastWatchedAt > 0)
            OR (:category = 'Catch-Up' AND catchupDays > 0)
            OR (:category = 'All' AND (:favoritesOnly = 0 OR isFavorite = 1))
            OR (:category NOT IN ('Favorites', 'Recently Watched', 'Catch-Up', 'All')
                AND groupTitle = :category
                AND (:favoritesOnly = 0 OR isFavorite = 1))
          )
          AND (:query = '' OR name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%')
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        """
    )
    fun countChannelsFiltered(
        profileId: Long,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean
    ): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM channels
        WHERE profileId = :profileId
          AND catchupDays > 0
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        """
    )
    fun observeCatchupChannelCount(profileId: Long, hideAdult: Boolean): Flow<Int>

    @Query("SELECT COALESCE(MAX(catchupDays), 0) FROM channels WHERE profileId = :profileId")
    suspend fun getMaxCatchupDays(profileId: Long): Int

    /**
     * Single-pass fast SQL query for Sports Hub matching across all non-hidden channels.
     * Orders USA/Local/Sports/Network/RSN/PPV channels first so even 25k+ channel playlists
     * return all relevant US & local feeds in ONE ~50ms SQLite scan instead of 160 LIKE scans.
     */
    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        ORDER BY
          CASE
            WHEN isFavorite = 1 THEN 0
            WHEN (groupTitle LIKE 'US%' OR groupTitle LIKE 'USA%' OR groupTitle LIKE '%| US%' OR name LIKE 'US%' OR name LIKE 'USA%' OR tvgId LIKE '%.us')
                 AND (groupTitle LIKE '%sport%' OR groupTitle LIKE '%rsn%' OR groupTitle LIKE '%regional%'
                      OR groupTitle LIKE '%nba%' OR groupTitle LIKE '%nfl%' OR groupTitle LIKE '%nhl%'
                      OR groupTitle LIKE '%mlb%' OR groupTitle LIKE '%ppv%' OR groupTitle LIKE '%espn%'
                      OR name LIKE '%espn%' OR name LIKE '%tnt%' OR name LIKE '%tbs%' OR name LIKE '%trutv%'
                      OR name LIKE '%fs1%' OR name LIKE '%fs2%' OR name LIKE '%cbssn%' OR name LIKE '%nesn%'
                      OR name LIKE '%msg%' OR name LIKE '%yes%' OR name LIKE '%sny%' OR name LIKE '%masn%'
                      OR name LIKE '%bally%' OR name LIKE '%fanduel%' OR name LIKE '%monumental%' OR name LIKE '%spectrum%'
                      OR name LIKE '%marquee%' OR name LIKE '%altitude%' OR name LIKE '%space city%' OR name LIKE '%root sport%'
                      OR name LIKE '%chsn%' OR name LIKE '%nbc sport%' OR name LIKE '%nbcs%' OR name LIKE '%peacock%'
                      OR name LIKE '%prime%' OR name LIKE '%victory%' OR name LIKE '%scripps%'
                      OR name LIKE '%nba%' OR name LIKE '%nfl%' OR name LIKE '%nhl%' OR name LIKE '%mlb%' OR name LIKE '%ufc%')
                 THEN 1
            WHEN groupTitle LIKE '%sport%' OR groupTitle LIKE '%rsn%' OR groupTitle LIKE '%regional%'
                 OR groupTitle LIKE '%nba%' OR groupTitle LIKE '%nfl%' OR groupTitle LIKE '%nhl%'
                 OR groupTitle LIKE '%mlb%' OR groupTitle LIKE '%ppv%' OR groupTitle LIKE '%espn%'
                 OR groupTitle LIKE '%soccer%' OR groupTitle LIKE '%football%'
                 OR name LIKE '%espn%' OR name LIKE '%tnt%' OR name LIKE '%fs1%' OR name LIKE '%nesn%'
                 OR name LIKE '%msg%' OR name LIKE '%yes%' OR name LIKE '%sny%' OR name LIKE '%masn%'
                 OR name LIKE '%fanduel%' OR name LIKE '%bally%' OR name LIKE '%monumental%' OR name LIKE '%spectrum%'
                 OR name LIKE '%marquee%' OR name LIKE '%altitude%' OR name LIKE '%space city%' OR name LIKE '%chsn%'
                 OR name LIKE '%nbc sport%' OR name LIKE '%peacock%' OR name LIKE '%prime%'
                 OR name LIKE '%sky sport%' OR name LIKE '%bein%' OR name LIKE '%dazn%' OR name LIKE '%tsn%'
                 OR name LIKE '%sportsnet%'
                 THEN 2
            WHEN groupTitle LIKE '%local%' OR name LIKE '%cbs%' OR name LIKE '%fox%' OR name LIKE '%nbc%' OR name LIKE '%abc%' THEN 3
            WHEN groupTitle LIKE 'US%' OR groupTitle LIKE 'USA%' OR name LIKE 'US%' OR name LIKE 'USA%' OR tvgId LIKE '%.us' THEN 4
            ELSE 5
          END ASC,
          channelNumber ASC
        LIMIT :limit
        """
    )
    suspend fun getVisibleChannelsForSportsMatching(
        profileId: Long,
        hideAdult: Boolean,
        limit: Int = 6000
    ): List<ChannelEntity>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
          AND (name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%')
        ORDER BY
          CASE WHEN LOWER(name) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END,
          isFavorite DESC,
          channelNumber ASC
        LIMIT :limit
        """
    )
    suspend fun searchChannelsSnapshot(
        profileId: Long,
        query: String,
        hideAdult: Boolean,
        limit: Int = 50
    ): List<ChannelEntity>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND tvgId IN (:tvgIds)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        ORDER BY isFavorite DESC, channelNumber ASC
        LIMIT :limit
        """
    )
    suspend fun getChannelsByTvgIdsSnapshot(
        profileId: Long,
        tvgIds: List<String>,
        hideAdult: Boolean,
        limit: Int = 40
    ): List<ChannelEntity>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND groupTitle = :groupTitle
        ORDER BY channelNumber ASC, name ASC
        LIMIT :limit
        """
    )
    suspend fun getChannelsForGroupSnapshot(
        profileId: Long,
        groupTitle: String,
        limit: Int = 300
    ): List<ChannelEntity>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        ORDER BY channelNumber ASC, name ASC
        LIMIT :limit
        """
    )
    suspend fun getChannelsPageSnapshot(profileId: Long, limit: Int = 300): List<ChannelEntity>

    @Query("SELECT DISTINCT tvgId FROM channels WHERE profileId = :profileId AND tvgId != ''")
    suspend fun getDistinctTvgIds(profileId: Long): List<String>

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    suspend fun getChannelById(channelId: Long): ChannelEntity?

    @Query("SELECT streamUrl FROM channels WHERE profileId = :profileId AND isFavorite = 1")
    suspend fun getFavoriteStreamUrls(profileId: Long): List<String>

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND (isFavorite = 1 OR lastWatchedAt > 0)")
    suspend fun getUserActivitySnapshot(profileId: Long): List<ChannelEntity>

    @Query(
        """
        UPDATE channels
        SET isFavorite = CASE WHEN :isFavorite = 1 THEN 1 ELSE isFavorite END,
            favoriteOrder = CASE WHEN :favoriteOrder > 0 THEN :favoriteOrder ELSE favoriteOrder END,
            lastWatchedAt = CASE WHEN :lastWatchedAt > lastWatchedAt THEN :lastWatchedAt ELSE lastWatchedAt END
        WHERE profileId = :profileId AND streamUrl = :streamUrl
        """
    )
    suspend fun restoreUserActivityByStreamUrl(
        profileId: Long,
        streamUrl: String,
        isFavorite: Boolean,
        lastWatchedAt: Long,
        favoriteOrder: Int = 0
    ): Int

    @Query(
        """
        UPDATE channels
        SET isFavorite = CASE WHEN :isFavorite = 1 THEN 1 ELSE isFavorite END,
            favoriteOrder = CASE WHEN :favoriteOrder > 0 THEN :favoriteOrder ELSE favoriteOrder END,
            lastWatchedAt = CASE WHEN :lastWatchedAt > lastWatchedAt THEN :lastWatchedAt ELSE lastWatchedAt END
        WHERE profileId = :profileId AND LOWER(name) = LOWER(:name)
        """
    )
    suspend fun restoreUserActivityByName(
        profileId: Long,
        name: String,
        isFavorite: Boolean,
        lastWatchedAt: Long,
        favoriteOrder: Int = 0
    ): Int

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND streamUrl = :streamUrl LIMIT 1")
    suspend fun getByStreamUrl(profileId: Long, streamUrl: String): ChannelEntity?

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(profileId: Long, name: String): ChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: Long, isFavorite: Boolean)

    @Query("UPDATE channels SET isFavorite = :isFavorite, favoriteOrder = :favoriteOrder WHERE id = :channelId")
    suspend fun setFavoriteWithOrder(channelId: Long, isFavorite: Boolean, favoriteOrder: Int)

    @Query("UPDATE channels SET favoriteOrder = :favoriteOrder WHERE id = :channelId")
    suspend fun updateFavoriteOrder(channelId: Long, favoriteOrder: Int)

    @Query("UPDATE channels SET favoriteOrder = :favoriteOrder WHERE profileId = :profileId AND streamUrl = :streamUrl")
    suspend fun updateFavoriteOrderByStreamUrl(profileId: Long, streamUrl: String, favoriteOrder: Int)

    @Query("SELECT COALESCE(MAX(favoriteOrder), 0) FROM channels WHERE profileId = :profileId AND isFavorite = 1")
    suspend fun getMaxFavoriteOrder(profileId: Long): Int

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND isFavorite = 1
          AND (:hideAdult = 0 OR isAdult = 0)
        ORDER BY
          CASE WHEN favoriteOrder > 0 THEN 0 ELSE 1 END ASC,
          favoriteOrder ASC,
          channelNumber ASC,
          LOWER(name) ASC
        """
    )
    suspend fun getFavoriteChannelsOrdered(profileId: Long, hideAdult: Boolean): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND lastWatchedAt > 0 ORDER BY lastWatchedAt DESC LIMIT :limit")
    suspend fun getRecentlyWatchedSnapshot(profileId: Long, limit: Int = 100): List<ChannelEntity>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND lastWatchedAt > 0
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = channels.profileId
              AND hc.scope = 'LIVE'
              AND hc.categoryName = channels.groupTitle
          )
        ORDER BY lastWatchedAt DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyWatchedChannels(
        profileId: Long,
        hideAdult: Boolean,
        limit: Int = 10
    ): Flow<List<ChannelEntity>>

    @Query("UPDATE channels SET lastWatchedAt = :timestampMs WHERE profileId = :profileId AND streamUrl = :streamUrl")
    suspend fun updateLastWatchedByStreamUrl(profileId: Long, streamUrl: String, timestampMs: Long)

    @Query("UPDATE channels SET lastWatchedAt = :timestampMs WHERE id = :channelId")
    suspend fun markWatched(channelId: Long, timestampMs: Long)

    @Query("UPDATE channels SET profileId = :targetProfileId WHERE profileId = :stagingProfileId")
    suspend fun promoteStagedForProfile(stagingProfileId: Long, targetProfileId: Long)

    @Query("DELETE FROM channels WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface EpgDao {
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND LOWER(channelTvgId) = LOWER(:tvgId)
          AND endTimeMs >= :windowStartMs
          AND startTimeMs <= :windowEndMs
        ORDER BY startTimeMs DESC
        LIMIT :limit
        """
    )
    suspend fun getCatchupProgramsForTvgId(
        profileId: Long,
        tvgId: String,
        windowStartMs: Long,
        windowEndMs: Long,
        limit: Int = 500
    ): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND channelTvgId IN (:tvgIds)
          AND endTimeMs >= :windowStartMs
          AND startTimeMs <= :windowEndMs
        ORDER BY startTimeMs ASC
        """
    )
    suspend fun getProgramsForTvgIds(
        profileId: Long,
        tvgIds: List<String>,
        windowStartMs: Long,
        windowEndMs: Long
    ): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND endTimeMs >= :windowStartMs
          AND startTimeMs <= :windowEndMs
        ORDER BY startTimeMs ASC
        LIMIT :limit
        """
    )
    suspend fun getProgramsInWindowSnapshot(
        profileId: Long,
        windowStartMs: Long,
        windowEndMs: Long,
        limit: Int = 8000
    ): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND endTimeMs >= :windowStartMs
          AND startTimeMs <= :windowEndMs
        ORDER BY startTimeMs ASC
        LIMIT 2000
        """
    )
    fun observeProgramsInWindowCapped(
        profileId: Long,
        windowStartMs: Long,
        windowEndMs: Long
    ): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND startTimeMs <= :nowMs
          AND endTimeMs >= :nowMs
          AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%')
        ORDER BY startTimeMs ASC
        LIMIT :limit
        """
    )
    suspend fun searchCurrentProgramsSnapshot(
        profileId: Long,
        query: String,
        nowMs: Long,
        limit: Int = 50
    ): List<EpgProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface VodDao {
    @Query(
        """
        SELECT DISTINCT categoryName FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND (:hideAdult = 0 OR isAdult = 0)
        ORDER BY categoryName ASC
        """
    )
    fun observeAllCategories(profileId: Long, vodType: String, hideAdult: Boolean): Flow<List<String>>

    @Query(
        """
        SELECT DISTINCT categoryName FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
        ORDER BY categoryName ASC
        """
    )
    fun observeVisibleCategories(profileId: Long, vodType: String, hideAdult: Boolean): Flow<List<String>>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND (:hideAdult = 0 OR isAdult = 0)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:category = 'All' OR categoryName = :category)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR genre LIKE '%' || :query || '%')
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
        ORDER BY
          CASE WHEN :sortOrder = 'FAVORITES_FIRST' THEN isFavorite ELSE 0 END DESC,
          CASE WHEN :sortOrder = 'RECENTLY_ADDED' THEN id ELSE 0 END DESC,
          CASE WHEN :sortOrder = 'RELEASE_NEWEST' THEN CASE WHEN releaseYear != '' THEN releaseYear ELSE '0000' END ELSE '' END DESC,
          CASE WHEN :sortOrder = 'RELEASE_OLDEST' THEN CASE WHEN releaseYear != '' THEN releaseYear ELSE '9999' END ELSE '' END ASC,
          CASE WHEN :sortOrder = 'RATING_DESC' THEN CAST(rating AS REAL) ELSE 0.0 END DESC,
          CASE WHEN :sortOrder = 'NAME_DESC' THEN LOWER(name) ELSE '' END DESC,
          LOWER(name) ASC
        LIMIT :limit
        """
    )
    fun observeVodFiltered(
        profileId: Long,
        vodType: String,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean,
        sortOrder: String = "NAME_ASC",
        limit: Int
    ): Flow<List<VodItemEntity>>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND (:hideAdult = 0 OR isAdult = 0)
          AND (
            name LIKE '%' || :query || '%'
            OR genre LIKE '%' || :query || '%'
            OR categoryName LIKE '%' || :query || '%'
          )
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
        ORDER BY
          CASE WHEN LOWER(name) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END,
          isFavorite DESC,
          name ASC
        LIMIT :limit
        """
    )
    suspend fun searchVodSnapshot(
        profileId: Long,
        vodType: String,
        query: String,
        hideAdult: Boolean,
        limit: Int = 30
    ): List<VodItemEntity>

    @Query(
        """
        SELECT COUNT(*) FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND (:hideAdult = 0 OR isAdult = 0)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:category = 'All' OR categoryName = :category)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR genre LIKE '%' || :query || '%')
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
        """
    )
    fun countVodFiltered(
        profileId: Long,
        vodType: String,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean
    ): Flow<Int>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND lastWatchedAt > 0
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
        ORDER BY lastWatchedAt DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyWatched(
        profileId: Long,
        vodType: String,
        hideAdult: Boolean,
        limit: Int = 15
    ): Flow<List<VodItemEntity>>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND isFavorite = 1
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
        ORDER BY favoritedAt DESC, id DESC
        LIMIT :limit
        """
    )
    fun observeRecentFavorites(
        profileId: Long,
        vodType: String,
        hideAdult: Boolean,
        limit: Int = 10
    ): Flow<List<VodItemEntity>>

    @Query("SELECT * FROM vod_items WHERE id = :vodId LIMIT 1")
    suspend fun getVodById(vodId: Long): VodItemEntity?

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND name LIKE '%' || :keyword || '%' COLLATE NOCASE
          AND (:hideAdult = 0 OR isAdult = 0)
        LIMIT 80
        """
    )
    suspend fun findCandidateVariants(
        profileId: Long,
        vodType: String,
        keyword: String,
        hideAdult: Boolean
    ): List<VodItemEntity>

    @Query("SELECT streamUrl FROM vod_items WHERE profileId = :profileId AND isFavorite = 1")
    suspend fun getFavoriteStreamUrls(profileId: Long): List<String>

    @Query("SELECT * FROM vod_items WHERE profileId = :profileId AND (lastWatchedAt > 0 OR favoritedAt > 0)")
    suspend fun getUserActivitySnapshot(profileId: Long): List<VodItemEntity>

    @Query(
        """
        UPDATE vod_items
        SET isFavorite = :isFavorite,
            lastWatchedAt = :lastWatchedAt,
            resumePositionMs = :resumePositionMs,
            durationMs = :durationMs,
            favoritedAt = :favoritedAt
        WHERE profileId = :profileId AND streamUrl = :streamUrl
        """
    )
    suspend fun restoreUserActivityByStreamUrl(
        profileId: Long,
        streamUrl: String,
        isFavorite: Boolean,
        lastWatchedAt: Long,
        resumePositionMs: Long,
        durationMs: Long,
        favoritedAt: Long
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<VodItemEntity>): List<Long>

    @Query("UPDATE vod_items SET isFavorite = :isFavorite, favoritedAt = :favoritedAt WHERE id = :vodId")
    suspend fun setFavorite(vodId: Long, isFavorite: Boolean, favoritedAt: Long)

    @Query("UPDATE vod_items SET lastWatchedAt = :timestampMs WHERE id = :vodId")
    suspend fun markWatched(vodId: Long, timestampMs: Long)

    @Query(
        """
        UPDATE vod_items
        SET resumePositionMs = :positionMs,
            durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END,
            lastWatchedAt = :timestampMs
        WHERE id = :vodId
        """
    )
    suspend fun updatePlaybackProgress(
        vodId: Long,
        positionMs: Long,
        durationMs: Long,
        timestampMs: Long
    )

    @Query("SELECT COUNT(*) FROM vod_items WHERE profileId = :profileId AND vodType = :vodType")
    suspend fun countByType(profileId: Long, vodType: String): Int

    @Query("SELECT streamUrl FROM vod_items WHERE profileId = :profileId AND vodType = :vodType AND isFavorite = 1")
    suspend fun getFavoriteStreamUrlsByType(profileId: Long, vodType: String): List<String>

    @Query("UPDATE vod_items SET profileId = :targetProfileId WHERE profileId = :stagingProfileId")
    suspend fun promoteStagedForProfile(stagingProfileId: Long, targetProfileId: Long)

    @Query("UPDATE vod_items SET profileId = :targetProfileId WHERE profileId = :stagingProfileId AND vodType = :vodType")
    suspend fun promoteStagedForProfileByType(stagingProfileId: Long, targetProfileId: Long, vodType: String)

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND id != :excludeId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
          AND (categoryName = :categoryName OR vodType = :vodType)
        ORDER BY
          CASE WHEN categoryName = :categoryName THEN 0 ELSE 1 END,
          CASE WHEN vodType = :vodType THEN 0 ELSE 1 END,
          CAST(rating AS REAL) DESC,
          releaseYear DESC
        LIMIT :limit
        """
    )
    suspend fun getRelatedCandidates(
        profileId: Long,
        vodType: String,
        categoryName: String,
        excludeId: Long,
        hideAdult: Boolean,
        limit: Int = 240
    ): List<VodItemEntity>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
          AND name LIKE '%' || :query || '%'
        ORDER BY CAST(rating AS REAL) DESC, releaseYear DESC
        LIMIT :limit
        """
    )
    suspend fun findVodByTitleFragment(
        profileId: Long,
        query: String,
        hideAdult: Boolean,
        limit: Int = 16
    ): List<VodItemEntity>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
          AND (plot LIKE '%' || :actorName || '%' OR name LIKE '%' || :actorName || '%')
        ORDER BY releaseYear DESC, name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun searchVodByActorKeyword(
        profileId: Long,
        actorName: String,
        hideAdult: Boolean,
        limit: Int = 40
    ): List<VodItemEntity>

    @Query(
        """
        SELECT * FROM vod_items
        WHERE profileId = :profileId
          AND vodType = :vodType
          AND (:hideAdult = 0 OR isAdult = 0)
          AND NOT EXISTS (
            SELECT 1 FROM hidden_categories hc
            WHERE hc.profileId = vod_items.profileId
              AND hc.scope = vod_items.vodType
              AND hc.categoryName = vod_items.categoryName
          )
          AND name LIKE '%' || :query || '%'
        ORDER BY CAST(rating AS REAL) DESC, releaseYear DESC
        LIMIT :limit
        """
    )
    suspend fun findVodByTypeAndTitleFragment(
        profileId: Long,
        vodType: String,
        query: String,
        hideAdult: Boolean,
        limit: Int = 12
    ): List<VodItemEntity>

    @Query("DELETE FROM vod_items WHERE profileId = :profileId AND vodType = :vodType")
    suspend fun deleteForProfileByType(profileId: Long, vodType: String)

    @Query("DELETE FROM vod_items WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface VodUserStateDao {
    @Query("SELECT * FROM vod_user_state WHERE profileId = :profileId")
    suspend fun getAllForProfile(profileId: Long): List<VodUserStateEntity>

    @Query("SELECT * FROM vod_user_state WHERE profileId = :profileId AND vodType = :vodType")
    suspend fun getAllForProfileByType(profileId: Long, vodType: String): List<VodUserStateEntity>

    @Query(
        """
        SELECT * FROM vod_user_state
        WHERE profileId = :profileId AND vodType = :vodType AND streamUrl = :streamUrl
        LIMIT 1
        """
    )
    suspend fun getByKey(profileId: Long, vodType: String, streamUrl: String): VodUserStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: VodUserStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(states: List<VodUserStateEntity>)

    @Query("DELETE FROM vod_user_state WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface EpisodeDao {
    @Query("SELECT * FROM series_episodes WHERE seriesId = :seriesId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeEpisodes(seriesId: Long): Flow<List<SeriesEpisodeEntity>>

    @Query("SELECT * FROM series_episodes WHERE seriesId = :seriesId ORDER BY seasonNumber ASC, episodeNumber ASC")
    suspend fun getEpisodesSnapshot(seriesId: Long): List<SeriesEpisodeEntity>

    @Query("SELECT * FROM series_episodes WHERE id = :episodeId LIMIT 1")
    suspend fun getEpisodeById(episodeId: Long): SeriesEpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(episodes: List<SeriesEpisodeEntity>)

    @Query(
        """
        UPDATE series_episodes
        SET resumePositionMs = :positionMs,
            durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END,
            lastWatchedAt = :timestampMs
        WHERE id = :episodeId
        """
    )
    suspend fun updateEpisodeProgress(
        episodeId: Long,
        positionMs: Long,
        durationMs: Long,
        timestampMs: Long
    )

    @Query("SELECT * FROM series_episodes WHERE profileId = :profileId AND (lastWatchedAt > 0 OR resumePositionMs > 0)")
    suspend fun getWatchedEpisodesSnapshot(profileId: Long): List<SeriesEpisodeEntity>

    @Query(
        """
        UPDATE series_episodes
        SET resumePositionMs = :positionMs,
            durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END,
            lastWatchedAt = CASE WHEN :timestampMs > lastWatchedAt THEN :timestampMs ELSE lastWatchedAt END
        WHERE profileId = :profileId AND streamUrl = :streamUrl
        """
    )
    suspend fun restoreProgressByStreamUrl(
        profileId: Long,
        streamUrl: String,
        positionMs: Long,
        durationMs: Long,
        timestampMs: Long
    ): Int

    @Query("DELETE FROM series_episodes WHERE seriesId = :seriesId")
    suspend fun deleteForSeries(seriesId: Long)

    @Query("DELETE FROM series_episodes WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface SportsPinDao {
    @Query("SELECT * FROM sports_channel_pins WHERE profileId = :profileId")
    fun observePins(profileId: Long): Flow<List<SportsChannelPinEntity>>

    @Query("SELECT * FROM sports_channel_pins WHERE profileId = :profileId")
    suspend fun getPinsSnapshot(profileId: Long): List<SportsChannelPinEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPin(pin: SportsChannelPinEntity)

    @Query("DELETE FROM sports_channel_pins WHERE profileId = :profileId AND matchKey = :matchKey")
    suspend fun deletePin(profileId: Long, matchKey: String)

    @Query("DELETE FROM sports_channel_pins WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface HiddenCategoryDao {
    @Query("SELECT categoryName FROM hidden_categories WHERE profileId = :profileId AND scope = :scope")
    fun observeHiddenCategoryNames(profileId: Long, scope: String): Flow<List<String>>

    @Query("SELECT * FROM hidden_categories WHERE profileId = :profileId")
    suspend fun getAllForProfile(profileId: Long): List<HiddenCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: HiddenCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<HiddenCategoryEntity>)

    @Query("DELETE FROM hidden_categories WHERE profileId = :profileId AND scope = :scope AND categoryName = :categoryName")
    suspend fun delete(profileId: Long, scope: String, categoryName: String)

    @Query("DELETE FROM hidden_categories WHERE profileId = :profileId AND scope = :scope")
    suspend fun deleteAllForScope(profileId: Long, scope: String)

    @Query("DELETE FROM hidden_categories WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}

@Dao
interface SimklDao {
    @Query("SELECT * FROM simkl_watchlist ORDER BY lastWatchedAtMs DESC, updatedAtMs DESC, title COLLATE NOCASE ASC")
    fun observeWatchlist(): Flow<List<SimklWatchlistEntity>>

    @Query("SELECT * FROM simkl_watchlist")
    suspend fun getWatchlistSnapshot(): List<SimklWatchlistEntity>

    @Query("SELECT simklId FROM simkl_watchlist")
    suspend fun getAllWatchlistSimklIds(): List<Long>

    @Query("SELECT * FROM simkl_watchlist WHERE simklId = :simklId LIMIT 1")
    suspend fun getWatchlistItem(simklId: Long): SimklWatchlistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlistItems(items: List<SimklWatchlistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlistItem(item: SimklWatchlistEntity)

    @Query("DELETE FROM simkl_watchlist WHERE simklId = :simklId")
    suspend fun deleteWatchlistItem(simklId: Long)

    @Query("DELETE FROM simkl_watchlist WHERE simklId IN (:simklIds)")
    suspend fun deleteWatchlistByIds(simklIds: List<Long>)

    @Query("DELETE FROM simkl_watchlist")
    suspend fun clearWatchlist()

    @Query("SELECT * FROM simkl_watched_episodes WHERE simklShowId = :simklShowId")
    fun observeWatchedEpisodesForShow(simklShowId: Long): Flow<List<SimklWatchedEpisodeEntity>>

    @Query("SELECT * FROM simkl_watched_episodes")
    fun observeAllWatchedEpisodes(): Flow<List<SimklWatchedEpisodeEntity>>

    @Query("SELECT * FROM simkl_watched_episodes WHERE simklShowId = :simklShowId")
    suspend fun getWatchedEpisodesForShow(simklShowId: Long): List<SimklWatchedEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchedEpisodes(episodes: List<SimklWatchedEpisodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchedEpisode(episode: SimklWatchedEpisodeEntity)

    @Query("DELETE FROM simkl_watched_episodes WHERE simklShowId = :simklShowId AND season = :season AND episode = :episode")
    suspend fun deleteWatchedEpisode(simklShowId: Long, season: Int, episode: Int)

    @Query("DELETE FROM simkl_watched_episodes WHERE simklShowId IN (:simklShowIds)")
    suspend fun deleteWatchedEpisodesForShows(simklShowIds: List<Long>)

    @Query("DELETE FROM simkl_watched_episodes")
    suspend fun clearWatchedEpisodes()

    @Query("SELECT * FROM simkl_playback ORDER BY pausedAtMs DESC")
    fun observePlaybacks(): Flow<List<SimklPlaybackEntity>>

    @Query("SELECT * FROM simkl_playback ORDER BY pausedAtMs DESC")
    suspend fun getPlaybacksSnapshot(): List<SimklPlaybackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaybacks(items: List<SimklPlaybackEntity>)

    @Query("DELETE FROM simkl_playback WHERE mediaType = :mediaType")
    suspend fun clearPlaybacksByType(mediaType: String)

    @Query("DELETE FROM simkl_playback")
    suspend fun clearPlaybacks()
}

