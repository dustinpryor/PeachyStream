package com.peachystream.iptv

import android.app.Application
import android.content.Context
import com.peachystream.iptv.data.backup.AppBackupManager
import com.peachystream.iptv.data.local.AppPreferences
import com.peachystream.iptv.data.local.PeachyDatabase
import com.peachystream.iptv.data.remote.SkipDbClient
import com.peachystream.iptv.data.remote.TmdbApiClient
import com.peachystream.iptv.data.remote.XtreamApiClient
import com.peachystream.iptv.data.repository.IptvRepository
import com.peachystream.iptv.data.simkl.AppPreferencesSimklSessionStore
import com.peachystream.iptv.data.simkl.RoomSimklCacheStore
import com.peachystream.iptv.data.simkl.SimklApiClient
import com.peachystream.iptv.data.simkl.SimklSyncManager
import com.peachystream.iptv.data.sports.SportsFeedClient
import com.peachystream.iptv.data.sync.BackgroundSyncScheduler
import com.peachystream.iptv.data.update.AppUpdateManager
import com.peachystream.iptv.player.LivePreviewPlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    val appContext: Context = application.applicationContext

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val database: PeachyDatabase = PeachyDatabase.getInstance(application)
    val preferences: AppPreferences = AppPreferences(application)
    val xtreamApiClient: XtreamApiClient = XtreamApiClient(okHttpClient)
    val tmdbApiClient: TmdbApiClient = TmdbApiClient(okHttpClient)
    val skipDbClient: SkipDbClient = SkipDbClient(okHttpClient, tmdbApiClient)
    val repository: IptvRepository = IptvRepository(database, okHttpClient, xtreamApiClient)
    val simklApiClient: SimklApiClient = SimklApiClient(okHttpClient)
    val simklSyncManager: SimklSyncManager = SimklSyncManager(
        apiClient = simklApiClient,
        sessionStore = AppPreferencesSimklSessionStore(preferences),
        cacheStore = RoomSimklCacheStore(database),
        database = database
    )
    val sportsFeedClient: SportsFeedClient = SportsFeedClient(okHttpClient)
    val appUpdateManager: AppUpdateManager = AppUpdateManager(okHttpClient)
    val appBackupManager: AppBackupManager = AppBackupManager(appContext, database, preferences)
    val livePreviewPlayerManager: LivePreviewPlayerManager = LivePreviewPlayerManager(appContext, okHttpClient)
}

class PeachyStreamApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            runCatching {
                val settings = container.preferences.playerSettings.first()
                BackgroundSyncScheduler.applySettings(this@PeachyStreamApp, settings)
            }
        }
    }
}
