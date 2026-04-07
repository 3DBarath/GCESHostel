package com.barath.gceshostel.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

enum class AdLoadState {
    LOADING, LOADED, FAILED
}

@Singleton
class AppOpenAdManager @Inject constructor() {

    private var appOpenAd: AppOpenAd? = null
    private var isLoadingAd = false
    var isShowingAd = false
    private var loadTime: Long = 0

    private val _adLoadState = MutableStateFlow<AdLoadState?>(null)
    val adLoadState: StateFlow<AdLoadState?> = _adLoadState.asStateFlow()

    companion object {
        const val IS_APP_OPEN_AD_ENABLED = true // Toggle this to false to completely disable App Open Ads

        private const val AD_UNIT_ID = "ca-app-pub-2740473542426336/1480648999"
       //private const val AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"//this is test
        private const val LOG_TAG = "AppOpenAdManager"
    }

    /** Request an ad. */
    fun loadAd(context: Context) {
        if (!IS_APP_OPEN_AD_ENABLED) return
        
        // Do not load ad if there is an unused ad or one is already loading.
        if (isLoadingAd) {
            return
        }
        
        if (isAdAvailable()) {
            _adLoadState.value = AdLoadState.LOADED
            return
        }

        isLoadingAd = true
        _adLoadState.value = AdLoadState.LOADING
        val request = AdRequest.Builder().build()
        AppOpenAd.load(
            context,
            AD_UNIT_ID,
            request,
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    Log.d(LOG_TAG, "App open ad loaded.")
                    appOpenAd = ad
                    isLoadingAd = false
                    loadTime = Date().time
                    _adLoadState.value = AdLoadState.LOADED
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.d(LOG_TAG, "App open ad failed to load: ${loadAdError.message}")
                    isLoadingAd = false
                    _adLoadState.value = AdLoadState.FAILED
                }
            }
        )
    }

    /** Check if ad was loaded more than n hours ago. */
    private fun wasLoadTimeLessThanNHoursAgo(numHours: Long): Boolean {
        val dateDifference: Long = Date().time - loadTime
        val numMilliSecondsPerHour: Long = 3600000
        return dateDifference < numMilliSecondsPerHour * numHours
    }

    /** Check if ad exists and can be shown. */
    private fun isAdAvailable(): Boolean {
        return appOpenAd != null && wasLoadTimeLessThanNHoursAgo(4)
    }

    /** Show the ad if one is available. */
    fun showAdIfAvailable(activity: Activity) {
        showAdIfAvailable(activity, object : OnShowAdCompleteListener {
            override fun onShowAdComplete() {
                // Empty because the user will just continue with the app.
            }
        })
    }

    /** Show the ad if one is available. */
    fun showAdIfAvailable(
        activity: Activity,
        onShowAdCompleteListener: OnShowAdCompleteListener
    ) {
        if (!IS_APP_OPEN_AD_ENABLED) {
            onShowAdCompleteListener.onShowAdComplete()
            return
        }

        // If the app open ad is already showing, do not show the ad again.
        if (isShowingAd) {
            Log.d(LOG_TAG, "The app open ad is already showing.")
            onShowAdCompleteListener.onShowAdComplete()
            return
        }

        // If the app open ad is not available yet, invoke the callback then load the ad.
        if (!isAdAvailable()) {
            Log.d(LOG_TAG, "The app open ad is not ready yet.")
            onShowAdCompleteListener.onShowAdComplete()
            loadAd(activity)
            return
        }

        Log.d(LOG_TAG, "Will show ad.")

        appOpenAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                // Set the ad reference to null so you don't show the ad a second time.
                appOpenAd = null
                isShowingAd = false
                Log.d(LOG_TAG, "Ad dismissed fullscreen content.")
                onShowAdCompleteListener.onShowAdComplete()
                loadAd(activity)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                appOpenAd = null
                isShowingAd = false
                Log.e(LOG_TAG, "Ad failed to show: ${adError.message}")
                onShowAdCompleteListener.onShowAdComplete()
                loadAd(activity)
            }

            override fun onAdShowedFullScreenContent() {
                isShowingAd = true
                Log.d(LOG_TAG, "Ad showed fullscreen content.")
            }
        }
        isShowingAd = true
        appOpenAd?.show(activity)
    }

    /** Interface definition for a callback to be invoked when an app open ad is complete. */
    interface OnShowAdCompleteListener {
        fun onShowAdComplete()
    }
}
