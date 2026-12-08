package com.notebook.notes.checklist.ads

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.MutableLiveData
import com.ads.module.R
import com.ads.module.ads.NotesAd
import com.ads.module.ads.wrapper.ApInterstitialAd
import com.ads.module.ads.wrapper.ApNativeAd
import com.ads.module.billing.AppPurchase
import com.ads.module.funtion.AdCallback
import com.ads.module.funtion.RewardCallback
import com.ads.module.util.AppConstant
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.rewarded.RewardItem
import com.google.android.gms.ads.rewarded.RewardedAd
import com.notebook.notes.checklist.Advertisement.ADSUtilitis
import com.notebook.notes.checklist.utils.ext.goneView
import timber.log.Timber

@SuppressLint("StaticFieldLeak")
object AdsManager {

    val nativeLanguageAdLive = MutableLiveData<ApNativeAd?>()
    val nativeLanguageClickAdLive = MutableLiveData<ApNativeAd?>()
    val nativeOnboarding1AdLive = MutableLiveData<ApNativeAd?>()
    val nativeOnboarding2AdLive = MutableLiveData<ApNativeAd?>()
    val nativeOnboarding3AdLive = MutableLiveData<ApNativeAd?>()
    val nativeAdOnBoardingFullLive = MutableLiveData<ApNativeAd?>()
    val nativeAdOnBoardingFull2Live = MutableLiveData<ApNativeAd?>()
    val nativeSurveyAdLive = MutableLiveData<ApNativeAd?>()
    val nativeConfirmUninstallAdLive = MutableLiveData<ApNativeAd?>()
    val nativeWelcomeAdLive = MutableLiveData<ApNativeAd?>()
    val nativePermissionAdLive = MutableLiveData<ApNativeAd?>()
    val nativeHomeAdLive = MutableLiveData<ApNativeAd?>()
    val nativeCreateNoteAdLive = MutableLiveData<ApNativeAd?>()
    val nativeDrawingAdLive = MutableLiveData<ApNativeAd?>()
    var interWelcomeAdLive = MutableLiveData<ApInterstitialAd?>()
    // Auto-resolve config for each loaded native ad
    private val adConfigMap = mutableMapOf<ApNativeAd, AdUnitConfig>()
    fun getAdConfig(ad: ApNativeAd): AdUnitConfig? = adConfigMap[ad]

    /** Lets [loadScreenAd] register the config a natively loaded ad belongs to, so its CTA/components apply. */
    internal fun rememberConfig(ad: ApNativeAd, config: AdUnitConfig) {
        adConfigMap[ad] = config
    }

    private var interSplashAd: ApInterstitialAd? = null
    private var interOnboarding: ApInterstitialAd? = null
    private var interOnboardingLoading = false
    private var interOnboardingWaiting = false
    private const val INTER_ONBOARDING_MAX_WAIT_MS = 5000L
    private const val INTER_ONBOARDING_POLL_MS = 150L

    private var rewardExample :RewardedAd? = null

    private fun loadNativeInternal(
        activity: Activity,
        config: AdUnitConfig,
        layoutRes: Int,
        liveData: MutableLiveData<ApNativeAd?>,
        shouldDisplay: Boolean = true,
    ) {
        if (!config.isEnable
            || AppPurchase.getInstance().isPurchased(activity)
            || !activity.isNetworkAvailable()
            || !shouldDisplay
        ) {
            liveData.postValue(null)
            return
        }
        NotesAd.getInstance()
            .loadNativeAdResultCallback(activity, config.id, layoutRes, object : AdCallback() {
                override fun onNativeAdLoaded(nativeAd: ApNativeAd) {
                    super.onNativeAdLoaded(nativeAd)
                    adConfigMap[nativeAd] = config
                    liveData.postValue(nativeAd)
                }

                override fun onAdFailedToLoad(adError: LoadAdError?) {
                    super.onAdFailedToLoad(adError)
                    Log.e("Milind", "onAdFailedToLoad: "+adError )
                    liveData.postValue(null)
                }
            })
    }

    fun loadNativeLanguage(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_language_1 else AdRemoteConfig.native_language_2
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeLanguageAdLive
        )
    }

    fun loadNativeLanguageClick(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_language_1_click else AdRemoteConfig.native_language_2_click
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeLanguageClickAdLive
        )
    }

    fun loadNativeOnboarding1(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_onboarding_1_1 else AdRemoteConfig.native_onboarding_2_1
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeOnboarding1AdLive
        )
    }

    fun loadNativeOnboarding2(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_onboarding_1_2 else AdRemoteConfig.native_onboarding_2_2
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeOnboarding2AdLive,
            NotesAd.getInstance().getShouldDisplayNativeOnboardingNormal2(config.enableUaCheck)
        )
    }

    fun loadNativeOnboarding3(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_onboarding_1_3 else AdRemoteConfig.native_onboarding_2_3
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeOnboarding3AdLive,
            NotesAd.getInstance().getShouldDisplayNativeOnboardingNormal2(config.enableUaCheck)
        )
    }

    fun loadNativeOnboardingFull(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_onboarding_fullscreen_1_3 else AdRemoteConfig.native_onboarding_fullscreen_2_3
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeAdOnBoardingFullLive,
            NotesAd.getInstance().getShouldDisplayNativeOnboardingFull1(config.enableUaCheck)
        )
    }

    fun loadNativeOnboardingFull2(activity: Activity, isFirst: Boolean, layoutRes: Int) {
        val config =
            if (isFirst) AdRemoteConfig.native_onboarding_fullscreen_1_4 else AdRemoteConfig.native_onboarding_fullscreen_2_4
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeAdOnBoardingFull2Live,
            NotesAd.getInstance().getShouldDisplayNativeOnboardingFull2(config.enableUaCheck)
        )
    }

    fun loadNativePermission(activity: Activity, layoutRes: Int) {
        val config = AdRemoteConfig.native_permission
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativePermissionAdLive,
            NotesAd.getInstance().getShouldDisplayNativePermission(config.enableUaCheck)
            )
    }

    fun loadNativeHome(activity: Activity, layoutRes: Int) {
        val config = AdRemoteConfig.home_screen.forNative()
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeHomeAdLive,
            NotesAd.getInstance().getShouldDisplayNativeHome(config.enableUaCheck)
        )
    }

    fun loadNativeCreateNote(activity: Activity, layoutRes: Int) {
        val config = AdRemoteConfig.create_note.forNative()
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeCreateNoteAdLive,
            NotesAd.getInstance().getShouldDisplayNativeHome(config.enableUaCheck)
        )
    }

    fun loadNativeDrawing(activity: Activity, layoutRes: Int) {
        val config = AdRemoteConfig.native_drawing
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeDrawingAdLive,
            NotesAd.getInstance().getShouldDisplayNativeHome(config.enableUaCheck)
        )
    }

    fun loadNativeSurvey(activity: Activity, layoutRes: Int) {
        loadNativeInternal(
            activity, AdRemoteConfig.native_survey, layoutRes, nativeSurveyAdLive,
            NotesAd.getInstance()
                .getShouldDisplayWidgetUninstall(AdRemoteConfig.native_survey.enableUaCheck)
        )
    }

    fun loadNativeConfirmUninstall(activity: Activity, layoutRes: Int) {
        loadNativeInternal(
            activity,
            AdRemoteConfig.native_confirm_uninstall,
            layoutRes,
            nativeConfirmUninstallAdLive,
            NotesAd.getInstance()
                .getShouldDisplayWidgetUninstall(AdRemoteConfig.native_confirm_uninstall.enableUaCheck)
        )
    }

    fun loadNativeWelcome(activity: Activity, layoutRes: Int) {
        loadNativeInternal(
            activity,
            AdRemoteConfig.native_welcome,
            layoutRes,
            nativeWelcomeAdLive,
            NotesAd.getInstance().getShouldDisplayNativeWelcomeBack(AdRemoteConfig.native_welcome.enableUaCheck)
        )
    }

    // ── Dashboard / Test helpers (ignore shouldDisplay) ──

    /** Debug builds: open the AdMob Ad Inspector once per process on Home. Set false to turn it off. */
    private const val AD_INSPECTOR_ON_HOME = true
    private var adInspectorShown = false

    /**
     * Logs (tag `MediationAdapters`) every mediation adapter compiled into the app, whatever the AdMob
     * account setup says, then the adapters AdMob actually initialized with their state. Debug builds only.
     */
    fun logMediationAdapters() {
        val known = mapOf(
            "Meta (Facebook)" to "com.google.ads.mediation.facebook.FacebookMediationAdapter",
            "AppLovin" to "com.google.ads.mediation.applovin.AppLovinMediationAdapter",
            "Liftoff (Vungle)" to "com.google.ads.mediation.vungle.VungleMediationAdapter",
            "Unity Ads" to "com.google.ads.mediation.unity.UnityMediationAdapter",
            "AdColony" to "com.jirbo.adcolony.AdColonyAdapter",
            "ironSource" to "com.google.ads.mediation.ironsource.IronSourceMediationAdapter",
            "Pangle" to "com.google.ads.mediation.pangle.PangleMediationAdapter",
            "Mintegral" to "com.google.ads.mediation.mintegral.MintegralMediationAdapter",
            "InMobi" to "com.google.ads.mediation.inmobi.InMobiAdapter",
            "Chartboost" to "com.google.ads.mediation.chartboost.ChartboostMediationAdapter",
            "DT Exchange (Fyber)" to "com.google.ads.mediation.fyber.FyberMediationAdapter"
        )
        known.forEach { (name, cls) ->
            val present = try { Class.forName(cls); true } catch (_: Throwable) { false }
            Timber.tag("MediationAdapters").d("%-20s %s", name, if (present) "IN APP" else "not in app")
        }
        try {
            com.google.android.gms.ads.MobileAds.getInitializationStatus()?.adapterStatusMap?.forEach { (cls, s) ->
                Timber.tag("MediationAdapters").d("initialized: $cls state=${s.initializationState} (${s.description})")
            }
        } catch (e: Throwable) {
            Timber.tag("MediationAdapters").w(e, "initialization status unavailable")
        }
    }

    /** Opens Google's Ad Inspector (mediation adapter status, ad requests/responses). Debug builds only. */
    fun openAdInspectorOnce(activity: Activity) {
        if (!com.notebook.notes.checklist.BuildConfig.DEBUG || !AD_INSPECTOR_ON_HOME || adInspectorShown) return
        adInspectorShown = true
        logMediationAdapters()
        com.google.android.gms.ads.MobileAds.openAdInspector(activity) { error ->
            Timber.tag("AdInspector").w("Ad Inspector closed/failed: ${error?.message}")
        }
    }

    /** Dedicated LiveData for customization preview – won't collide with real flows */
    val nativeDashboardPreviewLive = MutableLiveData<ApNativeAd?>()

    /**
     * Load a native ad for dashboard preview purposes.
     * Bypasses all shouldDisplay checks so it always loads.
     */
    fun loadNativeForDashboard(activity: Activity, configKey: String, layoutRes: Int) {
        val config = try {
            AdRemoteConfig.getInstance().ads[configKey]
                ?: AdUnitConfig(id = "", isEnable = false)
        } catch (_: Exception) {
            AdUnitConfig(id = "", isEnable = false)
        }
        // Force shouldDisplay = true to bypass SDK limits
        loadNativeInternal(
            activity,
            config,
            layoutRes,
            nativeDashboardPreviewLive,
            shouldDisplay = true
        )
    }

    /** Load native language ad for dashboard – ignores shouldDisplay */
    fun loadNativeLanguageForDashboard(activity: Activity, layoutRes: Int) {
        loadNativeForDashboard(activity, "native_language_1", layoutRes)
    }

    /** Load native onboarding full for dashboard – ignores shouldDisplay */
    fun loadNativeFullForDashboard(activity: Activity, layoutRes: Int) {
        loadNativeForDashboard(activity, "native_onboarding_fullscreen_1_3", layoutRes)
    }

    fun loadInterOnboarding(context: Context, ignoreLimit: Boolean = false) {
        val config = AdRemoteConfig.inter_onboarding
        Timber.tag("InterOnboarding").d(
            "load: isEnable=${config.isEnable} purchased=${AppPurchase.getInstance().isPurchased(context)} " +
                "uaCheck=${config.enableUaCheck} shouldDisplay=${NotesAd.getInstance().getShouldDisplayInterOnboarding(config.enableUaCheck)} id=${config.id}"
        )
        if (!config.isEnable
            || AppPurchase.getInstance().isPurchased(context)
            || (!ignoreLimit && !NotesAd.getInstance().getShouldDisplayInterOnboarding(config.enableUaCheck))
        ) {
            interOnboarding = null
            return
        }
        interOnboardingLoading = true
        interOnboarding =
            NotesAd.getInstance().getInterstitialAds(context, config.id, object : AdCallback() {
                override fun onApInterstitialLoad(apInterstitialAd: ApInterstitialAd?) {
                    super.onApInterstitialLoad(apInterstitialAd)
                    interOnboardingLoading = false
                }

                override fun onAdFailedToLoad(i: LoadAdError?) {
                    super.onAdFailedToLoad(i)
                    interOnboardingLoading = false
                }
            })
    }

    /**
     * Shows `inter_onboarding`, then calls [onAction] once. Ready: show now. Still loading: loading dialog
     * and wait up to [INTER_ONBOARDING_MAX_WAIT_MS]. Not allowed, failed or never requested: [onAction] at once.
     */
    fun showInterOnboarding(context: Context, ignoreLimit: Boolean = false, onAction: () -> Unit) {
        val interstitial = interOnboarding
        val allowed = interstitial != null &&
            !AppPurchase.getInstance().isPurchased(context) &&
            (ignoreLimit || NotesAd.getInstance().getShouldDisplayInterOnboarding(AdRemoteConfig.inter_onboarding.enableUaCheck))
        if (!allowed || interstitial == null) {
        Timber.tag("InterOnboarding").d(
            "show: ad=${interstitial != null} ready=${interstitial?.isReady} loading=$interOnboardingLoading allowed=$allowed"
        )
            onAction()
            return
        }
        if (interstitial.isReady) {
            forceShowInterOnboarding(context, interstitial, onAction)
            return
        }
        if (!interOnboardingLoading) {
            onAction()
            return
        }
        if (interOnboardingWaiting) return
        interOnboardingWaiting = true
        ADSUtilitis.MassageBoxFull(context)
        val handler = Handler(Looper.getMainLooper())
        val startedAt = SystemClock.elapsedRealtime()
        handler.post(object : Runnable {
            override fun run() {
                val gone = (context as? Activity)?.let { it.isFinishing || it.isDestroyed } == true
                val waitedOut = SystemClock.elapsedRealtime() - startedAt >= INTER_ONBOARDING_MAX_WAIT_MS
                when {
                    gone -> {
                        interOnboardingWaiting = false
                        ADSUtilitis.MassageBoxFullDismiss()
                    }
                    interstitial.isReady -> {
                        interOnboardingWaiting = false
                        ADSUtilitis.MassageBoxFullDismiss()
                        forceShowInterOnboarding(context, interstitial, onAction)
                    }
                    waitedOut || !interOnboardingLoading -> {
                        interOnboardingWaiting = false
                        ADSUtilitis.MassageBoxFullDismiss()
                        onAction()
                    }
                    else -> handler.postDelayed(this, INTER_ONBOARDING_POLL_MS)
                }
            }
        })
    }

    private fun forceShowInterOnboarding(context: Context, interstitial: ApInterstitialAd, onAction: () -> Unit) {
        // Onboarding inter ignores the day-wise gap: lift it for this one call only.
        val adConfig = NotesAd.getInstance().adConfig
        val gap = adConfig.intervalInterstitialAd
        adConfig.intervalInterstitialAd = 0
        try {
            NotesAd.getInstance()
                .forceShowInterstitial(context, interstitial, object : AdCallback() {
                    override fun onNextAction() {
                        super.onNextAction()
                        onAction()
                    }
                }, true)
        } finally {
            adConfig.intervalInterstitialAd = gap
        }
    }

    private var interHome: ApInterstitialAd? = null

    fun loadInterHome(context: Context) {
        val config = AdRemoteConfig.inter_home
        if (!config.isEnable || !InterGate.isEnabled(InterType.CLICK) || AppPurchase.getInstance().isPurchased(context)) {
            interHome = null
            return
        }
        interHome = NotesAd.getInstance().getInterstitialAds(context, config.id, object : AdCallback() {})
    }

    /** Click inter: switch `inter_open_enabled`, own day-wise gap and own timer. */
    fun showInterHome(context: Context, onAction: () -> Unit) =
        showTypedInter(context, InterType.CLICK, interHome, onAction)

    private var interOpen: ApInterstitialAd? = null
    private var interBack: ApInterstitialAd? = null

    fun loadInterOpen(context: Context) {
        interOpen = loadTypedInter(context, InterType.OPEN, AdRemoteConfig.inter_screen_open, interOpen)
    }

    fun loadInterBack(context: Context) {
        interBack = loadTypedInter(context, InterType.BACK, AdRemoteConfig.inter_back, interBack)
    }

    /** Screen-open inter: own switch (`inter_open_enabled`), gap (`inter_open_interval_by_day`) and timer. */
    fun showInterOpen(context: Context, onAction: () -> Unit) =
        showTypedInter(context, InterType.OPEN, interOpen, onAction)

    /** Back inter: own switch (`inter_back_enabled`), gap (`inter_back_interval_by_day`) and timer. */
    fun showInterBack(context: Context, screenKey: String? = null, onAction: () -> Unit) =
        showTypedInter(context, InterType.BACK, interBack, onAction, screenKey)

    private fun loadTypedInter(
        context: Context,
        type: InterType,
        config: AdUnitConfig,
        current: ApInterstitialAd?
    ): ApInterstitialAd? {
        if (!config.isEnable || !InterGate.isEnabled(type) || AppPurchase.getInstance().isPurchased(context)) return null
        if (current?.isReady == true) return current
        return NotesAd.getInstance().getInterstitialAds(context, config.id, object : AdCallback() {})
    }

    private fun showTypedInter(
        context: Context,
        type: InterType,
        interstitial: ApInterstitialAd?,
        onAction: () -> Unit,
        screenKey: String? = null
    ) {
        if (interstitial == null || !interstitial.isReady ||
            AppPurchase.getInstance().isPurchased(context) ||
            !InterGate.canShow(context, type, screenKey = screenKey)
        ) {
            android.util.Log.d(
                "InterGate",
                "$type skipped: loaded=${interstitial != null}, ready=${interstitial?.isReady}, " +
                    "purchased=${AppPurchase.getInstance().isPurchased(context)}, " +
                    "switchOn=${InterGate.isEnabled(type)}, gapPassed=${InterGate.canShow(context, type, screenKey = screenKey)}"
            )
            onAction()
            return
        }
        android.util.Log.d("InterGate", "$type showing (screen=$screenKey)")
        // The type's own gap was checked above, so lift the SDK's shared gap for this one call only.
        val adConfig = NotesAd.getInstance().adConfig
        val gap = adConfig.intervalInterstitialAd
        adConfig.intervalInterstitialAd = 0
        try {
            InterGate.markShown(context, type)
            NotesAd.getInstance()
                .forceShowInterstitial(context, interstitial, object : AdCallback() {
                    override fun onNextAction() {
                        super.onNextAction()
                        onAction()
                    }
                }, true)
        } finally {
            adConfig.intervalInterstitialAd = gap
        }
    }

    fun loadInterWelcome(context: Context, ignoreLimit: Boolean = false) {
        val cached = interWelcomeAdLive.value?.takeIf { it.isReady }
        val request = MutableLiveData<ApInterstitialAd?>()
        interWelcomeAdLive = request
        fun emit(ad: ApInterstitialAd?) {
            request.value = ad
        }
        val config = AdRemoteConfig.inter_welcome
        if (!config.isEnable
            || AppPurchase.getInstance().isPurchased(context)
            || (!ignoreLimit && !NotesAd.getInstance()
                .getShouldDisplayInterWelcomeBack(config.enableUaCheck))
        ) {
            emit(null)
            return
        }
        if (cached != null) {
            emit(cached)
            return
        }
        var loaded: ApInterstitialAd? = null
        loaded = NotesAd.getInstance().getInterstitialAds(context, config.id, object : AdCallback() {
            override fun onApInterstitialLoad(apInterstitialAd: ApInterstitialAd?) {
                super.onApInterstitialLoad(apInterstitialAd)
                emit(apInterstitialAd ?: loaded)
            }

            override fun onAdFailedToLoad(adError: LoadAdError?) {
                super.onAdFailedToLoad(adError)
                emit(null)
            }
        })
        if (loaded?.isReady == true) emit(loaded)
    }

    fun showInterWelcome(context: Context, ignoreLimit: Boolean = false, onAction: () -> Unit) {
        val interstitial = interWelcomeAdLive.value
        val allowShow = ignoreLimit || NotesAd.getInstance()
            .getShouldDisplayInterWelcomeBack(AdRemoteConfig.inter_welcome.enableUaCheck)
        if (interstitial != null && interstitial.isReady && !AppPurchase.getInstance()
                .isPurchased(context) && allowShow
        ) {
            // Welcome inter is exempt from the day-wise gap: lift it for this one call only.
            val adConfig = NotesAd.getInstance().adConfig
            val gap = adConfig.intervalInterstitialAd
            adConfig.intervalInterstitialAd = 0
            try {
                NotesAd.getInstance()
                    .forceShowInterstitial(context, interstitial, object : AdCallback() {
                        override fun onNextAction() {
                            super.onNextAction()
                            interWelcomeAdLive = MutableLiveData()
                            onAction()
                        }
                    }, false)
            } finally {
                adConfig.intervalInterstitialAd = gap
            }
        } else {
            onAction()
        }
    }

    fun loadAndShowReward(
        activity: Activity,
        onSuccess: () -> Unit,
        onFailed: () -> Unit
    ) {
        if (AdRemoteConfig.reward_example.isEnable.not() || AppPurchase.getInstance()
                .isPurchased(activity)
        ) {
            onFailed()
            return
        }

        ADSUtilitis.MassageBoxFull(activity)
        NotesAd.getInstance().initRewardAds(
            activity,
            AdRemoteConfig.reward_example.id,
            object : AdCallback() {
                override fun onRewardAdLoaded(rewardedAd: RewardedAd?) {
                    super.onRewardAdLoaded(rewardedAd)
                    ADSUtilitis.MassageBoxFullDismiss()
                    rewardExample = rewardedAd

                    var isEarn = false
                    NotesAd.getInstance().showRewardAds(
                        activity,
                        rewardExample,
                        object : RewardCallback {
                            override fun onUserEarnedReward(var1: RewardItem?) {
                                isEarn = true
                                rewardExample = null
                            }

                            override fun onRewardedAdClosed() {
                                if (isEarn) onSuccess()
                                else onFailed()
                            }

                            override fun onRewardedAdFailedToShow(codeError: Int) {
                                rewardExample = null
                                onFailed()
                            }

                            override fun onAdClicked() {

                            }
                        }
                    )
                }

                override fun onAdFailedToLoad(i: LoadAdError?) {
                    super.onAdFailedToLoad(i)
                    ADSUtilitis.MassageBoxFullDismiss()
                    onFailed()
                }
            }
        )
    }

    fun loadBanner(
        activity: AppCompatActivity,
        adUnitConfig: AdUnitConfig,
        frAds: FrameLayout,
        isCollapse: Boolean,
    ) {
        if (adUnitConfig.isEnable) {
            removeBannerView(activity, frAds)
            if (isCollapse) NotesAd.getInstance().loadCollapsibleBanner(
                activity,
                adUnitConfig.id,
                AppConstant.CollapsibleGravity.BOTTOM,
                object : AdCallback() {
                    override fun onAdFailedToLoad(i: LoadAdError?) {
                        super.onAdFailedToLoad(i)
                        frAds.goneView()
                        Timber.tag("AdsManager_Banner")
                            .d("Load banner on ${activity.javaClass.simpleName} failed by : ${i?.message}")
                    }
                })
            else NotesAd.getInstance()
                .loadBanner(activity, adUnitConfig.id, object : AdCallback() {
                    override fun onAdFailedToLoad(i: LoadAdError?) {
                        super.onAdFailedToLoad(i)
                        frAds.goneView()
                        Timber.tag("AdsManager_Banner")
                            .d("Load banner on ${activity.javaClass.simpleName} failed by : ${i?.message}")
                    }
                })
        } else {
            frAds.removeAllViews()
            frAds.goneView()
        }
    }

    @SuppressLint("InflateParams")
    private fun removeBannerView(activity: Activity, frAds: FrameLayout) {
        try {
            val container = frAds.findViewById<FrameLayout>(R.id.banner_container)
            if (container != null) {
                for (i in 0 until container.childCount) {
                    val view = container.getChildAt(i)
                    if (view is AdView) {
                        view.destroy()
                        container.removeView(view)
                    }
                }
            }
            val shimmerFrameLayout = LayoutInflater.from(activity)
                .inflate(R.layout.layout_banner_control, null)
            frAds.removeAllViews()
            frAds.addView(shimmerFrameLayout)
        } catch (_: Exception) {
        }
    }

    fun clearAll() {
        nativeLanguageAdLive.postValue(null)
        nativeLanguageClickAdLive.postValue(null)
        nativeOnboarding1AdLive.postValue(null)
        nativeOnboarding2AdLive.postValue(null)
        nativeOnboarding3AdLive.postValue(null)
        nativeAdOnBoardingFullLive.postValue(null)
        nativeSurveyAdLive.postValue(null)
        nativeConfirmUninstallAdLive.postValue(null)
        nativeWelcomeAdLive.postValue(null)
        interWelcomeAdLive = MutableLiveData()
        interSplashAd = null
        interOnboarding = null
    }

    private fun Context.isNetworkAvailable(): Boolean {
        val connectivityManager =
            getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } else {
            @Suppress("DEPRECATION")
            connectivityManager.activeNetworkInfo?.isConnectedOrConnecting == true
        }
    }
}
