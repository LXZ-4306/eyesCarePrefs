package com.example.myapplication876000.service

import android.Manifest
import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.myapplication876000.OverlayPermission
import com.example.myapplication876000.R
import com.example.myapplication876000.TooCloseAlertActivity
import com.example.myapplication876000.notification.EyeCareNotifications
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

/**
 * Foreground service that keeps the front camera running and monitors how "close" the face is.
 *
 * Contract:
 * - Input: front camera frames
 * - Output: if (ratio > 0.75) => post a warning notification + vibrate (with short cooldown)
 * - Runs as a foreground service because Android doesn't allow camera access from a normal
 *   background service.
 */
class FaceProximityMonitorService : Service(), LifecycleOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)

    private val tooCloseWidthRatio = 0.75f

    // Make it more sensitive: shorter cooldown.
    private val warningCooldownMs = 800L
    private var lastWarningAtMs: Long = 0L

    // Reduce jitter but keep it responsive.
    private val confirmFrames = 2
    private var tooCloseStreak = 0

    private var cameraProvider: ProcessCameraProvider? = null

    private val detector by lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    // Keep the last status for the foreground notification.
    @Volatile private var lastRatio: Float = 0f
    @Volatile private var lastFaceCount: Int = 0
    @Volatile private var lastStatusAtMs: Long = 0L

    private val nm by lazy { NotificationManagerCompat.from(this) }

    // Prevent rapid re-launch of the popup activity.
    private val popupCooldownMs = 1_200L
    private var lastPopupAtMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Permission can be revoked at runtime. If we can't use camera, stop.
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "CAMERA permission missing; stopping service")
            stopSelf()
            return START_NOT_STICKY
        }

        Log.d(TAG, "Starting foreground service")
        startForeground(NOTIFICATION_ID, buildForegroundNotification())
        startCameraIfNeeded()

        // If killed, try to restart. Note: OEMs may still restrict background camera.
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraProvider?.unbindAll()
        cameraProvider = null
        detector.close()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    private fun buildForegroundNotification(): Notification {
        EyeCareNotifications.ensureChannel(this)

        val status = if (lastFaceCount > 0) {
            "人脸:${lastFaceCount}  靠近度:${String.format("%.2f", lastRatio)}"
        } else {
            "未检测到人脸（请保持前摄无遮挡）"
        }

        return androidx.core.app.NotificationCompat.Builder(this, EyeCareNotifications.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("护眼后台监测已开启")
            .setContentText(status)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(
                "正在后台检测与屏幕距离。\n$status\n阈值>0.75 将震动提醒"
            ))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateForegroundNotificationThrottled() {
        val now = SystemClock.elapsedRealtime()
        // Don’t spam NotificationManager; update at most ~2 times/second.
        if (now - lastStatusAtMs < 500L) return
        lastStatusAtMs = now
        try {
            nm.notify(NOTIFICATION_ID, buildForegroundNotification())
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to update foreground notification", e)
        }
    }

    private fun startCameraIfNeeded() {
        if (cameraProvider != null) return

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder().build()

                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(ContextCompat.getMainExecutor(this)) { imageProxy ->
                    analyze(imageProxy)
                }

                val selector = CameraSelector.DEFAULT_FRONT_CAMERA

                provider.unbindAll()
                provider.bindToLifecycle(this, selector, preview, analysis)

                lifecycleRegistry.currentState = Lifecycle.State.STARTED
                Log.d(TAG, "Camera bound successfully")
            } catch (t: Throwable) {
                // This is the #1 reason it "doesn't work in other apps": OEM blocks camera in background.
                Log.e(TAG, "Failed to bind camera in foreground service", t)
                lastFaceCount = 0
                lastRatio = 0f
                updateForegroundNotificationThrottled()
            }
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
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun onFaces(faces: List<Face>, imageWidth: Int) {
        val maxFaceWidth = faces.maxOfOrNull { it.boundingBox.width() } ?: 0
        val ratio = if (imageWidth > 0) maxFaceWidth.toFloat() / imageWidth.toFloat() else 0f

        lastFaceCount = faces.size
        lastRatio = ratio
        updateForegroundNotificationThrottled()

        val tooCloseNow = faces.isNotEmpty() && ratio > tooCloseWidthRatio
        if (tooCloseNow) {
            tooCloseStreak++
        } else {
            tooCloseStreak = 0
        }

        if (tooCloseStreak >= confirmFrames) {
            Log.d(TAG, "Too close detected, ratio=$ratio")
            maybeWarnTooClose()
            tooCloseStreak = 0
        }
    }

    private fun maybeWarnTooClose() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWarningAtMs < warningCooldownMs) return
        lastWarningAtMs = now

        // Primary signal: vibrate.
        vibrateWarningSafely()

        // Secondary signal: popup (not a notification).
        showPopupSafely(lastRatio)
    }

    private fun showPopupSafely(ratio: Float) {
        if (!OverlayPermission.canDrawOverlays(this)) {
            Log.d(TAG, "Overlay permission missing; cannot show popup over other apps")
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastPopupAtMs < popupCooldownMs) return
        lastPopupAtMs = now

        try {
            val i = Intent(this, TooCloseAlertActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(TooCloseAlertActivity.EXTRA_RATIO, ratio)
            startActivity(i)
        } catch (t: Throwable) {
            // Some OEMs block background starts; vibration still happened.
            Log.w(TAG, "Failed to launch alert activity", t)
        }
    }

    private fun notifyWarningSafely() {
        // Best-effort: if user disabled notifications, vibration still works.
        val hasPostPermission = NotificationManagerCompat.from(this).areNotificationsEnabled() &&
            (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

        if (!hasPostPermission) {
            Log.d(TAG, "Notifications not allowed; skipping notification")
            return
        }

        try {
            EyeCareNotifications.notifyNow(this, id = 30001)
        } catch (e: SecurityException) {
            Log.w(TAG, "notify() SecurityException", e)
        }
    }

    private fun vibrateWarningSafely() {
        try {
            val vm = getSystemService(VibratorManager::class.java)
            val vibrator = vm.defaultVibrator
            vibrator.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: SecurityException) {
            Log.w(TAG, "vibrate SecurityException", e)
        }
    }

    companion object {
        private const val TAG = "FaceProximityService"
        const val NOTIFICATION_ID = 40001
    }
}
