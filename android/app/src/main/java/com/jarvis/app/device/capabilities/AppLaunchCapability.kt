package com.jarvis.app.device.capabilities

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.jarvis.app.device.DeviceAction
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.device.DeviceCapability

/**
 * Launches installed Android apps by name.
 *
 * Uses the MAIN/LAUNCHER intent query (declared in the manifest <queries> block)
 * to discover all launchable apps without requiring QUERY_ALL_PACKAGES.
 * Names are matched case-insensitively with a substring search.
 */
class AppLaunchCapability(private val context: Context) : DeviceCapability {

    override val supportedActions = setOf("OPEN_APP")

    override fun execute(action: DeviceAction): DeviceActionResult {
        val appName = action.params["app_name"] as? String
            ?: return DeviceActionResult.Error("No app name was provided")

        val (packageName, label) = resolveApp(appName)
            ?: return DeviceActionResult.Error(
                "\"$appName\" doesn't appear to be installed on this phone"
            )

        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return DeviceActionResult.Error(
                "\"$label\" can't be launched this way — it may not have a home screen"
            )

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            DeviceActionResult.Success("Opening $label")
        } catch (e: Exception) {
            DeviceActionResult.Error("Could not open $label: ${e.message}")
        }
    }

    private fun resolveApp(query: String): Pair<String, String>? {
        val pm = context.packageManager
        val normalized = query.lowercase().trim().removeSuffix(" app")

        // Query all apps with a launcher icon — works without QUERY_ALL_PACKAGES
        // when the manifest declares the MAIN/LAUNCHER <queries> intent.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)

        // Prefer exact label matches, then prefix, then substring
        val candidates = installed.map { ri ->
            ri.activityInfo.packageName to ri.loadLabel(pm).toString()
        }

        return candidates.firstOrNull { (_, label) ->
            label.lowercase() == normalized
        } ?: candidates.firstOrNull { (_, label) ->
            label.lowercase().startsWith(normalized)
        } ?: candidates.firstOrNull { (_, label) ->
            label.lowercase().contains(normalized) || normalized.contains(label.lowercase())
        }
    }
}
