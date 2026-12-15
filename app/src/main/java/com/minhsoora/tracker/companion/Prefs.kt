package com.minhsoora.tracker.companion

import android.content.Context
import android.content.SharedPreferences

/**
 * Plain SharedPreferences wrapper. Deliberately not encrypted: the token
 * configured here only protects the loopback HTTP endpoint on the same
 * device (defense against other local apps), not a secret worth a full
 * EncryptedSharedPreferences dependency for this minimal bridge app.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("minhsoora_companion_prefs", Context.MODE_PRIVATE)

    var agentHost: String
        get() = sp.getString(KEY_HOST, "127.0.0.1") ?: "127.0.0.1"
        set(value) = sp.edit().putString(KEY_HOST, value).apply()

    var agentPort: Int
        get() = sp.getInt(KEY_PORT, 8787)
        set(value) = sp.edit().putInt(KEY_PORT, value).apply()

    var token: String
        get() = sp.getString(KEY_TOKEN, "") ?: ""
        set(value) = sp.edit().putString(KEY_TOKEN, value).apply()

    var autoStartOnBoot: Boolean
        get() = sp.getBoolean(KEY_AUTOSTART, true)
        set(value) = sp.edit().putBoolean(KEY_AUTOSTART, value).apply()

    var serviceEnabled: Boolean
        get() = sp.getBoolean(KEY_SERVICE_ENABLED, false)
        set(value) = sp.edit().putBoolean(KEY_SERVICE_ENABLED, value).apply()

    var healthConnectIntervalMinutes: Int
        get() = sp.getInt(KEY_HC_INTERVAL, 15)
        set(value) = sp.edit().putInt(KEY_HC_INTERVAL, value).apply()

    fun baseUrl(): String = "http://$agentHost:$agentPort"

    companion object {
        private const val KEY_HOST = "agent_host"
        private const val KEY_PORT = "agent_port"
        private const val KEY_TOKEN = "token"
        private const val KEY_AUTOSTART = "autostart_on_boot"
        private const val KEY_SERVICE_ENABLED = "service_enabled"
        private const val KEY_HC_INTERVAL = "hc_interval_minutes"
    }
}
