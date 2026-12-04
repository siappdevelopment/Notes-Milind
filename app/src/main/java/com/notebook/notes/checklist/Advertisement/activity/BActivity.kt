package com.notebook.notes.checklist.Advertisement.activity

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope


import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.notebook.notes.checklist.Advertisement.ADSAppManage
import com.notebook.notes.checklist.Advertisement.ADSAppStarting
import com.notebook.notes.checklist.Advertisement.ADSMainClass
import com.notebook.notes.checklist.Advertisement.ADSUtilitis
import com.notebook.notes.checklist.Advertisement.ManegeUtilsView
import com.notebook.notes.checklist.R
import com.notebook.notes.checklist.Advertisement.ADSConsentManager
import com.notebook.notes.checklist.Advertisement.AESHelper
import com.notebook.notes.checklist.BuildConfig
import android.os.CountDownTimer
import com.ads.module.admob.AppOpenManager
import com.ads.module.ads.NotesAd
import com.ads.module.billing.AppPurchase
import com.ads.module.funtion.AdCallback
import com.notebook.notes.checklist.ads.inter_splash_uninstall
import com.notebook.notes.checklist.ads.open_resume
import com.notebook.notes.checklist.ads.AdDayFilter
import com.notebook.notes.checklist.ads.AppOpenDailyLimit
import com.notebook.notes.checklist.ads.AdRemoteConfig
import com.notebook.notes.checklist.ads.AppConstants
import com.notebook.notes.checklist.ads.AppLinksConfigApplier
import com.notebook.notes.checklist.ads.ReferrerStore
import com.notebook.notes.checklist.ads.RemoteConfigUtils
import com.notebook.notes.checklist.ads.UserType
import com.notebook.notes.checklist.ads.UserTypeConfig
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import com.notebook.notes.checklist.flow.RemoteConfigEntryPoint
import com.notebook.notes.checklist.flow.RemoteConfigManager
import com.notebook.notes.checklist.iap.PremiumManager
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

open class BActivity : AppCompatActivity() {

    /** Called after ads remote-config / consent / splash app-open finish. */
    open fun initActivity() {}

    /**
     * The safety net in [onResume] showed a splash inter that finished loading while the app was in the
     * background (the SDK never reports that case itself). Default: continue the startup.
     */
    protected open fun onSplashInterDone() = app_next_screen_showing()

    /** True when launched from the long-press uninstall shortcut (see UninstallShortcutManager). */
    protected val isFromUninstallShortcut: Boolean
        get() = intent?.getStringExtra(AppConstants.FROM_SHORTCUT) == AppConstants.ACTION_OPEN_UNINSTALL

    override fun onCreate(savedInstanceState: Bundle?) {
        ADSMainClass.initAppContext(applicationContext)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        // Fetch FCM Token immediately on startup
        FirebaseMessaging.getInstance().token
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val token = task.result
                    Log.d("FCM_TOKEN", "Startup FCM Token: $token")
                } else {
                    Log.e(
                        "FCM_TOKEN",
                        "Startup FCM Token fetch failed",
                        task.exception
                    )
                }
            }
        FirebaseApp.initializeApp(this)
        ADSAppManage.FastStart = true
        ADSAppStarting.ADSIsShowing = false
        ADSAppManage.AppStartingScreenOpen = false

        ManegeUtilsView.isUtilsManege(this)
//         val original = "AppVersion_"
//        val encrypted = AESHelper.encrypt("hngldvbgtyhnmjui",original)
//        val decrypted = AESHelper.decrypt("hngldvbgtyhnmjui","U2FsdGVkX19OHZJG6rf+ca+YFZm+Zgiq6B99COPmDHo=" ?: "")

//        Log.d("ddddd", "Encrypted: $encrypted")
//        Log.d("ddddd", "Decrypted: $decrypted")


        showing_to_all_data()
        //Key Hash
        try {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            for (signature in info.signatures!!) {
                val md = MessageDigest.getInstance("SHA")
                md.update(signature.toByteArray())
            }
        } catch (e: PackageManager.NameNotFoundException) {
        } catch (e: NoSuchAlgorithmException) {
        }
    }

    override fun onResume() {
        super.onResume()
        // Safety net: if the splash interstitial was dismissed or failed while we were away, move on.
        NotesAd.getInstance().onCheckShowSplashWhenFail(this, object : AdCallback() {
            override fun onNextAction() {
                super.onNextAction()
                onSplashInterDone()
            }
        }, 1000)
    }

    private var getConfigSuccess = false
    private val remoteConfigHandled = AtomicBoolean(false)

    /** Splash-time hook: preload any ads that later screens will show. Runs after [AdRemoteConfig] is loaded. */
    protected open fun preloadAds() {}

    /**
     * Splash remote config, same flow as the AdLogic template: [RemoteConfigUtils] sets defaults and
     * fetches once, consent runs, then a countdown waits for the fetch (or the hard cap) before
     * [checkRemoteConfigResult] loads [AdRemoteConfig] and preloads ads.
     */
    private var splashT0 = 0L
    private fun splashLog(step: String) =
        Log.d("SplashTiming", "+${android.os.SystemClock.elapsedRealtime() - splashT0}ms  $step")

    private fun showing_to_all_data() {
        splashT0 = android.os.SystemClock.elapsedRealtime()
        // 1) Install referrer first (max 2s; instant when already saved) -> user type is known.
        // 2) Only then fetch Remote Config, so the paid_user / normal_user block is picked from a known type.
        // Consent runs meanwhile; the countdown below waits for the fetch.
        splashLog("install referrer check")
        ReferrerStore(this).resolve {
            val (type, reason) = UserTypeConfig.detect(ReferrerStore(this).value)
            Log.d("UserType", "referrer checked first -> $type ($reason); now fetching remote config")
            splashLog("referrer done ($type), remote config init")
            RemoteConfigUtils.init(
                this,
                object : RemoteConfigUtils.Listener {
                    override fun loadSuccess() {
                        splashLog("remote config fetch done")
                        getConfigSuccess = true
                    }
                },
                flowRemoteConfigManager().buildMergedDefaultsMap()
            )
        }
        continueAfterConsent { loadingRemoteConfig() }
    }

    private fun loadingRemoteConfig() {
        object : CountDownTimer(AppConstants.DEFAULT_TIME_SPLASH, 100) {
            override fun onTick(millisUntilFinished: Long) {
                if (getConfigSuccess && millisUntilFinished < AppConstants.DEFAULT_LIMIT_TIME_SPLASH) {
                    checkRemoteConfigResult()
                    cancel()
                }
            }

            override fun onFinish() {
                if (!getConfigSuccess) {
                    checkRemoteConfigResult()
                }
            }
        }.start()
    }

    private fun checkRemoteConfigResult() {
        if (!remoteConfigHandled.compareAndSet(false, true) || isFinishing || isDestroyed) return
        splashLog("checkRemoteConfigResult (config applied, ads preload starts)")
        val referrer = ReferrerStore(this).value
        val (userType, reason) = UserTypeConfig.detect(referrer)
        val rawJson = RemoteConfigUtils.getAdRemoteConfig()
        val adsJson = UserTypeConfig.resolve(rawJson, userType)
        val blockFound = try {
            JSONObject(rawJson).has(if (userType == UserType.PAID) UserTypeConfig.KEY_PAID else UserTypeConfig.KEY_NORMAL)
        } catch (e: Exception) { false }
        Log.d("UserType", "referrer='$referrer' -> $userType ($reason), block in JSON=$blockFound")
        splashLog("user type=$userType")
        AdRemoteConfig.initialize(this, adsJson)
        AdDayFilter.applyInterInterval(this, AdRemoteConfig.getInstance().interIntervalByDay)
        AppLinksConfigApplier.apply(this, adsJson)
        // Same master switch for the legacy ads, which gate on getAds_Free() rather than AdUnitConfig.
        ADSMainClass.initAppContext(this)
        ADSMainClass.setRemoteAdsBlocker(!AdRemoteConfig.getInstance().adsEnabled)
        try {
            // Flow keys (e.g. onboarding_repeat_count) may sit inside the ads JSON; this also falls
            // back to separate Remote Config parameters and then the XML defaults per key.
            flowRemoteConfigManager().cacheFromAdsJson(JSONObject(adsJson))
        } catch (e: Exception) {
            flowRemoteConfigManager().cacheXmlDefaultsOnly()
        }
        applyOpenResume()
        preloadAds()

        // Normal launches show inter_splash later, after the Splash permission step (SplashActivity).
        // Only the uninstall shortcut keeps the early inter, because it skips the normal flow.
        if (!isFromUninstallShortcut) {
            app_next_screen_showing()
            return
        }
        val splashInter = AdRemoteConfig.inter_splash_uninstall
        Log.d(
            "SplashInter",
            "isEnable=${splashInter.isEnable} canRequestAds=${ADSConsentManager.canRequestAds(this)} " +
                "network=${ADSUtilitis.IsNetworkConnected(this)} " +
                "purchased=${AppPurchase.getInstance().isPurchased(this)} id=${splashInter.id}"
        )
        if (splashInter.isEnable && ADSConsentManager.canRequestAds(this) && ADSUtilitis.IsNetworkConnected(this) &&
            !AppPurchase.getInstance().isPurchased(this)
        ) {
            NotesAd.getInstance().loadSplashInterstitialAds(
                this, splashInter.id, 30000, 5000, object : AdCallback() {
                    override fun onNextAction() {
                        super.onNextAction()
                        app_next_screen_showing()
                    }
                })
        } else {
            app_next_screen_showing()
        }
    }

    /**
     * App Open (resume) ad from the live `open_resume` config: gives the SDK its ad unit id (GlobalApp leaves it
     * empty) and switches it on only when the unit is enabled and ads may be requested.
     */
    private fun applyOpenResume() {
        val config = AdRemoteConfig.open_resume
        val manager = AppOpenManager.getInstance()
        val enabled = config.isEnable &&
            config.id.isNotBlank() &&
            !ADSMainClass.getAds_Free() &&
            ADSConsentManager.canRequestAds(this) &&
            NotesAd.getInstance().getShouldDisplayInterOnboarding(config.enableUaCheck)
        // The SDK still fetches on every activity resume whatever the switch says, so a disabled unit
        // gets a blank id: no request is made without consent / when the unit is off.
        manager.setAppResumeAdId(if (enabled) config.id else "")
        // Daily cap `app_open_count`: only reached on a real background->foreground open (cold start/splash are excluded).
        val appContext = applicationContext
        manager.setResumeGate {
            AppPurchase.getInstance().isPurchased(appContext) ||
                AppOpenDailyLimit.tryConsume(appContext, AdRemoteConfig.getInstance().appOpenCount)
        }
        if (enabled) manager.enableAppResume() else manager.disableAppResume()
        Log.d("OpenResume", "enabled=$enabled isEnable=${config.isEnable} id=${config.id}")
    }

    /**
     * Resolves [RemoteConfigManager] without requiring @AndroidEntryPoint on this base Activity.
     */
    private fun flowRemoteConfigManager(): RemoteConfigManager {
        return EntryPointAccessors.fromApplication(
            applicationContext,
            RemoteConfigEntryPoint::class.java
        ).remoteConfigManager()
    }

    private fun premiumManager(): PremiumManager {
        return EntryPointAccessors.fromApplication(
            applicationContext,
            RemoteConfigEntryPoint::class.java
        ).premiumManager()
    }

    private fun continueAfterConsent(action: () -> Unit) {
        if (isFinishing || isDestroyed) return

        val showFormOnSplash = ADSMainClass.isConsentOnSplash()
//        Log.d(
//            "ADSConsentManager",
//            "Splash consent screen=${ADSMainClass.getConsentScreenShow()}, showForm=$showFormOnSplash"
//        )

        ADSConsentManager.gatherConsent(this, showFormOnSplash) { formShown ->
            if (isFinishing || isDestroyed) return@gatherConsent
            splashLog("consent done (formShown=$formShown)")

            if (showFormOnSplash) {
                if (formShown) {
                    ADSMainClass.setConsentPendingOnLanguage(false)
                } else if (ADSConsentManager.shouldRetryConsentOnLanguage(this)) {
                    ADSMainClass.setConsentPendingOnLanguage(true)
//                    Log.d(
//                        "ADSConsentManager",
//                        "Consent not shown on splash — will retry on language screen"
//                    )
                }
            }

            awaitPremiumThen { proceedAfterConsentGathered(action) }
        }
    }

    /**
     * Holds the ads bootstrap until Splash has run the same restore path as PaywallActivity.
     *
     * Boolean [PremiumManager.isPurchaseRestoreChecked] is false on a fresh install / reinstall.
     * Until it flips, MobileAds init and the splash app-open ad must not treat the user as free.
     */
    private fun awaitPremiumThen(action: () -> Unit) {
        // No network means no restore is possible, so waiting would only stall the splash.
        if (!ADSUtilitis.IsNetworkConnected(this)) {
            action()
            return
        }
        // The restore is a network call that can stall for many seconds; never hold the splash longer
        // than PREMIUM_WAIT_CAP_MS. The restore keeps running and still applies ads-free when it lands.
        val proceeded = AtomicBoolean(false)
        val proceedOnce = {
            if (proceeded.compareAndSet(false, true)) action()
        }
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed && !proceeded.get()) {
                splashLog("premium restore TIMEOUT (${PREMIUM_WAIT_CAP_MS}ms) -> continuing splash")
                proceedOnce()
            }
        }, PREMIUM_WAIT_CAP_MS)
        lifecycleScope.launch {
            val manager = premiumManager()
            // Wait for Application configure + CustomerInfo fetch readiness.
            manager.awaitInitialSync()
            if (isFinishing || isDestroyed) return@launch

            // Same condition as PaywallActivity.restorePurchase() — once per install.
            val isPremium = manager.restorePurchasesForSplash()
            if (isFinishing || isDestroyed) return@launch

            ADSMainClass.applyAdsFree()
            splashLog("premium restore done")
            Log.d(
                "Milind",
                "Splash restore gate: premium=$isPremium " +
                    "restoreChecked=${manager.isPurchaseRestoreChecked()} " +
                    "adsFree=${ADSMainClass.getAds_Free()}",
            )
            proceedOnce()
        }
    }

    private fun proceedAfterConsentGathered(action: () -> Unit) {
        if (ADSConsentManager.canRequestAds(this) && !ADSMainClass.getAds_Free()) {
            ADSAppManage.initializeMobileAdsIfNeeded(applicationContext) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        splashLog("MobileAds init done")
                        action()
                    }
                }
            }
        } else {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    splashLog("ads init skipped (no consent / ads-free)")
                    action()
                }
            }
        }
    }

    private companion object {
        const val PREMIUM_WAIT_CAP_MS = 4000L
    }

    private fun app_next_screen_showing() {
        ADSAppManage.AppStartingScreenOpen = true
        initActivity()
    }
}
