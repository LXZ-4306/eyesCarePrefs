package com.example.myapplication876000

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.myapplication876000.service.FaceProximityMonitor

class MainActivity : AppCompatActivity() {

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            FaceProximityMonitor.start(this)
            requestOverlayPermissionIfNeeded()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        EyeCareReminderScheduler.sync(this)

        // Auto-start distance monitoring as soon as the app opens.
        ensureCameraPermissionThenStartMonitor()

        // Needed to show "popup" warning over other apps.
        requestOverlayPermissionIfNeeded()

        findViewById<Button>(R.id.openSettingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun ensureCameraPermissionThenStartMonitor() {
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCameraPermission) {
            FaceProximityMonitor.start(this)
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun requestOverlayPermissionIfNeeded() {
        if (OverlayPermission.canDrawOverlays(this)) return

        AlertDialog.Builder(this)
            .setTitle("需要悬浮窗权限")
            .setMessage("为了在你打开其他应用时也能弹窗提示距离过近，请在下一页开启“显示在其他应用上层”。")
            .setPositiveButton("去开启") { _, _ ->
                startActivity(OverlayPermission.createSettingsIntent(this))
            }
            .setNegativeButton("暂不") { _, _ -> }
            .show()
    }
}