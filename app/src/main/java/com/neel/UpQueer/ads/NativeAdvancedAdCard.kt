package com.neel.UpQueer.ads

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.gms.ads.nativead.AdChoicesView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.neel.UpQueer.BuildConfig
import com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme

object NativeAdUnits {
    private const val TEST_NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
    private const val PROD_NEARBY_NATIVE_1 = "ca-app-pub-3724761765386923/8547643506"
    private const val PROD_NEARBY_NATIVE_2 = "ca-app-pub-3724761765386923/8512497836"
    private const val PROD_TAPS_NATIVE = "ca-app-pub-3724761765386923/4957230356"

    fun nearbyNativeUnit1(): String =
        if (BuildConfig.DEBUG) TEST_NATIVE_UNIT_ID else PROD_NEARBY_NATIVE_1

    fun nearbyNativeUnit2(): String =
        if (BuildConfig.DEBUG) TEST_NATIVE_UNIT_ID else PROD_NEARBY_NATIVE_2

    fun tapsNativeUnit(): String =
        if (BuildConfig.DEBUG) TEST_NATIVE_UNIT_ID else PROD_TAPS_NATIVE
}

@Composable
fun rememberNativeAd(adUnitId: String): NativeAd? {
    val context = LocalContext.current
    var nativeAd by remember(adUnitId) { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(context, adUnitId) {
        var disposed = false
        var loadedAd: NativeAd? = null
        val adLoader = AdLoader.Builder(context, adUnitId)
            .forNativeAd { ad ->
                if (disposed) {
                    ad.destroy()
                } else {
                    loadedAd?.destroy()
                    loadedAd = ad
                    nativeAd = ad
                }
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    // Collapse gracefully if unavailable
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().build())
            .build()

        adLoader.loadAd(AdRequest.Builder().build())

        onDispose {
            disposed = true
            loadedAd?.destroy()
            loadedAd = null
            nativeAd = null
        }
    }

    return nativeAd
}

@Composable
fun NativeAdvancedAdCard(
    nativeAd: NativeAd,
    modifier: Modifier = Modifier
) {
    val isBw = LocalIsMonochromeTheme.current
    val surfaceColor = if (isBw) androidx.compose.ui.graphics.Color(0xFF0A0A0A) else MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = if (isBw) androidx.compose.ui.graphics.Color(0xFF333333) else MaterialTheme.colorScheme.outline
    val headlineArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val bodyArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val ctaBgArgb = MaterialTheme.colorScheme.primary.toArgb()
    val ctaTextArgb = MaterialTheme.colorScheme.onPrimary.toArgb()
    val badgeBgArgb = if (isBw) Color.WHITE else MaterialTheme.colorScheme.primaryContainer.toArgb()
    val badgeTextArgb = if (isBw) Color.BLACK else MaterialTheme.colorScheme.onPrimaryContainer.toArgb()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        AndroidView(
            factory = { ctx -> buildNativeAdView(ctx) },
            update = { adView ->
                bindNativeAdView(
                    adView = adView,
                    nativeAd = nativeAd,
                    headlineArgb = headlineArgb,
                    bodyArgb = bodyArgb,
                    ctaBgArgb = ctaBgArgb,
                    ctaTextArgb = ctaTextArgb,
                    badgeBgArgb = badgeBgArgb,
                    badgeTextArgb = badgeTextArgb
                )
            },
            modifier = Modifier
                .fillMaxWidth()
        )
    }
}

private fun dp(context: Context, value: Int): Int =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics
    ).toInt()

private fun buildNativeAdView(context: Context): NativeAdView {
    val adView = NativeAdView(context).apply {
        clipChildren = true
        clipToPadding = true
        setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10))
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = true
        clipToPadding = true
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // Header row: Icon + [Ad badge + Headline + Body] + AdChoicesView
    val header = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    val iconView = ImageView(context).apply {
        id = View.generateViewId()
        scaleType = ImageView.ScaleType.CENTER_CROP
        layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)).apply {
            marginEnd = dp(context, 10)
        }
    }
    header.addView(iconView)

    val titleCol = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    val topLine = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val adBadge = TextView(context).apply {
        tag = "ad_badge"
        text = "Ad"
        textSize = 10f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(context, 5), dp(context, 1), dp(context, 5), dp(context, 1))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(context, 6)
        }
    }
    topLine.addView(adBadge)

    val headlineView = TextView(context).apply {
        id = View.generateViewId()
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }
    topLine.addView(headlineView)

    val adChoicesView = AdChoicesView(context).apply {
        id = View.generateViewId()
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginStart = dp(context, 6)
        }
    }
    topLine.addView(adChoicesView)

    titleCol.addView(topLine)

    val bodyView = TextView(context).apply {
        id = View.generateViewId()
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(context, 2)
        }
    }
    titleCol.addView(bodyView)
    header.addView(titleCol)
    root.addView(header)

    // MediaView (compact 140dp height)
    val mediaView = MediaView(context).apply {
        id = View.generateViewId()
        setImageScaleType(ImageView.ScaleType.FIT_CENTER)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(context, 140)
        ).apply {
            topMargin = dp(context, 8)
        }
    }
    root.addView(mediaView)

    // Call to Action Button
    val ctaButton = Button(context).apply {
        id = View.generateViewId()
        isAllCaps = false
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8))
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(context, 42)
        ).apply {
            topMargin = dp(context, 8)
        }
    }
    root.addView(ctaButton)

    adView.addView(root)
    adView.adChoicesView = adChoicesView
    adView.iconView = iconView
    adView.headlineView = headlineView
    adView.bodyView = bodyView
    adView.mediaView = mediaView
    adView.callToActionView = ctaButton
    return adView
}

private fun bindNativeAdView(
    adView: NativeAdView,
    nativeAd: NativeAd,
    headlineArgb: Int,
    bodyArgb: Int,
    ctaBgArgb: Int,
    ctaTextArgb: Int,
    badgeBgArgb: Int,
    badgeTextArgb: Int
) {
    val ctx = adView.context

    (adView.headlineView as? TextView)?.apply {
        text = nativeAd.headline.orEmpty()
        setTextColor(headlineArgb)
    }

    (adView.bodyView as? TextView)?.apply {
        val body = nativeAd.body
        visibility = if (body.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
        text = body.orEmpty()
        setTextColor(bodyArgb)
    }

    (adView.iconView as? ImageView)?.apply {
        val drawable = nativeAd.icon?.drawable
        visibility = if (drawable == null) android.view.View.GONE else android.view.View.VISIBLE
        setImageDrawable(drawable)
    }

    adView.findViewWithTag<TextView>("ad_badge")?.apply {
        setTextColor(badgeTextArgb)
        background = GradientDrawable().apply {
            setColor(badgeBgArgb)
            cornerRadius = dp(ctx, 4).toFloat()
        }
    }

    adView.mediaView?.apply {
        val hasMedia = nativeAd.mediaContent != null
        visibility = if (hasMedia) android.view.View.VISIBLE else android.view.View.GONE
        mediaContent = nativeAd.mediaContent
    }

    (adView.callToActionView as? Button)?.apply {
        val cta = nativeAd.callToAction
        visibility = if (cta.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
        text = cta.orEmpty()
        setTextColor(ctaTextArgb)
        background = GradientDrawable().apply {
            setColor(ctaBgArgb)
            cornerRadius = dp(ctx, 10).toFloat()
        }
    }

    if (adView.tag !== nativeAd) {
        adView.tag = nativeAd
        adView.setNativeAd(nativeAd)
        adView.post { adView.requestLayout() }
    }
}
