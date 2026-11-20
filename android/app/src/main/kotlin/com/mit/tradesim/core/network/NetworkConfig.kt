package com.mit.tradesim.core.network

import android.content.Context
import android.content.SharedPreferences

object NetworkConfig {
    private const val PREFS_NAME = "tradesim_network_prefs"
    private const val KEY_HOST = "backend_host"
    private const val KEY_PORT = "backend_port"

    // Default to the developer's Wi-Fi IP detected on the workstation
    const val DEFAULT_HOST = "10.242.85.226"
    const val DEFAULT_PORT = "8000"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var host: String
        get() = prefs?.getString(KEY_HOST, DEFAULT_HOST) ?: DEFAULT_HOST
        set(value) {
            prefs?.edit()?.putString(KEY_HOST, value.trim())?.apply()
        }

    var port: String
        get() = prefs?.getString(KEY_PORT, DEFAULT_PORT) ?: DEFAULT_PORT
        set(value) {
            prefs?.edit()?.putString(KEY_PORT, value.trim())?.apply()
        }

    val baseUrl: String
        get() = "http://$host:$port"

    val wsUrl: String
        get() = "ws://$host:$port/api/v1/ws/market"
}
