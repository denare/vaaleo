package tz.vaaleo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PrivacyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun exportsOnlyKnownSettingsAndRevokesBothCredentials() {
        val prefs = context.getSharedPreferences("consent-test", 0)
        try {
            prefs.edit().putBoolean("online", true).putBoolean("autoPhoto", true)
                .putString("installation", "example").putString("installation_key", "fixture")
                .putString("future_private_key", "fixture").putString("lang", "sw").commit()
            assertEquals(setOf("online", "autoPhoto", "lang"), prefs.exportSettings().keys)
            prefs.setCloudConsent(false)
            assertFalse(prefs.getBoolean("online", true))
            assertFalse(prefs.contains("installation"))
            assertFalse(prefs.contains("installation_key"))
            assertFalse(prefs.contains("autoPhoto"))
            assertEquals("sw", prefs.getString("lang", ""))
        } finally {
            context.deleteSharedPreferences("consent-test")
        }
    }

    @Test fun normalizeOrientationStripMetadataAndRejectInvalidInput() {
        val source = File.createTempFile("orientation", ".jpg", context.cacheDir)
        try {
            source.writeText("not a photograph")
            assertTrue(runCatching { context.compress(Uri.fromFile(source)) }.isFailure)
            val image = Bitmap.createBitmap(2400, 1200, Bitmap.Config.ARGB_8888)
            source.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            image.recycle()
            ExifInterface(source).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                setAttribute(ExifInterface.TAG_ARTIST, "fixture")
                saveAttributes()
            }
            val saved = context.photo(context.compress(Uri.fromFile(source)))
            try {
                val decoded = checkNotNull(BitmapFactory.decodeFile(saved.path))
                assertEquals(480, decoded.width)
                assertEquals(960, decoded.height)
                decoded.recycle()
                assertNull(ExifInterface(saved).getAttribute(ExifInterface.TAG_ARTIST))
            } finally {
                saved.delete()
            }
        } finally {
            source.delete()
        }
    }
}
