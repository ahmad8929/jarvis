package com.jarvis.app.device.capabilities

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.jarvis.app.device.DeviceAction
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.device.DeviceCapability

class BatteryCapability(private val context: Context) : DeviceCapability {

    override val supportedActions = setOf("GET_BATTERY_STATUS")

    override fun execute(action: DeviceAction): DeviceActionResult {
        val bm = context.getSystemService(BatteryManager::class.java)

        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val isCharging = bm.isCharging

        // Sticky broadcast gives charging source and health (not available on BatteryManager API)
        val sticky = context.registerReceiver(
            null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val sb = StringBuilder()

        if (level >= 0) sb.append("Battery is at $level%") else sb.append("Battery level unavailable")

        if (isCharging) {
            sb.append(", charging")
            when (sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)) {
                BatteryManager.BATTERY_PLUGGED_AC       -> sb.append(" (AC adapter)")
                BatteryManager.BATTERY_PLUGGED_USB      -> sb.append(" (USB)")
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> sb.append(" (wireless)")
            }
        } else {
            sb.append(", not charging")
        }

        val health = sticky?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        if (health != null && health != BatteryManager.BATTERY_HEALTH_UNKNOWN &&
            health != BatteryManager.BATTERY_HEALTH_GOOD) {
            val healthLabel = when (health) {
                BatteryManager.BATTERY_HEALTH_OVERHEAT       -> "overheating"
                BatteryManager.BATTERY_HEALTH_DEAD           -> "dead"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE   -> "over voltage"
                BatteryManager.BATTERY_HEALTH_COLD           -> "too cold"
                else -> null
            }
            healthLabel?.let { sb.append(" — health: $it") }
        }

        return DeviceActionResult.Success(sb.toString())
    }
}
