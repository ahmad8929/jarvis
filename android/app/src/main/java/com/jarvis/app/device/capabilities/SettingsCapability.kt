package com.jarvis.app.device.capabilities

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.jarvis.app.device.DeviceAction
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.device.DeviceCapability

/**
 * Opens documented Android system settings screens.
 * Uses Intent.FLAG_ACTIVITY_NEW_TASK so it can be launched from Application context.
 * Never silently changes settings — the user must do that themselves.
 */
class SettingsCapability(private val context: Context) : DeviceCapability {

    override val supportedActions = setOf("OPEN_SYSTEM_SETTINGS")

    override fun execute(action: DeviceAction): DeviceActionResult {
        val type = (action.params["setting_type"] as? String)?.lowercase()?.trim() ?: ""

        val (intentAction, label) = resolve(type)

        return try {
            context.startActivity(
                Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            DeviceActionResult.Success("Opening $label settings")
        } catch (e: Exception) {
            DeviceActionResult.Error("Could not open settings: ${e.message}")
        }
    }

    private fun resolve(type: String): Pair<String, String> = when {
        type.contains("wifi") || type.contains("wi-fi")                   -> Settings.ACTION_WIFI_SETTINGS                      to "Wi-Fi"
        type.contains("bluetooth")                                         -> Settings.ACTION_BLUETOOTH_SETTINGS                 to "Bluetooth"
        type.contains("location") || type.contains("gps")                 -> Settings.ACTION_LOCATION_SOURCE_SETTINGS            to "Location"
        type.contains("notification")                                      -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS to "Notifications"
        type.contains("display") || type.contains("screen")
            || type.contains("brightness")                                 -> Settings.ACTION_DISPLAY_SETTINGS                   to "Display"
        type.contains("battery") || type.contains("power")
            || type.contains("saver")                                      -> Settings.ACTION_BATTERY_SAVER_SETTINGS              to "Battery"
        type.contains("sound") || type.contains("audio")                  -> Settings.ACTION_SOUND_SETTINGS                     to "Sound"
        type.contains("accessibility")                                     -> Settings.ACTION_ACCESSIBILITY_SETTINGS              to "Accessibility"
        type.contains("language") || type.contains("locale")              -> Settings.ACTION_LOCALE_SETTINGS                    to "Language"
        type.contains("date") || type.contains("time")                    -> Settings.ACTION_DATE_SETTINGS                      to "Date & Time"
        type.contains("developer")                                         -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS   to "Developer"
        type.contains("network") || type.contains("mobile") || type.contains("data") -> Settings.ACTION_WIRELESS_SETTINGS       to "Network"
        else                                                               -> Settings.ACTION_SETTINGS                           to "General"
    }
}
