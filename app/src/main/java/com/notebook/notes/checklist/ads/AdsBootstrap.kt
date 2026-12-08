package com.notebook.notes.checklist.ads

import android.app.Activity
import com.notebook.notes.checklist.notification.QuickNotification
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.ads.module.admob.AppOpenManager
import com.ads.module.ads.NotesAd
import com.ads.module.billing.AppPurchase
import com.notebook.notes.checklist.Advertisement.ADSAppManage
import com.notebook.notes.checklist.Advertisement.ADSConsentManager
import com.notebook.notes.checklist.Advertisement.ADSMainClass
import com.notebook.notes.checklist.flow.RemoteConfigEntryPoint
import com.notebook.notes.checklist.flow.RemoteConfigManager
import dagger.hilt.android.EntryPointAccessors
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ads start-up shared by every entry point. Splash runs the full flow and calls [markReady]. A launch
 * that skips Splash (launcher shortcut, widget) has no live Remote Config, consent or MobileAds yet, so
 * its screens call [whenReady]: the first call runs a light version of the same steps once per process
 * (referrer -> RC fetch -> consent without a form -> MobileAds), then all waiting screens load their ads.
 */
object AdsBootstrap {
    private const val TAG = "AdsBootstrap"
    private const val FETCH_CAP_MS = 8_000L

    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var started = false
    private val waiting = mutableListOf<Pair<Activity, () -> Unit>>()

    /** True once the config is loaded and ads are set up (Splash or the light bootstrap). */
    fun isReady(): Boolean = ready

    /** Runs [onReady] now when ads are set up, otherwise after the light bootstrap finished. Main thread only. */
    fun whenReady(activity: Activity, onReady: () -> Unit) {
        if (ready) {
            onReady()
            return
        }
        waiting.add(activity to onReady)
        if (started) return
        started = true
        Log.d(TAG, "no Splash bootstrap yet -> running light ads bootstrap")
        ReferrerStore(activity).resolve { fetchConfig(activity) }
    }

    /** Called by Splash once its own flow loaded the config and initialised ads. */
    fun markReady() {
        ready = true
        flush()
    }

    private fun flush() {
        val run = waiting.toList()
        waiting.clear()
        run.forEach { (activity, action) ->
            if (!activity.isFinishing && !activity.isDestroyed) action()
        }
    }

    private fun alive(): Activity? = waiting.map { it.first }.lastOrNull { !it.isFinishing && !it.isDestroyed }

    private fun abort(reason: String) {
        Log.w(TAG, "bootstrap stopped: $reason (will retry on next screen)")
        started = false
        waiting.clear()
    }

    private fun fetchConfig(activity: Activity) {
        val appContext = activity.applicationContext
        val next = AtomicBoolean(false)
        val afterFetch = {
            if (next.compareAndSet(false, true)) {
                val alive = alive()
                if (alive == null) abort("screens closed") else gatherConsent(alive)
            }
        }
        RemoteConfigUtils.init(
            appContext,
            object : RemoteConfigUtils.Listener {
                override fun loadSuccess() {
                    Log.d(TAG, "remote config fetched")
                    afterFetch()
                }
            },
            flowManager(appContext).buildMergedDefaultsMap()
        )
        main.postDelayed({ afterFetch() }, FETCH_CAP_MS)
    }

    private fun gatherConsent(activity: Activity) {
        // No form here: the Splash flow owns the consent screen; this only reads the stored choice.
        ADSConsentManager.gatherConsent(activity, false) {
            applyConfig(activity.applicationContext)
            ADSMainClass.applyAdsFree()
            val appContext = activity.applicationContext
            if (ADSConsentManager.canRequestAds(appContext) && !ADSMainClass.getAds_Free()) {
                ADSAppManage.initializeMobileAdsIfNeeded(appContext) { main.post { finish() } }
            } else {
                finish()
            }
        }
    }

    private fun finish() {
        Log.d(TAG, "light ads bootstrap done")
        markReady()
    }

    private fun flowManager(context: Context): RemoteConfigManager =
        EntryPointAccessors.fromApplication(context, RemoteConfigEntryPoint::class.java).remoteConfigManager()

    /**
     * Picks the user's block of the live JSON and applies it everywhere (AdRemoteConfig, day interval,
     * links, master switch, flow keys, app open). Shared by Splash and the light bootstrap.
     * Returns the resolved ads JSON.
     */
    fun applyConfig(context: Context): String {
        val referrer = ReferrerStore(context).value
        val (userType, reason) = UserTypeConfig.detect(referrer)
        val rawJson = RemoteConfigUtils.getAdRemoteConfig()
        val adsJson = UserTypeConfig.resolve(rawJson, userType)
        val blockFound = try {
            JSONObject(rawJson).has(if (userType == UserType.PAID) UserTypeConfig.KEY_PAID else UserTypeConfig.KEY_NORMAL)
        } catch (e: Exception) {
            false
        }
        Log.d("UserType", "referrer='$referrer' -> $userType ($reason), block in JSON=$blockFound")
        AdRemoteConfig.initialize(context, adsJson)
        // Shared SDK gap (splash / onboarding inters) follows the open interval; click and back keep their own.
        AdDayFilter.applyInterInterval(context, AdRemoteConfig.getInstance().interOpenIntervalByDay)
        AppLinksConfigApplier.apply(context, adsJson)
        // Same master switch for the legacy ads, which gate on getAds_Free() rather than AdUnitConfig.
        ADSMainClass.initAppContext(context)
        ADSMainClass.setRemoteAdsBlocker(!AdRemoteConfig.getInstance().adsEnabled)
        try {
            // Flow keys (e.g. onboarding_repeat_count) may sit inside the ads JSON; this also falls
            // back to separate Remote Config parameters and then the XML defaults per key.
            flowManager(context).cacheFromAdsJson(JSONObject(adsJson))
        } catch (e: Exception) {
            flowManager(context).cacheXmlDefaultsOnly()
        }
        applyOpenResume(context)
        // `quick_notification_enabled` (missing = on) switches the quick-actions notification.
        val quickEnabled = try {
            JSONObject(adsJson).optBoolean(QuickNotification.KEY_ENABLED, true)
        } catch (e: Exception) {
            true
        }
        QuickNotification.setEnabled(context, quickEnabled)
        return adsJson
    }

    /**
     * App Open (resume) ad from the live `open_resume` config: gives the SDK its ad unit id (GlobalApp leaves it
     * empty) and switches it on only when the unit is enabled and ads may be requested.
     */
    private fun applyOpenResume(context: Context) {
        val config = AdRemoteConfig.open_resume
        val manager = AppOpenManager.getInstance()
        val enabled = config.isEnable &&
            config.id.isNotBlank() &&
            !ADSMainClass.getAds_Free() &&
            ADSConsentManager.canRequestAds(context) &&
            NotesAd.getInstance().getShouldDisplayInterOnboarding(config.enableUaCheck)
        // The SDK still fetches on every activity resume whatever the switch says, so a disabled unit
        // gets a blank id: no request is made without consent / when the unit is off.
        manager.setAppResumeAdId(if (enabled) config.id else "")
        // Daily cap `app_open_count`: only reached on a real background->foreground open (cold start/splash are excluded).
        val appContext = context.applicationContext
        manager.setResumeGate {
            AppPurchase.getInstance().isPurchased(appContext) ||
                AppOpenDailyLimit.tryConsume(appContext, AdRemoteConfig.getInstance().appOpenCount)
        }
        if (enabled) manager.enableAppResume() else manager.disableAppResume()
        Log.d("OpenResume", "enabled=$enabled isEnable=${config.isEnable} id=${config.id}")
    }
}
