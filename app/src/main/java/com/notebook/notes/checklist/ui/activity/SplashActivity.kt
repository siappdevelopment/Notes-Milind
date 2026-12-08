package com.notebook.notes.checklist.ui.activity

import com.notebook.notes.checklist.helper.AppEvents
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Base64
import java.security.MessageDigest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.postDelayed
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.firebase.messaging.FirebaseMessaging
import com.notebook.notes.checklist.Advertisement.ADSMainClass
import com.notebook.notes.checklist.Advertisement.ADSUtilitis
import com.notebook.notes.checklist.Advertisement.activity.BActivity
import com.notebook.notes.checklist.flow.FlowManager
import com.notebook.notes.checklist.flow.OnboardingManager
import com.notebook.notes.checklist.flow.PermissionManager
import com.notebook.notes.checklist.flow.RemoteConfigManager
import com.notebook.notes.checklist.flow.SessionManager
import com.notebook.notes.checklist.helper.NotePasswordManager
import com.notebook.notes.checklist.helper.PreferenceHelper
import com.notebook.notes.checklist.iap.BillingConstants
import com.notebook.notes.checklist.iap.PremiumManager
import com.notebook.notes.checklist.ui.uninstall.ConfirmUninstallActivity
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.lifecycleScope
import com.notebook.notes.checklist.R
import com.ads.module.ads.NotesAd
import com.ads.module.billing.AppPurchase
import com.ads.module.funtion.AdCallback
import com.notebook.notes.checklist.Advertisement.ADSConsentManager
import com.notebook.notes.checklist.ads.AdRemoteConfig
import com.notebook.notes.checklist.ads.AdsManager
import com.notebook.notes.checklist.ads.inter_splash
import com.notebook.notes.checklist.ads.AppSharedPref
import com.notebook.notes.checklist.iap.model.PurchaseEvent
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.restorePurchasesWith
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Continues after [BActivity] ads bootstrap. Flow Remote Config is already cached in
 * [RemoteConfigManager] by BActivity's single fetchAndActivate — this screen only
 * builds [FlowManager] and navigates (splash permissions → screen_flow).
 */
@AndroidEntryPoint
class SplashActivity : BActivity() {

    @Inject
    lateinit var preferenceHelper: PreferenceHelper

    @Inject
    lateinit var passwordManager: NotePasswordManager

    @Inject
    lateinit var remoteConfigManager: RemoteConfigManager

    @Inject
    lateinit var flowManager: FlowManager

    @Inject
    lateinit var onboardingManager: OnboardingManager

    /** True only for a genuine cold start, not rotation / recreation (see [onCreate]). */
    private var isColdLaunch = false

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var sessionManager: SessionManager

    @Inject
    lateinit var premiumManager: PremiumManager

    @Inject
    lateinit var appSharedPref: AppSharedPref

    private var pendingSplashPermissions: List<String> = emptyList()
    private var splashPermissionIndex = 0
    private var hasStartedAppFlow = false

    private val splashPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val lastPermission = pendingSplashPermissions.getOrNull(splashPermissionIndex - 1)
            when (lastPermission) {
                Manifest.permission.POST_NOTIFICATIONS -> {
                    ADSUtilitis.trackScreen(this, "Notification_Allow")
                    AppEvents.log(
                        this,
                        if (granted) "post_notification_granted" else "post_notifications_cancelled"
                    )
                    if (granted) com.notebook.notes.checklist.notification.QuickNotification.refresh(this)
                }
            }
            // Continue regardless of allow / deny.
            requestNextSplashPermission()
        }

    private val verifyPasswordLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            flowManager.next(this)
        } else {
            finish()
        }
    }

    /** Logs the Facebook key hash of the key this APK is signed with (logcat tag "KeyHash:"). */
    @Suppress("DEPRECATION")
    private fun logKeyHash() {
        try {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            for (signature in info.signatures ?: return) {
                val md = MessageDigest.getInstance("SHA")
                md.update(signature.toByteArray())
                Log.d("KeyHash:", Base64.encodeToString(md.digest(), Base64.DEFAULT))
            }
        } catch (e: Exception) {
            Log.w("KeyHash:", "Could not read key hash", e)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        isColdLaunch = savedInstanceState == null
        // BActivity: layout + ads remote config → consent → Paywall-identical restore → ads → initActivity()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) AppEvents.log(this, "splash_view")

        logKeyHash()
        applyFullscreenEdgeToEdge()
        fcmtoken()

    }

    override fun initActivity() {
        if (hasStartedAppFlow) return
        hasStartedAppFlow = true

        applyFullscreenEdgeToEdge()
        ADSMainClass.updateConsecutiveStreak(this)
        ADSMainClass.initAppContext(this)

        bootstrapFlow()
    }

    /** Called once Remote Config is loaded: preload ads that later screens only render. Add new preloads here. */
    override fun preloadAds() {
        try {
            AdsManager.loadNativeLanguage(this, appSharedPref.firstLanguage, R.layout.layout_native_language)
            AdsManager.loadNativeOnboarding1(this, appSharedPref.firstOnBoarding, R.layout.layout_native_onboarding)
            AdsManager.loadInterOnboarding(this)
        } catch (e: Exception) {
            Log.w("SplashActivity", "Onboarding ad preload failed", e)
        }
    }

    override fun onResume() {
        super.onResume()
        applyFullscreenEdgeToEdge()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyFullscreenEdgeToEdge()
    }

    /**
     * Restore already ran in [BActivity] before ads, using the same [PremiumManager.restorePurchases]
     * path as PaywallActivity. Wait here only so the screen flow is built from the settled Boolean
     * ([PremiumManager.isPurchaseRestoreChecked] / [PremiumManager.isPremium]).
     */
    private fun bootstrapFlow() {

        lifecycleScope.launch {
            val synced = premiumManager.awaitInitialSync()
            if (isFinishing || isDestroyed) return@launch
            Log.d(
                "SplashActivity",
                "Entitlement settled=$synced " +
                    "premium=${premiumManager.isPremium()} " +
                    "restoreChecked=${premiumManager.isPurchaseRestoreChecked()}",
            )
            continueBootstrapFlow()
        }
    }

    private fun continueBootstrapFlow() {
        // BActivity already fetched RC and cached flow keys — never fetch again here.
        remoteConfigManager.ensureCached()
        if (isFromUninstallShortcut) {
            // Shortcut entry: ads/config are ready, so route to the uninstall flow instead of the normal screen flow.
            startActivity(Intent(this, ConfirmUninstallActivity::class.java))
            finish()
            return
        }
        // Session count is incremented in MyApplication on foreground (before Splash reaches here).
        try {
            ADSUtilitis.trackScreen(this, "Session_Increment")
            com.notebook.notes.checklist.helper.LaunchEventTracker.onColdStart(this)
        } catch (_: Exception) {
            // analytics must never block startup
        }
        decideOnboardingForThisLaunch()
        flowManager.buildFlow(remoteConfigManager.getFlowConfig())

        val splashMode = remoteConfigManager.getSplashPermissionMode()
        val needed = permissionManager.splashPermissionsToRequest(splashMode)
            .filter { permission ->
                ContextCompat.checkSelfPermission(this, permission) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        Log.d(
            "SplashActivity",
            "RC flow=${remoteConfigManager.getScreenFlow()} " +
                "splashMode=$splashMode onboarding=${remoteConfigManager.getOnboardingCount()} " +
                "paywall=${remoteConfigManager.shouldShowPaywallAfterOnboarding()} " +
                "sessionInterval=${remoteConfigManager.getPaywallSessionInterval()} " +
                "session=${sessionManager.getTotalSessionCount()} requesting=$needed"
        )
        if (needed.isEmpty()) {
            showSplashInterThenStartFlow()
        } else {
            pendingSplashPermissions = needed
            splashPermissionIndex = 0
            requestNextSplashPermission()
        }
    }


    private var splashInterHandled = false
    private var flowStarted = false

    override fun onSplashInterDone() {
        if (isFromUninstallShortcut) super.onSplashInterDone() else startFlowOnce()
    }

    private fun startFlowOnce() {
        if (flowStarted || isFinishing || isDestroyed) return
        flowStarted = true
        flowManager.start(this)
    }

    /**
     * Splash permissions are done (accepted or denied): show `inter_splash` if it can load, then start the
     * screen flow. Any reason it cannot show (disabled, no consent, offline, premium, no fill, timeout)
     * goes straight to the flow.
     */
    private fun showSplashInterThenStartFlow() {
        if (splashInterHandled) return
        splashInterHandled = true
        val config = AdRemoteConfig.inter_splash
        val canShow = config.isEnable &&
            ADSConsentManager.canRequestAds(this) &&
            ADSUtilitis.IsNetworkConnected(this) &&
            !AppPurchase.getInstance().isPurchased(this)
        Log.d("SplashInter", "after permissions: isEnable=${config.isEnable} canShow=$canShow id=${config.id}")
        if (!canShow) {
            startFlowOnce()
            return
        }
        NotesAd.getInstance().loadSplashInterstitialAds(
            this, config.id, SPLASH_INTER_TIMEOUT_MS, 0, object : AdCallback() {
                override fun onNextAction() {
                    super.onNextAction()
                    startFlowOnce()
                }
            })
    }

    /**
     * Decides once per real cold launch whether onboarding is due. Rotation and Activity recreation
     * (savedInstanceState != null) are not launches, so they neither decide nor count.
     */
    private fun decideOnboardingForThisLaunch() {
        if (!isColdLaunch) return
        val due = onboardingManager.shouldShowOnboarding()
        flowManager.onboardingDueThisLaunch = due
        // A launch that shows onboarding is not a "normal" launch; completing it resets the counter.
        if (!due) onboardingManager.recordNormalLaunch()
    }

    private fun requestNextSplashPermission() {
        if (splashPermissionIndex >= pendingSplashPermissions.size) {
            showSplashInterThenStartFlow()
            return
        }
        val permission = pendingSplashPermissions[splashPermissionIndex++]
        if (permission == Manifest.permission.POST_NOTIFICATIONS &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            requestNextSplashPermission()
            return
        }
        splashPermissionLauncher.launch(permission)
    }

    /** Draws content under status/nav/cutout and hides system bars (swipe to reveal). */
    private fun applyFullscreenEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val SPLASH_INTER_TIMEOUT_MS = 8000L
    }

    fun fcmtoken(){
        FirebaseMessaging.getInstance().token
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val token = task.result
                    Log.e("FCM_TOKEN", "Startup FCM Token: $token")
                } else {
                    Log.e(
                        "FCM_TOKEN", "Startup FCM Token fetch failed", task.exception
                    )
                }
            }
    }
}
