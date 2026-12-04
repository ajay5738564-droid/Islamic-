package com.example.ads.unity

import android.app.Activity
import android.content.Context
import android.util.Log
import android.os.Handler
import android.os.Looper
import android.view.View
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.ads.BannerAd
import com.unity3d.ads.BannerLoadConfiguration
import com.unity3d.ads.BannerSize
import com.unity3d.ads.BannerShowListener
import com.unity3d.ads.UnityAdsError

/**
 * Direct Unity Ads integration. A rewarded request waits for its ad to finish loading
 * instead of silently failing when the user taps before preload completes.
 */
object UnityAdsManager {
    const val GAME_ID = "800365917"
    const val BANNER_PLACEMENT = "BP_Banner_Android"
    const val INTERSTITIAL_PLACEMENT = "BP_Interstitial_Android"
    const val REWARDED_PLACEMENT = "BP_Rewarded_Android"

    private const val TAG = "UnityAdsManager"
    private const val TEST_MODE = false
    private const val INIT_RETRY_MS = 15_000L
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val INTERSTITIAL_COOLDOWN_MS = 60 * 1000L

    @Volatile private var initialized = false
    @Volatile private var initializationInProgress = false
    @Volatile private var lastInitializationAttemptAt = 0L
    @Volatile private var interstitialReady = false
    @Volatile private var rewardedReady = false
    @Volatile private var interstitialLoading = false
    @Volatile private var rewardedLoading = false
    @Volatile private var lastInterstitialShownAt = 0L

    private data class PendingReward(
        val activity: Activity,
        val onRewardEarned: () -> Unit,
        val onUnavailable: () -> Unit
    )
    @Volatile private var pendingReward: PendingReward? = null

    @Synchronized
    fun initialize(context: Context) {
        if (initialized || UnityAds.isInitialized) {
            initialized = true
            initializationInProgress = false
            preloadInterstitial()
            preloadRewarded()
            return
        }
        val now = System.currentTimeMillis()
        if (initializationInProgress || now - lastInitializationAttemptAt < INIT_RETRY_MS) return
        initializationInProgress = true
        lastInitializationAttemptAt = now

        UnityAds.initialize(
            context.applicationContext,
            GAME_ID,
            TEST_MODE,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    initialized = true
                    initializationInProgress = false
                    Log.i(TAG, "Unity Ads initialized")
                    preloadInterstitial()
                    preloadRewarded()
                }

                override fun onInitializationFailed(
                    error: UnityAds.UnityAdsInitializationError,
                    message: String
                ) {
                    initialized = false
                    initializationInProgress = false
                    Log.e(TAG, "Initialization failed: $error - $message")
                    lastInitializationAttemptAt = 0L
                    scheduleInitializationRetry(context.applicationContext)
                    pendingReward?.let {
                        pendingReward = null
                        it.onUnavailable()
                    }
                }
            }
        )
    }

    private fun scheduleInitializationRetry(context: Context) {
        mainHandler.removeCallbacksAndMessages(INIT_RETRY_TOKEN)
        mainHandler.postAtTime({ initialize(context) }, INIT_RETRY_TOKEN, android.os.SystemClock.uptimeMillis() + INIT_RETRY_MS)
    }

    private val INIT_RETRY_TOKEN = Any()

    /** Load a banner through Unity's current BannerAd API. */
    fun loadBanner(activity: Activity, onLoaded: (View) -> Unit, onFailed: (String) -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (!initialized && !UnityAds.isInitialized) {
            initialize(activity.applicationContext)
            mainHandler.postDelayed({
                if (!activity.isFinishing && !activity.isDestroyed) loadBanner(activity, onLoaded, onFailed)
            }, 1_500L)
            return
        }
        val showListener = object : BannerShowListener {
            override fun onBannerShown(bannerAd: BannerAd) { Log.i(TAG, "Banner shown: $BANNER_PLACEMENT") }
            override fun onBannerClicked(bannerAd: BannerAd) { Log.i(TAG, "Banner clicked: $BANNER_PLACEMENT") }
            override fun onBannerFailedToShow(bannerAd: BannerAd, error: UnityAdsError) {
                Log.e(TAG, "Banner failed to show: ${error.message}")
                onFailed(error.message ?: "Banner failed to show")
            }
        }
        val configuration = BannerLoadConfiguration.Builder(BANNER_PLACEMENT, BannerSize(320, 50))
            .withListener(showListener).build()
        try {
            BannerAd.load(configuration) { bannerAd, error ->
                if (bannerAd != null) {
                    val view = bannerAd.view
                    if (view != null) {
                        Log.i(TAG, "Banner loaded successfully: $BANNER_PLACEMENT")
                        onLoaded(view)
                    } else {
                        val message = "Unity returned a loaded BannerAd with no View"
                        Log.e(TAG, message)
                        onFailed(message)
                    }
                } else {
                    val message = error?.message ?: "Unity banner returned no ad (possibly no fill)"
                    Log.e(TAG, "Banner load failed ($BANNER_PLACEMENT): $message")
                    onFailed(message)
                }
            }
        } catch (error: Exception) {
            Log.e(TAG, "Banner load threw an exception", error)
            onFailed(error.message ?: "Banner load exception")
        }
    }

    @Synchronized
    fun preloadInterstitial() {
        if (!initialized || interstitialReady || interstitialLoading) return
        interstitialLoading = true
        UnityAds.load(INTERSTITIAL_PLACEMENT, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String) {
                interstitialLoading = false
                interstitialReady = true
                Log.i(TAG, "Interstitial loaded: $placementId")
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String,
                error: UnityAds.UnityAdsLoadError,
                message: String
            ) {
                interstitialLoading = false
                interstitialReady = false
                Log.w(TAG, "Interstitial load failed ($placementId): $error - $message")
                mainHandler.postDelayed({ preloadInterstitial() }, INIT_RETRY_MS)
            }
        })
    }

    fun showInterstitial(activity: Activity, onFinished: (() -> Unit)? = null) {
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAt < INTERSTITIAL_COOLDOWN_MS) return
        if (!initialized || !interstitialReady) {
            preloadInterstitial()
            onFinished?.invoke()
            return
        }

        interstitialReady = false
        lastInterstitialShownAt = now
        UnityAds.show(activity, INTERSTITIAL_PLACEMENT, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(placementId: String, error: UnityAds.UnityAdsShowError, message: String) {
                Log.w(TAG, "Interstitial show failed: $error - $message")
                preloadInterstitial()
                onFinished?.invoke()
            }
            override fun onUnityAdsShowStart(placementId: String) = Unit
            override fun onUnityAdsShowClick(placementId: String) = Unit
            override fun onUnityAdsShowComplete(placementId: String, state: UnityAds.UnityAdsShowCompletionState) {
                preloadInterstitial()
                onFinished?.invoke()
            }
        })
    }

    @Synchronized
    fun preloadRewarded() {
        if (!initialized || rewardedReady || rewardedLoading) return
        rewardedLoading = true
        UnityAds.load(REWARDED_PLACEMENT, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String) {
                rewardedLoading = false
                rewardedReady = true
                Log.i(TAG, "Rewarded ad loaded: $placementId")
                val request = pendingReward
                if (request != null) {
                    pendingReward = null
                    showLoadedRewarded(request)
                }
            }

            override fun onUnityAdsFailedToLoad(
                placementId: String,
                error: UnityAds.UnityAdsLoadError,
                message: String
            ) {
                rewardedLoading = false
                rewardedReady = false
                Log.w(TAG, "Rewarded load failed ($placementId): $error - $message")
                mainHandler.postDelayed({ preloadRewarded() }, INIT_RETRY_MS)
                pendingReward?.let {
                    pendingReward = null
                    it.onUnavailable()
                }
            }
        })
    }

    fun showRewarded(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: () -> Unit = {}
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            return
        }
        if (initialized && rewardedReady) {
            rewardedReady = false
            showLoadedRewarded(PendingReward(activity, onRewardEarned, onUnavailable))
            return
        }

        synchronized(this) {
            if (pendingReward != null) {
                onUnavailable()
                return
            }
            pendingReward = PendingReward(activity, onRewardEarned, onUnavailable)
        }
        if (!initialized && !UnityAds.isInitialized) {
            initialize(activity.applicationContext)
        } else {
            initialized = true
            preloadRewarded()
        }
    }

    private fun showLoadedRewarded(request: PendingReward) {
        val activity = request.activity
        if (activity.isFinishing || activity.isDestroyed) {
            request.onUnavailable()
            preloadRewarded()
            return
        }
        var rewardGranted = false
        UnityAds.show(activity, REWARDED_PLACEMENT, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(
                placementId: String,
                error: UnityAds.UnityAdsShowError,
                message: String
            ) {
                Log.w(TAG, "Rewarded show failed: $error - $message")
                request.onUnavailable()
                preloadRewarded()
            }
            override fun onUnityAdsShowStart(placementId: String) = Unit
            override fun onUnityAdsShowClick(placementId: String) = Unit
            override fun onUnityAdsShowComplete(
                placementId: String,
                state: UnityAds.UnityAdsShowCompletionState
            ) {
                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED && !rewardGranted) {
                    rewardGranted = true
                    request.onRewardEarned()
                }
                preloadRewarded()
            }
        })
    }
}
