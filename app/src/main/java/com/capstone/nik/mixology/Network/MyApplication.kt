package com.capstone.nik.mixology.Network

import android.app.Application
import com.capstone.nik.mixology.BuildConfig
import com.capstone.nik.mixology.analytics.AnalyticsTracker
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MyApplication : Application(), ImageLoaderFactory {

    @Inject lateinit var networkMonitor: NetworkMonitor
    @Inject lateinit var reachabilityWatcher: ReachabilityWatcher
    @Inject lateinit var analyticsTracker: AnalyticsTracker
    /** Built on Coil's first image, not at launch. */
    @Inject lateinit var imageLoader: Lazy<ImageLoader>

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

    /** Every Coil request, the widget's included, goes through the app's shared loader. */
    override fun newImageLoader(): ImageLoader = imageLoader.get()
}
