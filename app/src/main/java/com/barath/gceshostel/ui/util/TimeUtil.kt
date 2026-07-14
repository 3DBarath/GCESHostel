package com.barath.gceshostel.ui.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimeUtil {

    // Cache the last network-derived hour so repeated calls don't always hit the network.
    private var cachedKolkataHour: Int? = null
    private var cachedAtMs: Long = 0L
    private const val CACHE_TTL_MS = 30_000L // 30 seconds — good enough to detect hour boundaries

    /**
     * Fetches the true current time from google.com headers to prevent users from bypassing
     * the lockdown by changing their device time.
     * Returns true if the curren time in Asia/Kolkata is between 12 AM and 6 AM.
     */
    suspend fun isMaintenanceTime(): Boolean = withContext(Dispatchers.IO) {
        // Fast path: use cached value if still fresh
        val now = System.currentTimeMillis()
        cachedKolkataHour?.let { hour ->
            if (now - cachedAtMs < CACHE_TTL_MS) {
                return@withContext hour in 0..5
            }
        }

        try {
            val url = URL("https://google.com")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 1000
            connection.readTimeout = 1000

            val dateStr = connection.getHeaderField("Date")
            
            // Format: Date: Wed, 21 Oct 2015 07:28:00 GMT
            val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US)
            format.timeZone = TimeZone.getTimeZone("GMT")
            
            val globalDate: Date = dateStr?.let { format.parse(it) } ?: Date()
            
            val kolkataCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            kolkataCal.time = globalDate
            
            val hour = kolkataCal.get(Calendar.HOUR_OF_DAY)
            cachedKolkataHour = hour
            cachedAtMs = System.currentTimeMillis()
            return@withContext hour in 0..5
            
        } catch (e: Exception) {
            // Fallback to local time if no internet
            val localCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            val hour = localCal.get(Calendar.HOUR_OF_DAY)
            cachedKolkataHour = hour
            cachedAtMs = System.currentTimeMillis()
            return@withContext hour in 0..5
        }
    }
}
