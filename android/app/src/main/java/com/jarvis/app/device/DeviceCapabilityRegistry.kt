package com.jarvis.app.device

import android.content.Context
import com.jarvis.app.device.capabilities.AppLaunchCapability
import com.jarvis.app.device.capabilities.BatteryCapability
import com.jarvis.app.device.capabilities.ConnectivityCapability
import com.jarvis.app.device.capabilities.FlashlightCapability
import com.jarvis.app.device.capabilities.SettingsCapability
import com.jarvis.app.device.capabilities.VolumeCapability

class DeviceCapabilityRegistry(context: Context) {

    private val capabilities: List<DeviceCapability> = listOf(
        AppLaunchCapability(context),
        BatteryCapability(context),
        FlashlightCapability(context),
        VolumeCapability(context),
        ConnectivityCapability(context),
        SettingsCapability(context)
    )

    fun forAction(actionType: String): DeviceCapability? =
        capabilities.firstOrNull { actionType in it.supportedActions }

    val allSupportedActions: Set<String>
        get() = capabilities.flatMap { it.supportedActions }.toSet()
}
