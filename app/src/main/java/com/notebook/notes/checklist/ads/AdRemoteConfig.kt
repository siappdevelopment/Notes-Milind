package com.notebook.notes.checklist.ads

import android.content.Context
import com.notebook.notes.checklist.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import timber.log.Timber
import java.io.InputStream

data class AdRemoteConfig(
    val ads: Map<String, AdUnitConfig> = emptyMap(),
    /** Master switch from the top-level `ads_enabled`; false disables every ad in the app. */
    val adsEnabled: Boolean = true,
    /** Parsed `ads_by_day` whitelist (day -> allowed ad keys); already applied to [ads]. */
    val adsByDay: Map<String, List<String>> = emptyMap(),
    /** `app_open_count`: max app open (resume) ads per day; null = no limit, 0 = off. */
    val appOpenCount: Int? = null,
    /** Parsed `inter_open_interval_by_day` (seconds between click and screen-open inter ads). */
    val interOpenIntervalByDay: Map<String, Int> = emptyMap(),
    /** Parsed `inter_back_interval_by_day` (seconds between back inter ads). */
    val interBackIntervalByDay: Map<String, Int> = emptyMap(),
    /** `inter_open_enabled` (click + open inters) / `inter_back_enabled`; a missing key counts as on. */
    val interOpenEnabled: Boolean = true,
    val interBackEnabled: Boolean = true,
    /**
     * Per-screen back inter switches: `inter_back_<screen>_enabled` (e.g. `inter_back_create_notes_enabled`)
     * keyed by `<screen>`. Screens listed in [BACK_SCREEN_KEYS] follow only their own key (missing = off),
     * not the global `inter_back_enabled`.
     */
    val interBackByScreen: Map<String, Boolean> = emptyMap()
) {
    companion object {
        const val KEY_ADS_ENABLED = "ads_enabled"
        private const val RELEASE_FILE_NAME = "ad_config.json"
        private const val DEBUG_FILE_NAME = "ad_config_debug.json"

        @Volatile
        private var instance: AdRemoteConfig? = null

        private val moshi: Moshi = Moshi.Builder()
            .add(AdRemoteConfigJsonAdapterFactory())
            .addLast(KotlinJsonAdapterFactory())
            .build()

        private val adapter = moshi.adapter(AdRemoteConfig::class.java)

        fun getInstance(): AdRemoteConfig {
            return instance ?: synchronized(this) {
                instance ?: throw IllegalStateException("AdRemoteConfig not initialized. Call initialize() first.")
            }
        }

        fun initialize(context: Context, json: String? = null) {
            synchronized(this) {
                // Live Remote Config JSON wins in every build; the bundled asset is only the fallback
                // (fetch failed / unparseable), the debug one in debug builds.
                val fallbackFile = if (BuildConfig.DEBUG) DEBUG_FILE_NAME else RELEASE_FILE_NAME
                instance = fromJsonOrAssets(context, json, fallbackFile)
            }
        }

        fun initializeFromAssets(context: Context) {
            synchronized(this) {
                val fileName = if (BuildConfig.DEBUG) DEBUG_FILE_NAME else RELEASE_FILE_NAME
                instance = fromAssets(context, fileName)
            }
        }

        fun initializeFromJson(json: String) {
            synchronized(this) {
                instance = fromJson(json)
            }
        }

        fun updateInstance(newConfig: AdRemoteConfig) {
            synchronized(this) {
                instance = newConfig
            }
        }

        fun isInitialized(): Boolean {
            return instance != null
        }

        fun reset() {
            synchronized(this) {
                instance = null
            }
        }

        private fun fromJson(json: String): AdRemoteConfig {
            return adapter.fromJson(json) ?: throw IllegalArgumentException("Invalid JSON")
        }

        private fun fromInputStream(inputStream: InputStream): AdRemoteConfig {
            return inputStream.bufferedReader().use { reader ->
                adapter.fromJson(reader.readText()) ?: throw IllegalArgumentException("Invalid JSON")
            }
        }

        private fun fromAssets(context: Context, fileName: String = RELEASE_FILE_NAME): AdRemoteConfig {
            return context.assets.open(fileName).use { inputStream ->
                fromInputStream(inputStream)
            }
        }

        fun fromRawResource(context: Context, resId: Int): AdRemoteConfig {
            return context.resources.openRawResource(resId).use { inputStream ->
                fromInputStream(inputStream)
            }
        }

        private fun fromJsonOrAssets(context: Context, json: String?, fileName: String = RELEASE_FILE_NAME): AdRemoteConfig {
            if (!json.isNullOrBlank()) {
                try {
                    return fromJson(json)
                } catch (e: Exception) {
                    // Fallback to assets if JSON parsing fails
                    android.util.Log.e("RemoteConfigUtils", "Firebase ad JSON could NOT be parsed -> using bundled asset instead: ${e.message}", e)
                }
            }
            return fromAssets(context, fileName)
        }

        fun fromInputStreamOrAssets(context: Context, inputStream: InputStream?, fileName: String = RELEASE_FILE_NAME): AdRemoteConfig {
            if (BuildConfig.DEBUG) {
                return fromAssets(context, DEBUG_FILE_NAME)
            }
            if (inputStream != null) {
                try {
                    return fromInputStream(inputStream)
                } catch (e: Exception) {
                    // Fallback to assets if InputStream parsing fails
                }
            }
            return fromAssets(context, fileName)
        }
    }

    private fun getAdUnit(key: String): AdUnitConfig {
        val adUnitConfig = ads[key]
        if (adUnitConfig == null) {
            Timber.w("Ad unit '%s' not found in configuration.", key)
            return AdUnitConfig(id = "", isEnable = false)
        }
        return adUnitConfig
    }

    val inter_splash: AdUnitConfig
        get() = getAdUnit("inter_splash")

    val inter_splash_uninstall: AdUnitConfig
        get() = getAdUnit("inter_splash_uninstall")

    val banner_splash: AdUnitConfig
        get() = getAdUnit("banner_splash")

    val banner_splash_uninstall: AdUnitConfig
        get() = getAdUnit("banner_splash_uninstall")

    val open_resume: AdUnitConfig
        get() = getAdUnit("open_resume")

    val native_language_1: AdUnitConfig
        get() = getAdUnit("native_language_1")

    val native_language_1_click: AdUnitConfig
        get() = getAdUnit("native_language_1_click")

    val native_language_2: AdUnitConfig
        get() = getAdUnit("native_language_2")

    val native_language_2_click: AdUnitConfig
        get() = getAdUnit("native_language_2_click")

    val native_onboarding_1_1: AdUnitConfig
        get() = getAdUnit("native_onboarding_1_1")

    val native_onboarding_2_1: AdUnitConfig
        get() = getAdUnit("native_onboarding_2_1")

    val native_onboarding_1_2: AdUnitConfig
        get() = getAdUnit("native_onboarding_1_2")

    val native_onboarding_2_2: AdUnitConfig
        get() = getAdUnit("native_onboarding_2_2")

    val native_onboarding_1_3: AdUnitConfig
        get() = getAdUnit("native_onboarding_1_3")

    val native_onboarding_2_3: AdUnitConfig
        get() = getAdUnit("native_onboarding_2_3")

    val native_onboarding_fullscreen_1_3: AdUnitConfig
        get() = getAdUnit("native_onboarding_fullscreen_1_3")

    val native_onboarding_fullscreen_2_3: AdUnitConfig
        get() = getAdUnit("native_onboarding_fullscreen_2_3")

    val native_onboarding_fullscreen_1_4: AdUnitConfig
        get() = getAdUnit("native_onboarding_fullscreen_1_4")

    val native_onboarding_fullscreen_2_4: AdUnitConfig
        get() = getAdUnit("native_onboarding_fullscreen_2_4")

    val native_permission: AdUnitConfig
        get() = getAdUnit("native_permission")

    val home_screen: AdUnitConfig
        get() = getAdUnit("home_screen")

    /** Create-note top ad; `type` is "native" or "banner". */
    val create_note: AdUnitConfig
        get() = getAdUnit("create_note")

    val native_drawing: AdUnitConfig
        get() = getAdUnit("native_drawing")

    val inter_bottom_nav: AdUnitConfig
        get() = getAdUnit("inter_bottom_nav")

    val inter_screen_open: AdUnitConfig
        get() = getAdUnit("inter_screen_open")

    val inter_home: AdUnitConfig
        get() = getAdUnit("inter_home")

    val inter_back: AdUnitConfig
        get() = getAdUnit("inter_back")

    val inter_onboarding: AdUnitConfig
        get() = getAdUnit("inter_onboarding")


    val native_survey: AdUnitConfig
        get() = getAdUnit("native_survey")

    val native_confirm_uninstall: AdUnitConfig
        get() = getAdUnit("native_confirm_uninstall")

    val native_welcome: AdUnitConfig
        get() = getAdUnit("native_welcome")

    val inter_welcome: AdUnitConfig
        get() = getAdUnit("inter_welcome")

    val reward_example: AdUnitConfig
        get() = getAdUnit("reward_example")

    /** Bottom ad of the Settings screen; `type` is "native" or "banner". */
    val setting_screen: AdUnitConfig
        get() = getAdUnit("setting_screen")

    /** Bottom ad of the Set Password screen; `type` is "native" or "banner". */
    val set_password_screen: AdUnitConfig
        get() = getAdUnit("set_password_screen")

    /** Bottom ad shared by the other secondary screens; `type` is "native" or "banner". */
    val other_screen: AdUnitConfig
        get() = getAdUnit("other_screen")
}
