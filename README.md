# SiteCalendar Android — Version 2 prototype

Native Android app built with Kotlin and Jetpack Compose.

## New in version 2
- Local persistence using Android SharedPreferences (tasks and diary entries remain after app restart).
- Daily activity creation and completion toggle.
- Calendar list showing saved activities across dates.
- Daily site diary: add dated progress / delay / safety / weather notes.
- Team and resource overview screens (currently illustrative sample figures).
- Responsive bottom navigation and construction-themed UI.

## Build an APK
1. Open this folder in Android Studio.
2. Let Gradle sync and install any requested Android SDK components.
3. Run on an Android emulator or connected device.
4. To create an APK: Build → Build Bundle(s) / APK(s) → Build APK(s).
5. Find the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Important limitations
This is still a prototype. Task and diary data are stored locally on one device; there is no login, cloud backup, multi-user sync or encrypted server. Team/equipment/material screens show illustrative placeholders, not editable registers. Calendar currently lists activities by date rather than displaying a full month grid. PDF reports, photo uploads, push notifications, weather integration and production-grade security are not included yet.


## Version 3 additions

- Site register: add worker names with trade/company/attendance notes, equipment with ID/status/hours, and materials with quantity/supplier/delivery notes.
- Export a daily PDF report using Android's document picker. The report includes the current day's activities and diary notes.
- Existing daily planner and site diary data continue to be stored locally on the device.

## Current limitations

This remains an offline prototype. Register items and reports are not synced to a server. Worker attendance is recorded as free-text notes rather than a clock-in system. Photo attachments, a month-grid calendar, user accounts, cloud backup, multi-user access, and automated notifications are not included yet. The PDF report is a simple one-page summary and may omit entries if the page fills. No real project, worker, or equipment data is preloaded beyond the sample dashboard content.

## Version 4 additions

- Visual month-grid calendar with previous/next month navigation.
- Dates containing scheduled activities are marked, and selecting a date filters the activity list.
- Existing task completion, diary, register and PDF export features remain available.

## Build verification

The project source has been updated, but an APK has not been built or tested here because this environment does not have Gradle or an Android SDK installed. Open the project in Android Studio and allow Gradle sync before running it on a device.


## Build an APK using GitHub (Android phone friendly)

1. Create a GitHub repository and upload the contents of this ZIP.
2. Keep the `SiteCalendarAndroid` folder at the repository root.
3. Open the repository's **Actions** tab.
4. Select **Build SiteCalendar APK**, then tap **Run workflow** (or wait for the first push build).
5. When the run finishes successfully, open it and download the **SiteCalendar-debug-apk** artifact.
6. Open the downloaded APK on your Android phone and allow installation from that source if Android asks.

This workflow builds a debug APK for testing. It does not publish the app to Google Play.
