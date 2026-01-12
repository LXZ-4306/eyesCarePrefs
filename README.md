# 护眼距离提醒（MyApplication876000）

一个 Android 应用：打开后会自动启动前置摄像头检测“靠近程度”（人脸宽度 / 画面宽度）。
当靠近程度 **> 0.75** 时，应用会在后台 **震动 + 弹窗提示“距离太近”**，用于护眼提醒。

> 说明：为了在你打开其他应用时也能弹窗，系统要求用户手动开启“显示在其他应用上层（悬浮窗）”权限。

---

## 功能概览

- **自动启动检测**：进入 `MainActivity` 后自动启动后台检测服务。
- **后台常驻检测**：使用 **前台服务（Foreground Service）** 持续运行，用于保持摄像头分析。
- **触发条件**：`ratio = maxFaceWidth / imageWidth`，当 `ratio > 0.75`。
- **提醒方式**：
  - 震动（主要提醒）
  - 弹窗 Activity（覆盖在其他应用上层）
- **灵敏度**：
  - 连续确认帧 `confirmFrames = 2`
  - 震动节流 `warningCooldownMs = 800ms`
  - 弹窗节流 `popupCooldownMs = 1200ms`

---

## 关键实现位置

- 检测与后台逻辑：`app/src/main/java/com/example/myapplication876000/service/FaceProximityMonitorService.kt`
- 启停服务入口：`app/src/main/java/com/example/myapplication876000/service/FaceProximityMonitor.kt`
- 弹窗页面：`app/src/main/java/com/example/myapplication876000/TooCloseAlertActivity.kt`
- 悬浮窗权限工具：`app/src/main/java/com/example/myapplication876000/OverlayPermission.kt`
- 设置页：`app/src/main/java/com/example/myapplication876000/EyeCareSettingsFragment.kt`

---

## 权限说明

在 `AndroidManifest.xml` 中包含：

- `CAMERA`：前置摄像头取帧（必须）
- `VIBRATE`：震动提醒（必须）
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_CAMERA`：前台服务 + 摄像头类型（必须）
- `SYSTEM_ALERT_WINDOW`：**显示在其他应用上层**（弹窗覆盖其它 App 必须，且需要用户在系统设置手动开启）
- `POST_NOTIFICATIONS`：用于前台服务的常驻通知（Android 会要求前台服务显示通知），以及项目内其他提醒功能

> 注意：`SYSTEM_ALERT_WINDOW` 不是运行时弹窗权限，必须跳到系统设置页面由用户手动开启。

---

## 如何运行 / 安装

### 1) 用 Android Studio 运行

- 直接 Run `app` 模块即可。
- 首次启动会请求 `CAMERA` 权限，并弹出对话框引导你开启悬浮窗权限。

### 2) 生成 APK（Debug）

在 Windows（cmd.exe）中：

```bat
cd /d "E:\Android studio\MyApplication876000"
gradlew.bat assembleDebug
```

生成的 APK 一般在：

- `app/build/outputs/apk/debug/app-debug.apk`

安装到手机即可独立运行（不依赖电脑持续连接）。

---

## 使用方式

1. 打开 App。
2. 授予 **相机权限**。
3. 按提示进入系统设置开启 **显示在其他应用上层（悬浮窗权限）**。
4. 退出到桌面或打开其他 App，只要检测到靠近程度 > 0.75：
   - 手机会震动
   - 会弹出“距离太近”的提示弹窗

---

## 常见问题（非常重要）

### Q1：为什么切到其他应用后没有弹窗？

最常见原因：

1) 没有开启 **悬浮窗权限**（显示在其他应用上层）。
- 解决：打开本 App，按提示跳转设置开启。

2) 系统限制后台启动界面/后台相机（部分 ROM 非常严格）。
- 本项目使用前台服务，但某些设备仍可能限制“后台调用相机”或“后台拉起 Activity”。
- 解决建议：
  - 把 App 加入电池优化白名单/后台无限制
  - 开启自启动（如果系统有）

### Q2：为什么 Android Studio 暂停/断开后就没提示了？

只要你安装了 APK，应用就能独立运行，不需要依赖 Android Studio。
但如果你在调试状态，系统/厂商可能因为调试进程状态产生额外限制。
建议：
- 直接安装 `app-debug.apk`，手动从手机启动测试。

### Q3：为什么必须有通知？我只要弹窗。

因为 Android 要求 **前台服务必须显示一个常驻通知**，否则服务会被系统立即停止。
本项目把“常驻通知”作为后台服务的保活手段，真正的提醒方式是：**震动 + 弹窗**。

---

## 可调整参数

在 `FaceProximityMonitorService.kt`：

- 阈值：`tooCloseWidthRatio = 0.75f`
- 灵敏度/节流：
  - `confirmFrames`
  - `warningCooldownMs`
  - `popupCooldownMs`

---

## 依赖

- CameraX：`androidx.camera:* (1.3.4)`
- ML Kit Face Detection：`com.google.mlkit:face-detection:16.1.6`
- WorkManager / Preference 等：用于项目内其他提醒功能

---

## 免责声明 / 限制

- 本项目的“距离”指标是启发式的（人脸框宽度比例），不等于真实厘米距离。
- 后台相机/后台拉起弹窗能力受系统和厂商限制，部分设备上可能无法完全保证。

