package com.example.core.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.core.audio.BackgroundMusicManager
import com.example.core.audio.SoundManager
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Natural, non-intrusive ad placement locations designed for Google Play Families compliance.
 * Strictly zero placements during active tracing, phonics games, or app launch.
 */
enum class AdPlacement {
    DAILY_SESSION_COMPLETED,
    PARENT_AREA_TRANSITION,
    NATURAL_IDLE_TRANSITION,
    PARENT_PREVIEW_TEST
}

sealed interface AdLoadState {
    data object Idle : AdLoadState
    data object Loading : AdLoadState
    data object Ready : AdLoadState
    data class Failed(val message: String) : AdLoadState
}

/**
 * Families-Compliant AdManager for Tiny Trails (COPPA & Google Play Designed for Families).
 *
 * Implements ONLY child-safe ad formats permitted by Google Play Families Policy:
 * 1. Interstitial Ads — shown exclusively at natural post-lesson transitions with a 3-minute
 *    cooldown, never interrupting active learning or gameplay.
 * 2. Native Advanced Ads — loaded with muted video & AdChoices overlay for clearly separated,
 *    distinctly labeled ("Ad") parent-safe containers.
 *
 * App Open Ads are intentionally NOT implemented because Google Play Families Policy prohibits
 * App Open Ads in child-directed apps.
 *
 * Performance & Reliability:
 * - Initializes Google Mobile Ads on a background IO coroutine on demand (never blocking app
 *   cold start or eagerly spinning up WebView on the ad-free Home screen).
 */
class AdManager private constructor(private val appContext: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val initStarted = AtomicBoolean(false)
    private val initCompleted = AtomicBoolean(false)
    private val pendingAfterInit = CopyOnWriteArrayList<() -> Unit>()

    private var currentActivityRef: WeakReference<Activity>? = null
    private var interstitialAd: InterstitialAd? = null
    private var isInterstitialLoading = false
    private var isInterstitialShowing = false
    private var lastAdShownTimestamp: Long = 0L

    private val _interstitialState = MutableStateFlow<AdLoadState>(AdLoadState.Idle)
    val interstitialState: StateFlow<AdLoadState> = _interstitialState.asStateFlow()

    private val _nativeAd = MutableStateFlow<NativeAd?>(null)
    val nativeAd: StateFlow<NativeAd?> = _nativeAd.asStateFlow()

    private val _nativeAdState = MutableStateFlow<AdLoadState>(AdLoadState.Idle)
    val nativeAdState: StateFlow<AdLoadState> = _nativeAdState.asStateFlow()

    private var isNativeLoading = false

    /**
     * Ensures Google Mobile Ads SDK is initialized on a background IO thread with mandatory
     * Families child-directed settings BEFORE any ad request is sent:
     * - Tag for Child-Directed Treatment (TFCD = TRUE)
     * - Tag for Under Age of Consent (TFUA = TRUE)
     * - Max Ad Content Rating = G (General Audiences / strictly family-safe)
     */
    fun initialize(onReady: (() -> Unit)? = null) {
        if (initCompleted.get()) {
            onReady?.let { mainHandler.post(it) }
            return
        }

        if (onReady != null) {
            pendingAfterInit.add(onReady)
        }

        if (!initStarted.compareAndSet(false, true)) return

        ioScope.launch {
            try {
                val configBuilder = RequestConfiguration.Builder()
                    .setTagForChildDirectedTreatment(
                        RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE
                    )
                    .setTagForUnderAgeOfConsent(
                        RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE
                    )
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)

                if (AdConfig.isTestMode) {
                    configBuilder.setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                } else if (AdConfig.isUsingGoogleSampleIds) {
                    Log.w(
                        TAG,
                        "Release build is still using Google sample test AdMob IDs. Replace release IDs in app/build.gradle.kts before Play Store publishing."
                    )
                }

                MobileAds.setRequestConfiguration(configBuilder.build())

                MobileAds.initialize(appContext) {
                    initCompleted.set(true)
                    Log.i(
                        TAG,
                        "Google Mobile Ads initialized [${AdConfig.modeBadgeLabel}] in strict Child-Directed (G-rated) mode."
                    )
                    val callbacks = pendingAfterInit.toList()
                    pendingAfterInit.clear()
                    mainHandler.post {
                        callbacks.forEach { it.invoke() }
                    }
                }
            } catch (e: Exception) {
                initStarted.set(false)
                pendingAfterInit.clear()
                Log.e(TAG, "Failed to initialize Google Mobile Ads SDK", e)
                _interstitialState.value = AdLoadState.Failed(e.localizedMessage ?: "SDK init error")
                _nativeAdState.value = AdLoadState.Failed(e.localizedMessage ?: "SDK init error")
            }
        }
    }

    fun attachActivity(activity: Activity) {
        currentActivityRef = WeakReference(activity)
    }

    fun detachActivity(activity: Activity) {
        if (currentActivityRef?.get() === activity) {
            currentActivityRef = null
        }
    }

    /**
     * Builds a strictly non-personalized AdRequest (`npa=1`) to pair with global TFCD/TFUA/G-rating.
     */
    private fun buildChildSafeAdRequest(): AdRequest {
        val nonPersonalizedExtras = Bundle().apply {
            putString("npa", "1")
        }
        return AdRequest.Builder()
            .addNetworkExtrasBundle(AdMobAdapter::class.java, nonPersonalizedExtras)
            .build()
    }

    /**
     * Preloads a child-safe Interstitial Ad in the background so post-lesson transitions stay smooth.
     */
    fun preloadInterstitial() {
        initialize {
            if (interstitialAd != null) {
                _interstitialState.value = AdLoadState.Ready
                return@initialize
            }
            if (isInterstitialLoading) return@initialize

            isInterstitialLoading = true
            _interstitialState.value = AdLoadState.Loading

            InterstitialAd.load(
                appContext,
                AdConfig.INTERSTITIAL_AD_UNIT_ID,
                buildChildSafeAdRequest(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        isInterstitialLoading = false
                        interstitialAd = ad
                        _interstitialState.value = AdLoadState.Ready
                        Log.i(TAG, "Child-safe Interstitial Ad loaded and ready.")
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isInterstitialLoading = false
                        interstitialAd = null
                        _interstitialState.value = AdLoadState.Failed(loadAdError.message)
                        Log.w(TAG, "Interstitial failed to load: ${loadAdError.message}")
                    }
                }
            )
        }
    }

    /**
     * Shows a child-safe Interstitial Ad at a natural transition if loaded and outside cooldown.
     * Guaranteed to invoke [onDismissed] even if skipped, offline, or failed so navigation never stalls.
     */
    fun showSafeTransitionAd(
        placement: AdPlacement,
        activity: Activity? = currentActivityRef?.get(),
        bypassCooldown: Boolean = (placement == AdPlacement.PARENT_PREVIEW_TEST),
        onDismissed: () -> Unit = {}
    ) {
        mainHandler.post {
            val allowBypass = bypassCooldown && AdConfig.showDeveloperTestControls
            val now = System.currentTimeMillis()
            if (!allowBypass && now - lastAdShownTimestamp < AdConfig.INTERSTITIAL_COOLDOWN_MS) {
                Log.d(TAG, "Interstitial skipped due to 3-min child-safe cooldown ($placement)")
                onDismissed()
                return@post
            }

            if (isInterstitialShowing) {
                onDismissed()
                return@post
            }

            val hostActivity = activity ?: currentActivityRef?.get()
            val readyAd = interstitialAd
            if (hostActivity == null || hostActivity.isFinishing || hostActivity.isDestroyed || readyAd == null) {
                Log.d(TAG, "Interstitial not ready for $placement; continuing smoothly and preloading.")
                preloadInterstitial()
                onDismissed()
                return@post
            }

            isInterstitialShowing = true
            interstitialAd = null
            _interstitialState.value = AdLoadState.Idle

            // Pause app audio cleanly before showing full-screen ad
            SoundManager.getInstance(appContext).stopSpeaking()
            BackgroundMusicManager.getInstance(appContext).stop()

            readyAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    lastAdShownTimestamp = System.currentTimeMillis()
                    Log.i(TAG, "Child-safe Interstitial shown at placement: $placement")
                }

                override fun onAdDismissedFullScreenContent() {
                    isInterstitialShowing = false
                    BackgroundMusicManager.getInstance(appContext).start()
                    preloadInterstitial()
                    onDismissed()
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    isInterstitialShowing = false
                    Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                    BackgroundMusicManager.getInstance(appContext).start()
                    preloadInterstitial()
                    onDismissed()
                }
            }

            try {
                readyAd.show(hostActivity)
            } catch (e: Exception) {
                isInterstitialShowing = false
                Log.e(TAG, "Exception showing Interstitial Ad", e)
                BackgroundMusicManager.getInstance(appContext).start()
                preloadInterstitial()
                onDismissed()
            }
        }
    }

    /**
     * Loads a Families-safe Native Advanced Ad (video muted by default, AdChoices top-right).
     */
    fun loadNativeAd(forceRefresh: Boolean = false) {
        initialize {
            if (!forceRefresh && _nativeAd.value != null) {
                _nativeAdState.value = AdLoadState.Ready
                return@initialize
            }
            if (isNativeLoading) return@initialize

            isNativeLoading = true
            _nativeAdState.value = AdLoadState.Loading

            val videoOptions = VideoOptions.Builder()
                .setStartMuted(true)
                .build()

            val adOptions = NativeAdOptions.Builder()
                .setVideoOptions(videoOptions)
                .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                .setRequestMultipleImages(false)
                .build()

            val adLoader = AdLoader.Builder(appContext, AdConfig.NATIVE_ADVANCED_AD_UNIT_ID)
                .forNativeAd { loadedNativeAd ->
                    isNativeLoading = false
                    val previous = _nativeAd.value
                    _nativeAd.value = loadedNativeAd
                    _nativeAdState.value = AdLoadState.Ready
                    previous?.destroy()
                    Log.i(TAG, "Child-safe Native Advanced Ad loaded.")
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isNativeLoading = false
                        _nativeAdState.value = AdLoadState.Failed(loadAdError.message)
                        Log.w(TAG, "Native Advanced Ad failed to load: ${loadAdError.message}")
                    }
                })
                .withNativeAdOptions(adOptions)
                .build()

            adLoader.loadAd(buildChildSafeAdRequest())
        }
    }

    fun getCooldownRemainingSeconds(): Int {
        val elapsed = System.currentTimeMillis() - lastAdShownTimestamp
        val remaining = (AdConfig.INTERSTITIAL_COOLDOWN_MS - elapsed).coerceAtLeast(0L)
        return (remaining / 1000L).toInt()
    }

    fun destroyNativeAd() {
        mainHandler.post {
            _nativeAd.value?.destroy()
            _nativeAd.value = null
            _nativeAdState.value = AdLoadState.Idle
        }
    }

    companion object {
        private const val TAG = "AdManager"

        @Volatile
        private var INSTANCE: AdManager? = null

        fun getInstance(context: Context): AdManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
