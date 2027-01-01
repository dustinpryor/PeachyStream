package com.peachystream.iptv.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.peachystream.iptv.PeachyStreamApp
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.PlaylistSourceType
import java.util.concurrent.TimeUnit

/**
 * Periodically syncs the active playlist's channels, movies, and shows in the background
 * without triggering EPG download (which has its own independent schedule).
 */
class PlaylistSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PeachyStreamApp ?: return Result.success()
        val repo = app.container.repository
        val profile = repo.getActiveProfile() ?: return Result.success()
        if (profile.sourceType == PlaylistSourceType.M3U_LOCAL.name) {
            return Result.success()
        }

        val syncResult = repo.syncProfile(profile.id, includeEpg = false)
        return if (syncResult.isSuccess) {
            Result.success()
        } else if (runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.failure()
        }
    }
}

/**
 * Periodically downloads and parses XMLTV EPG guide data in the background for the active profile.
 */
class EpgSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PeachyStreamApp ?: return Result.success()
        val repo = app.container.repository
        val profile = repo.getActiveProfile() ?: return Result.success()
        if (profile.epgUrl.isNullOrBlank()) {
            return Result.success()
        }

        val syncResult = repo.syncXmltvForActiveProfile(profile.id)
        return if (syncResult.isSuccess) {
            Result.success()
        } else if (runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.failure()
        }
    }
}

object BackgroundSyncScheduler {
    const val WORK_NAME_PLAYLIST = "peachy_auto_sync_playlist"
    const val WORK_NAME_EPG = "peachy_auto_sync_epg"

    val PLAYLIST_INTERVAL_OPTIONS_HOURS = listOf(6, 12, 24, 48, 72)
    val EPG_INTERVAL_OPTIONS_HOURS = listOf(3, 6, 12, 24, 48)

    fun applySettings(context: Context, settings: PlayerSettings) {
        schedulePlaylistSync(
            context = context,
            enabled = settings.autoSyncPlaylistEnabled,
            intervalHours = settings.autoSyncPlaylistIntervalHours
        )
        scheduleEpgSync(
            context = context,
            enabled = settings.autoSyncEpgEnabled,
            intervalHours = settings.autoSyncEpgIntervalHours
        )
    }

    fun schedulePlaylistSync(context: Context, enabled: Boolean, intervalHours: Int) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME_PLAYLIST)
            return
        }
        val hours = intervalHours.coerceIn(1, 168).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = PeriodicWorkRequestBuilder<PlaylistSyncWorker>(hours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(hours, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_NAME_PLAYLIST,
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }

    fun scheduleEpgSync(context: Context, enabled: Boolean, intervalHours: Int) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME_EPG)
            return
        }
        val hours = intervalHours.coerceIn(1, 168).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = PeriodicWorkRequestBuilder<EpgSyncWorker>(hours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(hours, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_NAME_EPG,
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }
}
