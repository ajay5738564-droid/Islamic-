package com.example.ads.unity

import android.app.Activity
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

private const val BANNER_TAG = "UnityBannerAd"

@Composable
fun UnityBannerAd(reloadKey: Int = 0) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context as? Activity ?: return
    val banner = remember(activity, reloadKey) {
        BannerView(
            activity,
            UnityAdsManager.BANNER_PLACEMENT,
            UnityBannerSize(320, 50)
        ).apply {
            setListener(object : BannerView.IListener {
                override fun onBannerLoaded(bannerAdView: BannerView) {
                    Log.i(BANNER_TAG, "Banner loaded: ${bannerAdView.placementId}")
                }

                override fun onBannerShown(bannerAdView: BannerView) {
                    Log.i(BANNER_TAG, "Banner shown: ${bannerAdView.placementId}")
                }

                override fun onBannerFailedToLoad(bannerAdView: BannerView, errorInfo: BannerErrorInfo) {
                    Log.w(BANNER_TAG, "Banner failed (${bannerAdView.placementId}): ${errorInfo.errorCode} - ${errorInfo.errorMessage}")
                    bannerAdView.postDelayed({
                        if (bannerAdView.isAttachedToWindow) UnityAdsManager.loadBannerWhenReady(bannerAdView)
                    }, 30_000L)
                }

                override fun onBannerClick(bannerAdView: BannerView) {
                    Log.i(BANNER_TAG, "Banner clicked")
                }

                override fun onBannerLeftApplication(bannerAdView: BannerView) = Unit
            })
        }
    }

    DisposableEffect(banner, lifecycleOwner) {
        val requestLoad = {
            UnityAdsManager.initialize(activity.applicationContext)
            banner.post {
                if (banner.isAttachedToWindow) {
                    UnityAdsManager.loadBannerWhenReady(banner)
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                UnityAdsManager.initialize(activity.applicationContext)
                requestLoad()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        requestLoad()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            banner.destroy()
        }
    }

    AndroidView(
        factory = { banner },
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    )
}
