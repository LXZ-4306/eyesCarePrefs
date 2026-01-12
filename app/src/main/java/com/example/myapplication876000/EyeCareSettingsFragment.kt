package com.example.myapplication876000

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.example.myapplication876000.notification.EyeCareNotifications
import com.example.myapplication876000.service.FaceProximityMonitor

class EyeCareSettingsFragment : PreferenceFragmentCompat() {

    private val requestPostNotificationsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // If granted, we can safely post the test notification right away.
        if (granted) {
            tryNotifyTestNow()
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // If user enables eye-care and grants camera, start background monitoring.
        if (granted && EyeCarePrefs.isEnabled(requireContext())) {
            FaceProximityMonitor.start(requireContext())
        }
    }

    private lateinit var enabledPref: SwitchPreferenceCompat
    private lateinit var intervalPref: ListPreference
    private lateinit var dndStartPref: ListPreference
    private lateinit var dndEndPref: ListPreference
    private lateinit var testNowPref: Preference

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.eye_care_preferences, rootKey)

        enabledPref = requireNotNull(findPreference(EyeCarePrefs.KEY_ENABLED))
        intervalPref = requireNotNull(findPreference(EyeCarePrefs.KEY_INTERVAL_MINUTES))
        dndStartPref = requireNotNull(findPreference(EyeCarePrefs.KEY_DND_START_HOUR))
        dndEndPref = requireNotNull(findPreference(EyeCarePrefs.KEY_DND_END_HOUR))
        testNowPref = requireNotNull(findPreference("eye_care_test_now"))

        enabledPref.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, newValue ->
            val enabled = (newValue as? Boolean) ?: false
            if (enabled) {
                requestNotificationPermissionIfNeeded()
                requestOverlayPermissionIfNeeded()
                ensureCameraPermissionThenStartMonitor()
            } else {
                FaceProximityMonitor.stop(requireContext())
            }
            EyeCareReminderScheduler.sync(requireContext())
            true
        }

        intervalPref.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, _ ->
            EyeCareReminderScheduler.sync(requireContext())
            updateSummaries()
            true
        }

        val dndListener = Preference.OnPreferenceChangeListener { _, _ ->
            EyeCareReminderScheduler.sync(requireContext())
            updateSummaries()
            true
        }
        dndStartPref.onPreferenceChangeListener = dndListener
        dndEndPref.onPreferenceChangeListener = dndListener

        testNowPref.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            requestNotificationPermissionIfNeeded()
            tryNotifyTestNow()
            true
        }

        updateSummaries()
    }

    override fun onResume() {
        super.onResume()
        updateSummaries()
    }

    private fun updateSummaries() {
        intervalPref.summary = intervalPref.entry
        dndStartPref.summary = dndStartPref.entry
        dndEndPref.summary = dndEndPref.entry
    }

    private fun hasPostNotificationsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (!hasPostNotificationsPermission()) {
            // User may deny; we handle that gracefully when notifying.
            requestPostNotificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun tryNotifyTestNow() {
        if (!hasPostNotificationsPermission()) {
            // Permission denied: avoid triggering SecurityException.
            return
        }
        try {
            EyeCareNotifications.notifyNow(requireContext(), id = 10002)
        } catch (_: SecurityException) {
            // In rare cases (OEM restrictions / runtime changes) notify() may still throw.
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureCameraPermissionThenStartMonitor() {
        if (hasCameraPermission()) {
            FaceProximityMonitor.start(requireContext())
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun requestOverlayPermissionIfNeeded() {
        val ctx = requireContext()
        if (OverlayPermission.canDrawOverlays(ctx)) return

        AlertDialog.Builder(ctx)
            .setTitle("需要悬浮窗权限")
            .setMessage("为了在打开其他应用时也能弹窗提示距离过近，请开启“显示在其他应用上层”。")
            .setPositiveButton("去开启") { _, _ ->
                startActivity(OverlayPermission.createSettingsIntent(ctx))
            }
            .setNegativeButton("暂不") { _, _ -> }
            .show()
    }
}
