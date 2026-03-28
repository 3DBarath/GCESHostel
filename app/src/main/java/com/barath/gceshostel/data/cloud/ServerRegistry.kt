package com.barath.gceshostel.data.cloud

import android.util.Log
import com.barath.gceshostel.BuildConfig
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks which backend server URL is currently active and handles failover
 * when a server is reported as unhealthy.
 *
 * Thread-safety model:
 * - [currentActiveUrl] uses [AtomicReference] for lock-free reads from any
 *   thread (e.g. OkHttp network threads calling [getActiveUrl]).
 * - [reportFailure] is [@Synchronized][Synchronized] to ensure that a burst of
 *   concurrent failures against the same URL only triggers [pickNextRandomServer]
 *   exactly once — preventing redundant failovers in the TOCTOU window.
 */
@Singleton
class ServerRegistry @Inject constructor() {

    private val allUrls = BuildConfig.API_BASE_URLS.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    private val activeUrls = allUrls.toMutableSet()

    private val currentActiveUrl = AtomicReference<String?>(null)

    init {
        pickNextRandomServer()
    }

    private fun pickNextRandomServer() {
        if (activeUrls.isEmpty()) {
            Log.w("ServerRegistry", "All designated servers failed! Restoring all URLs.")
            activeUrls.addAll(allUrls)
        }
        val next = activeUrls.randomOrNull()
        currentActiveUrl.set(next)
        Log.d("ServerRegistry", "Switched active server to: $next")
    }

    /**
     * Returns the currently active base URL. Lock-free atomic read — safe to
     * call from any thread without blocking.
     */
    fun getActiveUrl(): String {
        return currentActiveUrl.get() ?: allUrls.firstOrNull() ?: BuildConfig.API_BASE_URL
    }

    /**
     * Marks [failedUrl] as unhealthy and triggers a failover only if it is
     * still the current active URL. The [Synchronized] guard ensures that
     * concurrent failure reports for the same URL only invoke
     * [pickNextRandomServer] once.
     */
    @Synchronized
    fun reportFailure(failedUrl: String) {
        if (failedUrl == currentActiveUrl.get()) {
            Log.w("ServerRegistry", "Server $failedUrl reported failure. Isolating server...")
            activeUrls.remove(failedUrl)
            pickNextRandomServer()
        }
    }
}
