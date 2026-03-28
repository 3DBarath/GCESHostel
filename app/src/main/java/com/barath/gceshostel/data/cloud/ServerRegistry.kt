package com.barath.gceshostel.data.cloud

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton
import com.barath.gceshostel.BuildConfig

@Singleton
class ServerRegistry @Inject constructor() {
    // Collect all servers provided in build config
    private val allUrls = BuildConfig.API_BASE_URLS.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    
    private val activeUrls = allUrls.toMutableSet()
    
    @Volatile
    private var currentActiveUrl: String? = null

    init {
        // Initially pick a random server if multiple are available
        pickNextRandomServer()
    }

    private fun pickNextRandomServer() {
        if (activeUrls.isEmpty()) {
            // "if both fail stick with one", restore all URLs
            Log.w("ServerRegistry", "All designated servers failed! Restoring all URLs.")
            activeUrls.addAll(allUrls)
        }
        
        currentActiveUrl = activeUrls.randomOrNull()
        Log.d("ServerRegistry", "Switched active server to: $currentActiveUrl")
    }

    /**
     * Gets the current active URL string.
     */
    fun getActiveUrl(): String {
        return currentActiveUrl ?: allUrls.firstOrNull() ?: BuildConfig.API_BASE_URL
    }

    /**
     * Mark a backend server as failed, triggering a failover to a healthy server.
     */
    @Synchronized
    fun reportFailure(failedUrl: String) {
        if (failedUrl == currentActiveUrl) {
            Log.w("ServerRegistry", "Server $failedUrl reported failure. Isolating server...")
            activeUrls.remove(failedUrl)
            pickNextRandomServer()
        }
    }
}
