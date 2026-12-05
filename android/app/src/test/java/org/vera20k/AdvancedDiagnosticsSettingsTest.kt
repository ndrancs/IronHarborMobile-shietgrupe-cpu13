package org.vera20k

import androidx.test.core.app.ApplicationProvider
import android.app.Application
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = "android/app/src/test/AndroidManifest.xml")
class AdvancedDiagnosticsSettingsTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun advancedSamplingDefaultsOffAndPersistsAnExplicitOptIn() {
        application.getSharedPreferences(AdvancedDiagnosticsSettings.PREFERENCES, 0)
            .edit().clear().commit()

        assertFalse(AdvancedDiagnosticsSettings.enabled(application))
        AdvancedDiagnosticsSettings.setEnabled(application, true)
        assertTrue(AdvancedDiagnosticsSettings.enabled(application))
        AdvancedDiagnosticsSettings.setEnabled(application, false)
        assertFalse(AdvancedDiagnosticsSettings.enabled(application))
    }

    @Test
    fun anOldOptOutPreferenceCannotDisableEssentialCapture() {
        application.getSharedPreferences("iron_harbor_diagnostics", 0)
            .edit().putBoolean("auto_capture_enabled", false).commit()

        assertTrue(StartupDiagnostics.autoCaptureEnabled(application))
    }
}
