package com.jarvis.app.device

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Entry point for all device capability execution.
 * Looks up the right capability for an action type and delegates.
 * All operations execute locally on the Android device — the backend is never involved.
 */
@Singleton
class DeviceActionExecutor @Inject constructor(
    @ApplicationContext context: Context
) {
    private val registry = DeviceCapabilityRegistry(context)

    fun execute(actionType: String, params: Map<String, Any?>): DeviceActionResult {
        val capability = registry.forAction(actionType)
            ?: return DeviceActionResult.Unavailable(
                "JARVIS doesn't support the \"$actionType\" device action yet"
            )
        return try {
            capability.execute(DeviceAction(actionType, params))
        } catch (e: SecurityException) {
            DeviceActionResult.PermissionRequired(
                permission = "",
                rationale  = "Permission denied: ${e.message}"
            )
        } catch (e: Exception) {
            DeviceActionResult.Error("Action failed: ${e.message}")
        }
    }

    fun supports(actionType: String): Boolean = actionType in registry.allSupportedActions
}
