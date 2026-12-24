package com.robertosclee.seniorlauncher.actions

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** The phone's flashlight. [on] also follows changes made elsewhere, such as in quick settings. */
class Flashlight(private val manager: CameraManager, private val cameraId: String) {

    var on by mutableStateOf(false)
        private set

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == cameraId) on = enabled
        }

        /** The camera is in use; Android has switched the light off. */
        override fun onTorchModeUnavailable(id: String) {
            if (id == cameraId) on = false
        }
    }

    /** Needs no permission. Does nothing while another app uses the camera. */
    fun toggle() {
        runCatching { manager.setTorchMode(cameraId, !on) }.onFailure { Log.w("Flashlight", "Could not switch", it) }
    }

    fun startListening() = manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))

    fun stopListening() = manager.unregisterTorchCallback(callback)

    companion object {
        /** Null on a phone without a flashlight. */
        fun find(context: Context): Flashlight? = runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val withFlash = manager.cameraIdList.filter {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            val back = withFlash.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
            (back ?: withFlash.firstOrNull())?.let { Flashlight(manager, it) }
        }.getOrNull()
    }
}

/** The flashlight while the caller is on screen, or null when the phone has none. */
@Composable
fun rememberFlashlight(): Flashlight? {
    val context = LocalContext.current
    val flashlight = remember { Flashlight.find(context) }
    DisposableEffect(flashlight) {
        flashlight?.startListening()
        onDispose { flashlight?.stopListening() }
    }
    return flashlight
}
