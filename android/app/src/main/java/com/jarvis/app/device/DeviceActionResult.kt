package com.jarvis.app.device

sealed class DeviceActionResult {
    /** Action completed; userMessage is shown in chat, spokenMessage is read by TTS. */
    data class Success(
        val userMessage: String,
        val spokenMessage: String = userMessage
    ) : DeviceActionResult()

    /** Action failed with a user-readable explanation. */
    data class Error(val message: String) : DeviceActionResult()

    /** Hardware or OS feature not present on this device. */
    data class Unavailable(val reason: String) : DeviceActionResult()

    /** A runtime permission must be granted before execution. */
    data class PermissionRequired(
        val permission: String,
        val rationale: String
    ) : DeviceActionResult()
}
