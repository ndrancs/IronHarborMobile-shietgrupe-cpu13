package org.vera20k

import android.content.Context

/** Persistent launcher opt-in, read by the game activity on every cold launch. */
object AdvancedDiagnosticsSettings {
    const val PREFERENCES = "iron_harbor_diagnostics"
    const val ENABLED = "advanced_performance_enabled"
    const val INTENT_EXTRA = "org.vera20k.extra.ADVANCED_PERFORMANCE_DIAGNOSTICS"
    const val DEFAULT_ENABLED = false

    fun enabled(context: Context): Boolean = context.getSharedPreferences(
        PREFERENCES, Context.MODE_PRIVATE,
    ).getBoolean(ENABLED, DEFAULT_ENABLED)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit().putBoolean(ENABLED, enabled).apply()
    }
}
