package com.jarvis.app.device.capabilities

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.jarvis.app.device.DeviceAction
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.device.DeviceCapability

/**
 * Reports internet and network transport status.
 * Requires ACCESS_NETWORK_STATE (normal permission, no runtime grant needed).
 * Does not read Wi-Fi SSID, passwords, or browsing history.
 */
class ConnectivityCapability(context: Context) : DeviceCapability {

    override val supportedActions = setOf("GET_CONNECTIVITY_STATUS")

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    override fun execute(action: DeviceAction): DeviceActionResult {
        val network = cm.activeNetwork
            ?: return DeviceActionResult.Success("Not connected to any network")

        val caps = cm.getNetworkCapabilities(network)
            ?: return DeviceActionResult.Success("A network is active but its status is unknown")

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                          caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)     -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)      -> "VPN"
            else -> "an unknown connection type"
        }

        return DeviceActionResult.Success(
            if (hasInternet) "Connected to the internet via $transport"
            else "Connected via $transport but no verified internet access"
        )
    }
}
