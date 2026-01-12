package com.example.myapplication876000

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Size
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.example.myapplication876000.notification.EyeCareNotifications
import com.example.myapplication876000.service.FaceProximityMonitor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

class FaceRecognitionActivity : AppCompatActivity() {

    private lateinit var previewContainer: FrameLayout
    private lateinit var previewView: PreviewView
    private lateinit var infoText: TextView

    /**
     * Heuristic: if the detected face bounding box width exceeds this ratio of the image width,
     * we treat it as "too close".
     */
    private val tooCloseWidthRatio = 0.75f

    /**
     * Shorter cooldown to make it feel more responsive.
     * NOTE: ML Kit may run ~10-30fps; too small will feel like constant vibration.
     */
    private val warningCooldownMs = 4_000L
    private var lastWarningAtMs: Long = 0L

    /**
     * Require a couple consecutive frames to reduce jitter around the threshold.
     */
    private val confirmFrames = 2
    private var tooCloseStreak = 0

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else infoText.text = getString(R.string.face_detection_need_camera)
    }

    private val detector by lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_face_recognition)

        previewContainer = findViewById(R.id.previewContainer)
        infoText = findViewById(R.id.infoText)

        previewView = PreviewView(this)
        previewView.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        previewContainer.addView(previewView)

        ensureCameraPermissionAndStart()
    }

    override fun onDestroy() {
        super.onDestroy()
        detector.close()

        // Ensure monitoring continues after leaving this screen (if enabled).
        if (EyeCarePrefs.isEnabled(this)) {
            FaceProximityMonitor.start(this)
        }
    }

    private fun ensureCameraPermissionAndStart() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

        if (granted) {
            startCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(ContextCompat.getMainExecutor(this)) { imageProxy ->
                analyze(imageProxy)
            }

            val selector = CameraSelector.DEFAULT_FRONT_CAMERA

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(this, selector, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        detector.process(image)
            .addOnSuccessListener { faces ->
                onFaces(faces, image.width)
            }
            .addOnFailureListener { e ->
                infoText.text = getString(
                    R.string.face_detection_failed,
                    e.message ?: e.javaClass.simpleName
                )
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun onFaces(faces: List<Face>, imageWidth: Int) {
        val maxFaceWidth = faces.maxOfOrNull { it.boundingBox.width() } ?: 0
        val ratio = if (imageWidth > 0) maxFaceWidth.toFloat() / imageWidth.toFloat() else 0f

        val sb = StringBuilder()
        sb.append(getString(R.string.face_detection_faces, faces.size))
        val tracked = faces.count { it.trackingId != null }
        if (tracked > 0) sb.append(getString(R.string.face_detection_tracked, tracked))
        sb.append("\n")
        sb.append(getString(R.string.face_detection_ratio, ratio))
        infoText.text = sb.toString()

        val tooCloseNow = faces.isNotEmpty() && ratio > tooCloseWidthRatio
        if (tooCloseNow) {
            tooCloseStreak++
        } else {
            tooCloseStreak = 0
        }

        if (tooCloseStreak >= confirmFrames) {
            maybeWarnTooClose()
            // reset streak so we don't instantly retrigger on the very next frame
            tooCloseStreak = 0
        }
    }

    private fun maybeWarnTooClose() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWarningAtMs < warningCooldownMs) return
        lastWarningAtMs = now

        vibrateWarning()
        Toast.makeText(this, R.string.eye_too_close_warning, Toast.LENGTH_LONG).show()
        // Reuse eye-care notification channel; different ID to avoid overriding periodic reminders.
        EyeCareNotifications.notifyNow(this, id = 20001)
    }

    private fun vibrateWarning() {
        // minSdk is 35 in this project, so VibratorManager is always available.
        val vm = getSystemService(VibratorManager::class.java)
        val vibrator = vm.defaultVibrator
        vibrator.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
