package com.notebook.notes.checklist.ads

import org.json.JSONObject

enum class UserType { PAID, NORMAL }

/** Decides PAID / NORMAL from the Play install referrer and merges the matching RC block. */
object UserTypeConfig {
    const val KEY_PAID = "paid_user"
    const val KEY_NORMAL = "normal_user"
    private val PAID_UTM_SOURCES = setOf("apps.facebook.com", "apps.instagram.com", "marketing")

    /** PAID when the referrer has `gclid` or a paid `utm_source`; anything else (null, empty, organic) is NORMAL. */
    fun classify(referrer: String?): UserType = detect(referrer).first

    /**
     * Play gives the plain referrer (`gclid=abc`). A pasted Play Store link
     * (`...details?id=x&referrer=gclid%3Dabc`) is cut down to its `referrer` value and URL-decoded,
     * so a test link gives the same result as a real install.
     */
    private fun normalize(referrer: String?): String {
        var text = referrer.orEmpty().trim()
        if (text.contains("://")) {
            val value = text.substringAfter("?", "").split("&")
                .firstOrNull { it.startsWith("referrer=") }
                ?.substringAfter("referrer=")
            text = value ?: return ""
        }
        return try {
            java.net.URLDecoder.decode(text, "UTF-8")
        } catch (e: Exception) {
            text
        }
    }

    /** Same rule as [classify], plus the reason, so the log shows why a user is PAID or NORMAL. */
    fun detect(referrer: String?): Pair<UserType, String> {
        val params = normalize(referrer).split("&")
            .mapNotNull { it.split("=", limit = 2).takeIf { p -> p.size == 2 } }
            .associate { it[0] to it[1] }
        return when {
            "gclid" in params -> UserType.PAID to "gclid found (Google Ads)"
            params["utm_source"] in PAID_UTM_SOURCES -> UserType.PAID to "utm_source=${params["utm_source"]}"
            referrer.isNullOrBlank() -> UserType.NORMAL to "referrer empty (organic / timeout)"
            else -> UserType.NORMAL to "no paid marker in referrer"
        }
    }

    /**
     * Returns the ads JSON for [type]: root keys, with the keys of `paid_user` / `normal_user` laid over them
     * and both blocks removed. No blocks, or a bad JSON, returns [json] unchanged.
     */
    fun resolve(json: String, type: UserType): String {
        return try {
            val root = JSONObject(json)
            val paid = root.optJSONObject(KEY_PAID)
            val normal = root.optJSONObject(KEY_NORMAL)
            if (paid == null && normal == null) return json
            root.remove(KEY_PAID)
            root.remove(KEY_NORMAL)
            val block = if (type == UserType.PAID) paid else normal
            block?.keys()?.forEach { root.put(it, block.get(it)) }
            root.toString()
        } catch (e: Exception) {
            json
        }
    }
}
