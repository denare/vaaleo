package tz.vaaleo

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlinePrivacyTest {
    private class FakePrefs : SharedPreferences {
        val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val updates = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            override fun putString(key: String?, value: String?) = apply { if (key != null) updates[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = this
            override fun putInt(key: String?, value: Int) = apply { if (key != null) updates[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) updates[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) updates[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) updates[key] = value }
            override fun remove(key: String?) = apply { if (key != null) removals.add(key) }
            override fun clear() = apply { removals.addAll(data.keys) }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                removals.forEach { data.remove(it) }
                data.putAll(updates)
            }
        }
    }

    @Test
    fun exportSettingsStripsInstallationAndAnalyticsSecrets() {
        val prefs = FakePrefs()
        prefs.data["lang"] = "sw"
        prefs.data["city"] = "Dodoma"
        prefs.data["online"] = true
        prefs.data["analytics"] = true
        prefs.data["installation"] = "inst-uuid"
        prefs.data["installation_key"] = "super-secret-install-key"
        prefs.data["analytics_id"] = "analytics-uuid"
        prefs.data["analytics_key"] = "super-secret-analytics-key"
        prefs.data["analytics_last_day"] = "2026-12-26"

        val exported = prefs.exportSettings()
        assertEquals("sw", exported["lang"])
        assertEquals("Dodoma", exported["city"])
        assertEquals(true, exported["analytics"])
        assertFalse(exported.containsKey("installation"))
        assertFalse(exported.containsKey("installation_key"))
        assertFalse(exported.containsKey("analytics_id"))
        assertFalse(exported.containsKey("analytics_key"))
        assertFalse(exported.containsKey("analytics_last_day"))
    }

    @Test
    fun clearAnalyticsCredentialsRemovesAllIdentifiersAndRevokesConsent() {
        val prefs = FakePrefs()
        prefs.data["analytics"] = true
        prefs.data["analytics_id"] = "analytics-uuid"
        prefs.data["analytics_key"] = "secret-key"
        prefs.data["analytics_last_day"] = "2026-12-26"

        prefs.clearAnalyticsCredentials()
        assertFalse(prefs.getBoolean("analytics", true))
        assertFalse(prefs.contains("analytics_id"))
        assertFalse(prefs.contains("analytics_key"))
        assertFalse(prefs.contains("analytics_last_day"))
    }

    @Test
    fun weatherLabelIncludesOpenMeteoAttribution() {
        val w = Weather(city = "Dodoma", temp = 26.0, time = System.currentTimeMillis())
        assertTrue(w.label.contains("Open-Meteo"))
    }
}
