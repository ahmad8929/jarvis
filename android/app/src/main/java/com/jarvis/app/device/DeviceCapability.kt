package com.jarvis.app.device

/**
 * A self-contained unit of Android device functionality.
 * Each implementation declares which action types it handles and executes them.
 * Capabilities must be safe to call from any coroutine context.
 */
interface DeviceCapability {
    val supportedActions: Set<String>
    fun execute(action: DeviceAction): DeviceActionResult
}
