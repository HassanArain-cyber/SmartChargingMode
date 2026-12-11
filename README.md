# SmartChargingMode

An offline, native Android battery monitor and customizable charging dashboard, written in Kotlin with Jetpack Compose. Supports Android 8.0+ (API 26), including the OnePlus 10 Pro on Android 15. No account or network access is required. Background monitoring is optional and requires an ongoing Android foreground service.

## Install the APK

1. Open [Actions](https://github.com/HassanArain-cyber/SmartChargingMode/actions), select **Android APK**, and open a successful run for the desired branch or commit.
2. Download **SmartChargingMode-debug-apk**, unzip it, and transfer `app-debug.apk` to the phone. GitHub may require you to sign in to download artifacts. Artifacts expire according to repository settings.
3. Open the APK on the phone and allow installation from that source when Android asks. This is a debug-signed build, not a Play Store release. Only install artifacts from a run you trust. Updates must use the same signing key; a differently signed version requires uninstalling the old one (which removes its data).

In Android Studio, open the repository and build the `app` module, or run `./gradlew assembleDebug testDebugUnitTest` with JDK 17 and Android SDK 35. The output is `app/build/outputs/apk/debug/app-debug.apk`. CI verifies the package and signature and publishes it as an artifact.

## Usage

Open the app for live readings, even on battery. Choose **Open charging dashboard** for the immersive view. **Customize** changes its wallpaper, colors, independent widget text and battery percentage sizes, screen-awake duration and widget visibility/order. Wallpaper is copied into private app storage and remains available without gallery permission. Temperature history persists across restarts; use the explicit reset in Customize to begin again. History is sampled once per second while the app is visible and on Android battery broadcasts while the optional background monitor is active.

When the app is visible, plugging in opens the charging dashboard. To receive charging alerts when the app is closed, tap **Enable background monitoring** in the battery overview and allow notifications. This starts a user-initiated foreground service with an ongoing notification and a Stop action. It dynamically listens for battery changes and records temperature history. Unplugging cancels the charging alert; the dashboard returns to the overview or finishes if opened via the charging notification. The monitor itself remains active until stopped. No wake lock, overlay, boot receiver, or forced activity launch is used.

Android 10+ restricts background activity launches. Tap the charging notification to open the dashboard. Android or OnePlus battery management may stop the service or delay updates. If stopped, force-stopped, or after restarting the phone, reopen the app and enable monitoring again. If notifications are denied, charging alerts will not appear. The special-use foreground service is intended for this explicitly user-enabled offline monitor; Play Store distribution would require policy review.

The screen-awake setting is active only in the charging dashboard while connected. After the selected time (30 seconds, 50 seconds, 1, 2, or 3 minutes), the app releases its keep-awake flag and Android's normal timeout applies. **Never** keeps that flag while the charging dashboard is visible and connected. Unplugging, opening settings, or leaving the foreground releases it; the app never forces the display off.

## Advanced dashboard customization (v1.2)

In **Customize**, enable **Free placement**, then select **Edit widget positions and sizes**. Select a widget from the menu or tap its card; use the width, horizontal/vertical position and individual text-size sliders, or press and hold the card and drag it. A full-width widget has no horizontal travel until its width is reduced. The preview includes all widgets; visibility switches control which appear on the actual dashboard. Widget opacity, layout, visibility and normalized coordinates are saved locally. Reset all positions and sizes restores the default arrangement; switch back to the stacked list at any time.

The free layout uses a 720-dp scrollable canvas with normalized coordinates so positions adapt to display width. Widgets may intentionally overlap; the editor brings the selected widget to the front. The individual size controls apply to free placement; the original global size controls apply to the stacked list. The battery overview always shows all readings.

## Measurements and limitations

Battery percentage, temperature, status and voltage come from Android's battery broadcast. Current is the signed `BATTERY_PROPERTY_CURRENT_NOW`, converted from microamps to mA; positive/negative is normally charging/discharging, though OEM conventions and accuracy vary. Zero is a valid measurement; the Android unsupported-value sentinel is displayed as unavailable. Estimated battery-side power is the magnitude of voltage × current and can describe charging or discharging; it is not USB input power or a charger rating. Hardware may omit or misreport readings. Display resolution and logical density are Android metrics; the physical diagonal is only an approximation based on the device-reported x/y DPI, which some manufacturers report inaccurately. No measurement is hardcoded for a particular phone.

## Tests

The GitHub Actions workflow runs JVM unit tests for battery percentage, unit conversion, power, unavailable readings, temperature extrema, layout persistence and drag bounds, and verifies the APK signature. Device behavior still needs testing on the OnePlus 10 Pro: enable monitoring, background the app, connect/disconnect power, tap the notification, verify timer expiry and wallpaper persistence, then stop monitoring. No physical-device or emulator test is claimed.
