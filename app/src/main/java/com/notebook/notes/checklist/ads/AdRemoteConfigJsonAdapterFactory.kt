package com.notebook.notes.checklist.ads

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.notebook.notes.checklist.di.GlobalApp
import timber.log.Timber
import java.lang.reflect.Type
import java.util.Locale

private const val KEY_APP_OPEN_COUNT = "app_open_count"
private const val KEY_INTER_OPEN_ENABLED = "inter_open_enabled"
private const val KEY_INTER_BACK_ENABLED = "inter_back_enabled"
/** `inter_back_<screen>_enabled`; the global `inter_back_enabled` has no screen part so it never matches. */
private val SCREEN_BACK_KEY = Regex("^inter_back_(.+)_enabled$")

class AdRemoteConfigJsonAdapterFactory : JsonAdapter.Factory {
    override fun create(type: Type, annotations: MutableSet<out Annotation>, moshi: Moshi): JsonAdapter<*>? {
        if (Types.getRawType(type) != AdRemoteConfig::class.java) {
            return null
        }
        val mapType: Type = Types.newParameterizedType(
            Map::class.java,
            String::class.java,
            AdUnitConfig::class.java
        )
        val mapAdapter: JsonAdapter<Map<String, AdUnitConfig>> =
            moshi.adapter<Map<String, AdUnitConfig>>(mapType).lenient()
        return object : JsonAdapter<AdRemoteConfig>() {
            override fun fromJson(reader: JsonReader): AdRemoteConfig {
                reader.isLenient = true
                if (reader.peek() == JsonReader.Token.NULL) {
                    reader.nextNull<Unit>()
                    return AdRemoteConfig()
                }
                val adsMap = mutableMapOf<String, AdUnitConfig>()
                var adsEnabled = true
                var adsByDay: Map<String, List<String>> = emptyMap()
                var appOpenCount: Int? = null
                var interOpenIntervalByDay: Map<String, Int> = emptyMap()
                var interBackIntervalByDay: Map<String, Int> = emptyMap()
                var interOpenEnabled = true
                var interBackEnabled = true
                val interBackByScreen = mutableMapOf<String, Boolean>()
                reader.beginObject()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    // Flow settings such as `onboarding_repeat_count` sit beside the ad units as plain
                    // values; only objects are ad units, so skip the rest instead of failing the parse.
                    if (key == AdDayFilter.KEY_ADS_BY_DAY) {
                        adsByDay = readAdsByDay(reader)
                    } else if (key == KEY_APP_OPEN_COUNT) {
                        // Only a non-negative number counts; anything else means "no limit".
                        appOpenCount = if (reader.peek() == JsonReader.Token.NUMBER) {
                            reader.nextDouble().toInt().takeIf { it >= 0 }
                        } else {
                            reader.skipValue()
                            null
                        }
                    } else if (key == AdDayFilter.KEY_INTER_OPEN_INTERVAL_BY_DAY) {
                        interOpenIntervalByDay = readIntervalByDay(reader)
                    } else if (key == AdDayFilter.KEY_INTER_BACK_INTERVAL_BY_DAY) {
                        interBackIntervalByDay = readIntervalByDay(reader)
                    } else if (key == KEY_INTER_OPEN_ENABLED && reader.peek() == JsonReader.Token.BOOLEAN) {
                        interOpenEnabled = reader.nextBoolean()
                    } else if (SCREEN_BACK_KEY.matches(key) && reader.peek() == JsonReader.Token.BOOLEAN) {
                        interBackByScreen[SCREEN_BACK_KEY.matchEntire(key)!!.groupValues[1]] = reader.nextBoolean()
                    } else if (key == KEY_INTER_BACK_ENABLED && reader.peek() == JsonReader.Token.BOOLEAN) {
                        interBackEnabled = reader.nextBoolean()
                    } else if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        adsMap[key] = readAdUnitConfig(reader)
                    } else if (key == AdRemoteConfig.KEY_ADS_ENABLED && reader.peek() == JsonReader.Token.BOOLEAN) {
                        adsEnabled = reader.nextBoolean()
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
                // Master switch: every unit is forced off, so no ad can load whatever its own isEnable says.
                var units = if (adsEnabled) adsMap else adsMap.mapValues { it.value.copy(isEnable = false) }
                // Day-wise whitelist: ads not listed for today (or "default") are switched off.
                if (adsEnabled && adsByDay.isNotEmpty()) {
                    val day = AdDayFilter.currentDay(GlobalApp.instance)
                    units = AdDayFilter.apply(units, adsByDay, day)
                    Timber.d("ads_by_day: day=%d, enabled units=%s", day, units.filterValues { it.isEnable }.keys)
                }
                return AdRemoteConfig(
                    ads = units,
                    adsEnabled = adsEnabled,
                    adsByDay = adsByDay,
                    appOpenCount = appOpenCount,
                    interOpenIntervalByDay = interOpenIntervalByDay,
                    interBackIntervalByDay = interBackIntervalByDay,
                    interOpenEnabled = interOpenEnabled,
                    interBackEnabled = interBackEnabled,
                    interBackByScreen = interBackByScreen
                )
            }

            /** Reads `{ "1": 300, "default": 120 }` (seconds); non-number entries are skipped, not fatal. */
            private fun readIntervalByDay(reader: JsonReader): Map<String, Int> {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    return emptyMap()
                }
                val result = mutableMapOf<String, Int>()
                reader.beginObject()
                while (reader.hasNext()) {
                    val day = reader.nextName()
                    if (reader.peek() == JsonReader.Token.NUMBER) {
                        result[day] = reader.nextDouble().toInt().coerceAtLeast(0)
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
                return result
            }

            /** Reads `{ "1": ["key", ...], "default": [...] }`; bad entries are skipped, not fatal. */
            private fun readAdsByDay(reader: JsonReader): Map<String, List<String>> {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    return emptyMap()
                }
                val result = mutableMapOf<String, List<String>>()
                reader.beginObject()
                while (reader.hasNext()) {
                    val day = reader.nextName()
                    if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                        val keys = mutableListOf<String>()
                        reader.beginArray()
                        while (reader.hasNext()) {
                            if (reader.peek() == JsonReader.Token.STRING) keys.add(reader.nextString()) else reader.skipValue()
                        }
                        reader.endArray()
                        result[day] = keys
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
                return result
            }

            override fun toJson(writer: JsonWriter, value: AdRemoteConfig?) {
                if (value == null) {
                    writer.nullValue()
                    return
                }
                mapAdapter.toJson(writer, value.ads)
            }

            private fun readAdUnitConfig(reader: JsonReader): AdUnitConfig {
                var id = ""
                var isEnable = false
                var enableUaCheck = false
                var reloadIntervalSeconds: Int? = null
                var colorCTA = "default"
                var heightCTA = 45
                var positionCTA = "BOTTOM"
                var components: List<String> = listOf("icon_headline", "body", "media", "cta")
                var type = "native"
                var bannerId = ""
                var nativeId = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "id" -> id = reader.nextString()
                        "isEnable" -> isEnable = reader.nextBoolean()
                        "enable_ua_check" -> enableUaCheck = reader.nextBoolean()
                        "reloadIntervalSeconds" -> reloadIntervalSeconds = reader.nextInt()
                        "colorCTA" -> colorCTA = safeNextString(reader, "default")
                        "heightCTA" -> heightCTA = readHeightValue(reader)
                        "positionCTA" -> positionCTA = safeNextString(reader, "BOTTOM").uppercase(Locale.US)
                        "components" -> components = readComponentsList(reader)
                        "type" -> type = safeNextString(reader, "native").lowercase(Locale.US)
                        "bannerId" -> bannerId = safeNextString(reader, "")
                        "nativeId" -> nativeId = safeNextString(reader, "")
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                return AdUnitConfig(
                    id = id,
                    isEnable = isEnable,
                    enableUaCheck = enableUaCheck,
                    reloadIntervalSeconds = reloadIntervalSeconds,
                    colorCTA = colorCTA,
                    heightCTA = heightCTA,
                    positionCTA = positionCTA,
                    components = components,
                    type = type,
                    bannerId = bannerId,
                    nativeId = nativeId
                )
            }

            private fun readComponentsList(reader: JsonReader): List<String> {
                val list = mutableListOf<String>()
                if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonReader.Token.STRING) {
                            list.add(reader.nextString())
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                } else {
                    reader.skipValue()
                }
                return list.ifEmpty { listOf("icon_headline", "body", "media", "cta") }
            }

            private fun readHeightValue(reader: JsonReader): Int {
                return when (reader.peek()) {
                    JsonReader.Token.NUMBER -> reader.nextInt()
                    JsonReader.Token.STRING -> {
                        val value = reader.nextString()
                        if (value.equals("default", ignoreCase = true)) 40 else value.toIntOrNull() ?: 40
                    }
                    JsonReader.Token.NULL -> {
                        reader.nextNull<Unit>()
                        40
                    }
                    else -> {
                        reader.skipValue()
                        40
                    }
                }
            }

            private fun safeNextString(reader: JsonReader, fallback: String): String {
                return when (reader.peek()) {
                    JsonReader.Token.STRING -> reader.nextString()
                    JsonReader.Token.NULL -> {
                        reader.nextNull<Unit>()
                        fallback
                    }
                    else -> {
                        reader.skipValue()
                        fallback
                    }
                }
            }
        }
    }
}
