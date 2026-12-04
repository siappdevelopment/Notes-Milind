package com.notebook.notes.checklist.ads

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserTypeConfigTest {
    @Test fun classify() {
        val paid = listOf(
            "gclid=abc", "utm_source=apps.facebook.com&utm_campaign=x", "utm_source=apps.instagram.com",
            "utm_source=marketing", "utm_campaign=a&gclid=1"
        )
        paid.forEach { assertEquals(it, UserType.PAID, UserTypeConfig.classify(it)) }
        listOf("utm_source=google-play&utm_medium=organic", "", null, "garbage")
            .forEach { assertEquals(it, UserType.NORMAL, UserTypeConfig.classify(it)) }
    }

    @Test fun playStoreLinkIsDecoded() {
        val link = "https://play.google.com/store/apps/details?id=com.x&referrer=gclid%3D"
        assertEquals(UserType.PAID, UserTypeConfig.classify(link))
        assertEquals(UserType.PAID, UserTypeConfig.classify("gclid%3Dabc"))
        assertEquals(UserType.NORMAL, UserTypeConfig.classify("https://play.google.com/store/apps/details?id=com.x"))
    }

    private val json = """{"app_open_count":3,"inter_home":{"id":"a"},
        "paid_user":{"app_open_count":5,"extra":1},"normal_user":{"app_open_count":2}}"""

    @Test fun blockOverridesRootAndIsRemoved() {
        val paid = JSONObject(UserTypeConfig.resolve(json, UserType.PAID))
        assertEquals(5, paid.getInt("app_open_count"))
        assertEquals(1, paid.getInt("extra"))
        assertTrue(paid.has("inter_home"))
        assertFalse(paid.has("paid_user") || paid.has("normal_user"))
        assertEquals(2, JSONObject(UserTypeConfig.resolve(json, UserType.NORMAL)).getInt("app_open_count"))
    }

    @Test fun missingBlockOrBadJsonUnchanged() {
        val plain = """{"app_open_count":3}"""
        assertEquals(plain, UserTypeConfig.resolve(plain, UserType.PAID))
        assertEquals("not json", UserTypeConfig.resolve("not json", UserType.PAID))
        val onlyPaid = JSONObject(UserTypeConfig.resolve("""{"a":1,"paid_user":{"a":2}}""", UserType.NORMAL))
        assertEquals(1, onlyPaid.getInt("a"))
    }
}
