package com.maketicket.logistics.data.remote

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Administra el modo API/Offline de forma reactiva y persistente para que el interceptor OkHttp
 * responda inmediatamente al cambio.
 */
class DemoModeManager(context: Context) {

    private val prefs = context.getSharedPreferences("maketicket_prefs", Context.MODE_PRIVATE)

    private val _isDemoMode = MutableStateFlow(prefs.getBoolean(KEY_DEMO_MODE, false))
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    fun setDemoMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply()
        _isDemoMode.value = enabled
    }

    companion object {
        private const val KEY_DEMO_MODE = "demo_mode_enabled"
    }
}
