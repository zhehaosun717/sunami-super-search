package com.sunami.supersearch

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.sunami.supersearch.data.SuperSearchRepository

class SuperSearchApp : Application() {

    lateinit var repository: SuperSearchRepository
        private set

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            repository.refreshInstalledAppsAsync()
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = SuperSearchRepository(this)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(packageChangeReceiver, filter)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::repository.isInitialized) {
            repository.trimMemory(level)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (::repository.isInitialized) {
            repository.trimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        }
    }

    companion object {
        lateinit var instance: SuperSearchApp
            private set

        val repo: SuperSearchRepository
            get() = instance.repository
    }
}
