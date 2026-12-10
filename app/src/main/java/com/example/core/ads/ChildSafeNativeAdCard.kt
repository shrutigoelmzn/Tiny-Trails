package com.example.core.ads

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Google Play Families-Compliant Native Advanced Ad Card.
 *
 * Design safeguards for child apps:
 * - Clearly marked "ADVERTISEMENT • FAMILY-SAFE" header strip + inner "Ad" badge + Google AdChoices icon.
 * - Distinct outline border and visual separation from child learning cards and buttons.
 * - Intended exclusively for grown-up / non-gameplay spaces (Parent Insights, Settings footer).
 * - Collapses cleanly when no ad is loaded (never shows broken empty space).
 */
@Composable
fun ChildSafeNativeAdCard(
    modifier: Modifier = Modifier,
    testTagName: String = "families_native_ad_card"
) {
    val context = LocalContext.current
    val adManager = AdManager.getInstance(context)
    val loadedNativeAd by adManager.nativeAd.collectAsState()

    LaunchedEffect(Unit) {
        adManager.loadNativeAd()
    }

    val nativeAd = loadedNativeAd ?: return

    val headlineColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val ctaBgColor = MaterialTheme.colorScheme.primary.toArgb()
    val ctaTextColor = MaterialTheme.colorScheme.onPrimary.toArgb()

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Unmistakable top disclosure strip required for Families policy visual separation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ad_disclosure_header),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.ad_family_safe_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { viewContext ->
                    LayoutInflater.from(viewContext)
                        .inflate(R.layout.view_child_safe_native_ad, null, false) as NativeAdView
                },
                update = { adView ->
                    bindNativeAdToView(
                        adView = adView,
                        nativeAd = nativeAd,
                        headlineColor = headlineColor,
                        bodyColor = bodyColor,
                        ctaBgColor = ctaBgColor,
                        ctaTextColor = ctaTextColor
                    )
                }
            )
        }
    }
}

private fun bindNativeAdToView(
    adView: NativeAdView,
    nativeAd: NativeAd,
    headlineColor: Int,
    bodyColor: Int,
    ctaBgColor: Int,
    ctaTextColor: Int
) {
    val headlineView = adView.findViewById<TextView>(R.id.ad_headline)
    val bodyView = adView.findViewById<TextView>(R.id.ad_body)
    val ctaView = adView.findViewById<Button>(R.id.ad_call_to_action)
    val iconView = adView.findViewById<ImageView>(R.id.ad_app_icon)
    val advertiserView = adView.findViewById<TextView>(R.id.ad_advertiser)
    val mediaView = adView.findViewById<MediaView>(R.id.ad_media)

    adView.headlineView = headlineView
    adView.bodyView = bodyView
    adView.callToActionView = ctaView
    adView.iconView = iconView
    adView.advertiserView = advertiserView
    adView.mediaView = mediaView

    headlineView.text = nativeAd.headline.orEmpty()
    headlineView.setTextColor(headlineColor)

    val bodyText = nativeAd.body
    if (!bodyText.isNullOrBlank()) {
        bodyView.text = bodyText
        bodyView.setTextColor(bodyColor)
        bodyView.visibility = View.VISIBLE
    } else {
        bodyView.visibility = View.GONE
    }

    val advertiserText = nativeAd.advertiser
    if (!advertiserText.isNullOrBlank()) {
        advertiserView.text = advertiserText
        advertiserView.setTextColor(bodyColor)
        advertiserView.visibility = View.VISIBLE
    } else {
        advertiserView.visibility = View.GONE
    }

    val iconDrawable = nativeAd.icon?.drawable
    if (iconDrawable != null) {
        iconView.setImageDrawable(iconDrawable)
        iconView.visibility = View.VISIBLE
    } else {
        iconView.visibility = View.GONE
    }

    val mediaContent = nativeAd.mediaContent
    if (mediaContent != null && (mediaContent.hasVideoContent() || mediaContent.mainImage != null)) {
        mediaView.mediaContent = mediaContent
        mediaView.visibility = View.VISIBLE
    } else {
        mediaView.visibility = View.GONE
    }

    val ctaText = nativeAd.callToAction
    if (!ctaText.isNullOrBlank()) {
        ctaView.text = ctaText
        ctaView.setTextColor(ctaTextColor)
        ctaView.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24f * adView.resources.displayMetrics.density / 2f
            setColor(ctaBgColor)
        }
        ctaView.visibility = View.VISIBLE
    } else {
        ctaView.visibility = View.GONE
    }

    adView.setNativeAd(nativeAd)
}
