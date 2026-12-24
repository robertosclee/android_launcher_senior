package com.robertosclee.seniorlauncher.sos

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/** Takes one picture with the front and one with the back camera, without showing a preview. */
object SosCamera {
    private const val TAG = "SosCamera"
    private const val TIMEOUT_MS = 8_000L

    enum class Side { FRONT, BACK }

    fun dir(ctx: android.content.Context) = File(ctx.cacheDir, "sos")

    fun allowed(ctx: android.content.Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Android only allows this while [activity] is on the screen. Returns the pictures that worked. */
    suspend fun capture(activity: ComponentActivity): Map<Side, File> = withContext(Dispatchers.Main) {
        val dir = dir(activity)
        dir.deleteRecursively()
        dir.mkdirs()
        if (!allowed(activity)) return@withContext emptyMap()
        val provider = withTimeoutOrNull(TIMEOUT_MS) {
            try {
                ProcessCameraProvider.awaitInstance(activity)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No camera", e)
                null
            }
        } ?: return@withContext emptyMap()
        val stamp = System.currentTimeMillis()
        buildMap {
            for (side in Side.entries) {
                val file = File(dir, "${side.name.lowercase()}-$stamp.jpg")
                val ok = withTimeoutOrNull(TIMEOUT_MS) { takeOne(activity, provider, side, file) } ?: false
                if (ok && file.length() > 0) put(side, file)
            }
            provider.unbindAll()
        }
    }

    private suspend fun takeOne(activity: ComponentActivity, provider: ProcessCameraProvider, side: Side, file: File): Boolean =
        try {
            val selector = if (side == Side.FRONT) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY) // waits for focus and exposure
                .setFlashMode(ImageCapture.FLASH_MODE_AUTO)
                .setJpegQuality(85)
                .setResolutionSelector(
                    ResolutionSelector.Builder().setResolutionStrategy(
                        ResolutionStrategy(Size(1600, 1200), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    ).build(),
                )
                .build()
            provider.unbindAll()
            provider.bindToLifecycle(activity, selector, capture)
            suspendCancellableCoroutine { cont ->
                capture.takePicture(
                    ImageCapture.OutputFileOptions.Builder(file).build(),
                    ContextCompat.getMainExecutor(activity),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                            if (cont.isActive) cont.resume(true)
                        }
                        override fun onError(e: ImageCaptureException) {
                            Log.w(TAG, "$side camera failed", e)
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "$side camera failed", e)
            false
        }
}
