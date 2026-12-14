package org.vera20k

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShortcutRailSettingsTest {
    @Test
    fun visibleRailSwitchDefaultsOffAndEnablesDrawerWithoutFloatingHud() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences(TouchHudSettings.PREFS, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        var reloads = 0

        val toggle = IronHarborSettingsDialog.createRailEnabledCheckBox(context, preferences) { reloads++ }

        assertEquals("Enable IronHarbor Skey Rails", toggle.text.toString())
        assertEquals(toggle.text, toggle.contentDescription)
        assertTrue(toggle.minimumHeight >= (48 * context.resources.displayMetrics.density).toInt())
        assertFalse(toggle.isChecked)
        assertFalse(preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, false))

        toggle.isChecked = true
        assertTrue(preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, false))
        assertTrue(preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, false))
        assertTrue(TouchHudSettings.shouldShowHudOverlay(
            hudEnabled = false,
            railEnabled = preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, false),
            railShown = preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, false),
            foreground = true,
            matchVisible = true,
        ))
        assertEquals(1, reloads)
        preferences.edit().clear().commit()
    }
}
