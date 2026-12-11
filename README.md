# SmartChargingMode

An offline, native Android battery monitor and customizable charging dashboard, written in Kotlin with Jetpack Compose. Supports Android 8.0+ (API 26), including the OnePlus 10 Pro on Android 15. No account, network access, or special device access is required.

## Install the APK

1. Open [Actions](https://github.com/HassanArain-cyber/SmartChargingMode/actions), select **Android APK**, and open a successful run for the desired branch or commit.
2. Download **SmartChargingMode-debug-apk**, unzip it, and transfer `app-debug.apk` to the phone. GitHub may require you to sign in to download artifacts. Artifacts expire according to repository settings.
3. Open the APK on the phone and allow installation from that source when Android asks. This is a debug-signed build, not a Play Store release. Only install artifacts from a run you trust. Updates must use the same signing key; a differently signed version requires uninstalling the old one (which removes its data).

In Android Studio, open the repository and build the `app` module, or run `./gradlew assembleDebug testDebugUnitTest` with JDK 17 and Android SDK 35. The output is `app/build/outputs/apk/debug/app-debug.apk`. CI verifies the package and signature and publishes it as an artifact.

## Usage

Open the app for live readings, even on battery. Choose **Open charging dashboard** for the immersive view. **Customize** changes its wallpaper, colors, text/battery size, screen-awake duration and widget visibility/order. Wallpaper is copied into private app storage and remains available without gallery permission. Temperature history persists across restarts; use the explicit reset in Customize to begin again. History is sampled once per second while the app screen is running, not continuously when the app is stopped.

When the app is in the foreground, plugging in opens the charging dashboard. Otherwise the system sends a power-connected broadcast and the app offers a notification to open it; allow notifications when prompted (Android 13+) and enable them in system settings if denied. The dashboard closes on disconnect; if opened from its notification, the activity finishes. A manually opened overview remains available. Android may delay or suppress broadcasts or notifications due to device-specific battery management, a force-stop, or user settings. Launch the app at least once after installation. Android 10+ restricts background activity launches; this app does not attempt to bypass those restrictions or guarantee lock-screen display. Some OEMs restrict background apps further.

The screen-awake setting is active only in the charging dashboard while connected. After the selected time (30 seconds, 50 seconds, 1, 2, or 3 minutes), the app releases its keep-awake flag and Android's normal timeout applies. **Never** keeps that flag while the charging dashboard is visible and connected. Unplugging or leaving the dashboard releases it; the app never forces the display off.

## Measurements and limitations

Battery percentage, temperature, status and voltage come from Android's battery broadcast. Current is the signed `BATTERY_PROPERTY_CURRENT_NOW`, converted from microamps to mA; positive/negative is normally charging/discharging, though OEM conventions and accuracy vary. Zero or unsupported current is displayed as unavailable. Estimated battery-side power is the magnitude of voltage × current and can describe charging or discharging; it is not USB input power or a charger rating. Hardware may omit or misreport readings. Display resolution and logical density are Android metrics; the physical diagonal is only an approximation based on the device-reported x/y DPI, which some manufacturers report inaccurately. No measurement is hardcoded for a particular phone.
