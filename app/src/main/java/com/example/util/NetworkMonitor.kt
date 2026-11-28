package com.example.util

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkTransportType {
    WIFI,
    CELLULAR,
    ETHERNET,
    OTHER,
    NONE
}

data class DeviceNetworkState(
    val isConnected: Boolean = false,
    val isValidatedInternet: Boolean = false,
    val transportType: NetworkTransportType = NetworkTransportType.NONE,
    val isWifiEnabled: Boolean = false,
    val wifiSsid: String? = null,
    val wifiSignalLevel: Int = 0,
    val wifiRssiDbm: Int? = null,
    val wifiLinkSpeedMbps: Int? = null,
    val wifiFrequencyMhz: Int? = null,
    val isMetered: Boolean = false
)

class NetworkMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _state = MutableStateFlow(readCurrentState())
    val state: StateFlow<DeviceNetworkState> = _state.asStateFlow()

    private var callbackRegistered = false
    private var receiverRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refresh()
        }

        override fun onLost(network: Network) {
            refresh()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            refresh(networkCapabilities)
        }
    }

    private val wifiReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refresh()
        }
    }

    init {
        try {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            callbackRegistered = true
        } catch (_: Exception) {
            callbackRegistered = false
        }

        try {
            val filter = IntentFilter().apply {
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                @Suppress("DEPRECATION")
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                addAction(WifiManager.RSSI_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(
                appContext,
                wifiReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
            receiverRegistered = false
        }
    }

    fun refresh(overrideCapabilities: NetworkCapabilities? = null) {
        _state.value = readCurrentState(overrideCapabilities)
    }

    fun shutdown() {
        if (callbackRegistered) {
            try {
                connectivityManager?.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            callbackRegistered = false
        }
        if (receiverRegistered) {
            try {
                appContext.unregisterReceiver(wifiReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
    }

    private fun readCurrentState(overrideCapabilities: NetworkCapabilities? = null): DeviceNetworkState {
        val cm = connectivityManager
        val wm = wifiManager
        val isWifiEnabled = try {
            wm?.isWifiEnabled == true
        } catch (_: Exception) {
            false
        }

        val activeNetwork = try {
            cm?.activeNetwork
        } catch (_: Exception) {
            null
        }
        val capabilities = overrideCapabilities ?: try {
            activeNetwork?.let { cm?.getNetworkCapabilities(it) }
        } catch (_: Exception) {
            null
        }

        if (capabilities == null) {
            return DeviceNetworkState(
                isConnected = false,
                isValidatedInternet = false,
                transportType = NetworkTransportType.NONE,
                isWifiEnabled = isWifiEnabled
            )
        }

        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        val transport = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
            else -> NetworkTransportType.OTHER
        }

        var ssid: String? = null
        var signalLevel = 0
        var rssiDbm: Int? = null
        var linkSpeed: Int? = null
        var freqMhz: Int? = null

        if (transport == NetworkTransportType.WIFI) {
            val info = extractWifiInfo(capabilities, wm)
            if (info != null) {
                ssid = cleanSsid(info.ssid)
                val rssi = info.rssi
                if (rssi != -127 && rssi in -120..0) {
                    rssiDbm = rssi
                    signalLevel = computeSignalBars(wm, rssi)
                }
                if (info.linkSpeed > 0) {
                    linkSpeed = info.linkSpeed
                }
                if (info.frequency > 0) {
                    freqMhz = info.frequency
                }
            }
        }

        return DeviceNetworkState(
            isConnected = hasInternet,
            isValidatedInternet = isValidated,
            transportType = transport,
            isWifiEnabled = isWifiEnabled || transport == NetworkTransportType.WIFI,
            wifiSsid = ssid,
            wifiSignalLevel = signalLevel,
            wifiRssiDbm = rssiDbm,
            wifiLinkSpeedMbps = linkSpeed,
            wifiFrequencyMhz = freqMhz,
            isMetered = isMetered
        )
    }

    private fun extractWifiInfo(
        capabilities: NetworkCapabilities,
        wm: WifiManager?
    ): WifiInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val transportInfo = capabilities.transportInfo
            if (transportInfo is WifiInfo) {
                return transportInfo
            }
        }
        return try {
            @Suppress("DEPRECATION")
            wm?.connectionInfo
        } catch (_: Exception) {
            null
        }
    }

    private fun computeSignalBars(wm: WifiManager?, rssi: Int): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
                val max = wm.maxSignalLevel.coerceAtLeast(1)
                val raw = wm.calculateSignalLevel(rssi)
                ((raw.toFloat() / max.toFloat()) * 4f).toInt().coerceIn(0, 4)
            } else {
                @Suppress("DEPRECATION")
                WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
            }
        } catch (_: Exception) {
            when {
                rssi >= -55 -> 4
                rssi >= -67 -> 3
                rssi >= -78 -> 2
                rssi >= -88 -> 1
                else -> 0
            }
        }
    }

    private fun cleanSsid(rawSsid: String?): String? {
        if (rawSsid.isNullOrBlank()) return null
        val trimmed = rawSsid.trim().removeSurrounding("\"")
        if (trimmed.isBlank() ||
            trimmed.equals("<unknown ssid>", ignoreCase = true) ||
            trimmed.equals("0x", ignoreCase = true)
        ) {
            return null
        }
        return trimmed
    }
}

fun openPhoneWifiSettings(context: Context) {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Intent(Settings.Panel.ACTION_WIFI))
        }
        add(Intent(Settings.ACTION_WIFI_SETTINGS))
        add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    for (intent in intents) {
        try {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        } catch (_: Exception) {
            // Try next fallback action
        }
    }

    Toast.makeText(
        context,
        context.getString(R.string.wifi_settings_unavailable),
        Toast.LENGTH_SHORT
    ).show()
}
