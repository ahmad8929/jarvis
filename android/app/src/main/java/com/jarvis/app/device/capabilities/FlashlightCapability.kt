package com.jarvis.app.device.capabilities

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.jarvis.app.device.DeviceAction
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.device.DeviceCapability

/**
 * Controls the device flashlight via CameraManager.setTorchMode().
 *
 * setTorchMode() does NOT require the CAMERA permission on API 23+;
 * it is specifically designed for torch-only access.
 * A TorchCallback tracks the actual hardware state, since there is no getter.
 */
class FlashlightCapability(context: Context) : DeviceCapability {

    override val supportedActions = setOf("FLASHLIGHT_ON", "FLASHLIGHT_OFF", "GET_FLASHLIGHT_STATUS")

    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private var torchEnabled = false

    // Track real hardware state from OS callbacks
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            torchEnabled = enabled
        }
        override fun onTorchModeUnavailable(cameraId: String) {
            torchEnabled = false
        }
    }

    init {
        cameraManager.registerTorchCallback(torchCallback, null)
    }

    override fun execute(action: DeviceAction): DeviceActionResult {
        val flashId = getFlashCameraId()
            ?: return DeviceActionResult.Unavailable("This device doesn't have a flashlight")

        return try {
            when (action.type) {
                "FLASHLIGHT_ON" -> {
                    cameraManager.setTorchMode(flashId, true)
                    DeviceActionResult.Success("Flashlight turned on")
                }
                "FLASHLIGHT_OFF" -> {
                    cameraManager.setTorchMode(flashId, false)
                    DeviceActionResult.Success("Flashlight turned off")
                }
                "GET_FLASHLIGHT_STATUS" ->
                    DeviceActionResult.Success(
                        if (torchEnabled) "The flashlight is currently on"
                        else "The flashlight is currently off"
                    )
                else -> DeviceActionResult.Unavailable("Unknown flashlight action")
            }
        } catch (e: Exception) {
            DeviceActionResult.Error("Flashlight error: ${e.message}")
        }
    }

    private fun getFlashCameraId(): String? =
        cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
}
