package com.capstone.nik.mixology.Network

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.capstone.nik.mixology.di.ImageClient
import okhttp3.OkHttpClient
import com.capstone.nik.mixology.BuildConfig
import com.capstone.nik.mixology.analytics.AnalyticsTracker
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MyApplication : Application(), ImageLoaderFactory {

    @Inject @ImageClient lateinit var imageClient: dagger.Lazy<OkHttpClient>

    @Inject lateinit var networkMonitor: NetworkMonitor
    @Inject lateinit var reachabilityWatcher: ReachabilityWatcher
    @Inject lateinit var analyticsTracker: AnalyticsTracker

    override fun onCreate() {
        super.onCreate()
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
        crashlytics.setCustomKey("version_name", BuildConfig.VERSION_NAME)
        crashlytics.setCustomKey("version_code", BuildConfig.VERSION_CODE)
        analyticsTracker.setCollectionEnabled(!BuildConfig.DEBUG)
        networkMonitor.start()
        reachabilityWatcher.start()
    }

    /**
     * One image loader for every photo in the app. A drink's photo never changes at its
     * address, so a copy on disk is used as it is, without asking the site again. Coil keeps
     * its own disk cache, so the client's HTTP cache is left off: each photo is stored once.
     * The client is asked for when the first photo loads, which Coil does off the main thread.
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient { imageClient.get().newBuilder().cache(null).build() }
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(MEMORY_CACHE_PERCENT).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(DISK_CACHE_PERCENT)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()

    private companion object {
        /** Share of the app's memory for decoded photos; Coil's own default, set here on purpose. */
        const val MEMORY_CACHE_PERCENT = 0.25
        /** Share of the disk for downloaded photos, in the directory Coil has always used. */
        const val DISK_CACHE_PERCENT = 0.02
    }
}
