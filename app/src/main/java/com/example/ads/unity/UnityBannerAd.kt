package com.example.ads.unity

import android.app.Activity
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val BANNER_TAG = "UnityBannerAd"
private const val BANNER_RETRY_MS = 30_000L

@Composable
fun UnityBannerAd() {
    val activity = LocalContext.current as? Activity ?: return
    val density = LocalDensity.current
    var loadedBannerView by remember(activity) { mutableStateOf<View?>(null) }
    var loading by remember(activity) { mutableStateOf(false) }

    DisposableEffect(activity) {
        val handler = Handler(Looper.getMainLooper())
        var disposed = false

        lateinit var retryLoad: Runnable
        retryLoad = Runnable {
            if (disposed || loading || loadedBannerView != null || activity.isFinishing || activity.isDestroyed) {
                return@Runnable
            }
            loading = true
            UnityAdsManager.loadBanner(
                activity = activity,
                onLoaded = { view ->
                    activity.runOnUiThread {
                        if (disposed || activity.isFinishing || activity.isDestroyed) {
                            (view.parent as? ViewGroup)?.removeView(view)
                        } else {
                            loadedBannerView = view
                            loading = false
                            Log.i(BANNER_TAG, "Banner view attached to Compose")
                        }
                    }
                },
                onFailed = { message ->
                    activity.runOnUiThread {
                        loading = false
                        Log.e(BANNER_TAG, "Banner load/show failed: $message")
                        if (!disposed) handler.postDelayed(retryLoad, BANNER_RETRY_MS)
                    }
                }
            )
        }

        UnityAdsManager.initialize(activity.applicationContext)
        handler.post(retryLoad)

        onDispose {
            disposed = true
            handler.removeCallbacksAndMessages(null)
            loadedBannerView?.let { view ->
                (view.parent as? ViewGroup)?.removeView(view)
                (view as? com.unity3d.services.banners.BannerView)?.destroy()
            }
            loadedBannerView = null
            loading = false
        }
    }

    val bannerView = loadedBannerView
    if (bannerView != null) {
        AndroidView(
            factory = { context ->
                FrameLayout(context).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    (bannerView.parent as? ViewGroup)?.removeView(bannerView)
                    addView(
                        bannerView,
                        FrameLayout.LayoutParams(320, 50, Gravity.CENTER)
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(with(density) { 50.toDp() })
        )
    }
}
