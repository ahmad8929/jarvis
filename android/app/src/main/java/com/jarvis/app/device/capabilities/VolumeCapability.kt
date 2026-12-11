package com.jarvis.app.device.capabilities

import android.content.Context
import android.media.AudioManager
import com.jarvis.app.device.DeviceAction
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.device.DeviceCapability

/**
 * Controls STREAM_MUSIC (media) volume only.
 * Requires the MODIFY_AUDIO_SETTINGS normal permission.
 */
class VolumeCapability(context: Context) : DeviceCapability {

    override val supportedActions = setOf(
        "GET_MEDIA_VOLUME",
        "SET_MEDIA_VOLUME",
        "INCREASE_MEDIA_VOLUME",
        "DECREASE_MEDIA_VOLUME"
    )

    private val audio = context.getSystemService(AudioManager::class.java)

    override fun execute(action: DeviceAction): DeviceActionResult {
        val max     = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)

        return when (action.type) {
            "GET_MEDIA_VOLUME" -> {
                val pct = pctOf(current, max)
                DeviceActionResult.Success("Media volume is at $pct% ($current of $max)")
            }
            "SET_MEDIA_VOLUME" -> {
                val pct = (action.params["percentage"] as? Number)?.toInt()?.coerceIn(0, 100)
                    ?: return DeviceActionResult.Error("No percentage provided (0–100 expected)")
                val target = (pct * max / 100).coerceIn(0, max)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                DeviceActionResult.Success("Media volume set to $pct%")
            }
            "INCREASE_MEDIA_VOLUME" -> {
                val steps  = (action.params["steps"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
                val target = (current + steps).coerceIn(0, max)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                DeviceActionResult.Success("Volume increased to ${pctOf(target, max)}%")
            }
            "DECREASE_MEDIA_VOLUME" -> {
                val steps  = (action.params["steps"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
                val target = (current - steps).coerceIn(0, max)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                DeviceActionResult.Success("Volume decreased to ${pctOf(target, max)}%")
            }
            else -> DeviceActionResult.Unavailable("Unknown volume action")
        }
    }

    private fun pctOf(value: Int, max: Int): Int =
        if (max > 0) (value * 100 / max) else 0
}
