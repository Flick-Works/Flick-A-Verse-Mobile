# Flick-A-Verse (Android)

Native Android companion app for **Flick-a-Verse**, built with **Kotlin**, **Jetpack Compose**, **Firebase Authentication**, and **Cloud Firestore**.

## Features
- **Modern Compose UI:** Dark/Light theme support, animated liquid-glass bottom navigation bar with drag-to-switch, and side drawer filters.
- **Firebase Auth & Google Sign-In:** Email/Password authentication and Credential Manager Google Sign-In.
- **Admin Studio:** Add/edit/delete series with auto-fill search, poster URL or image upload, and season progress tracking.
- **Super Admin Panel:** Approve, ban, soft-delete (30-day restore window), or manage other users' series collections.
- **Offline Cache:** Instant startup with local caching synced to Cloud Firestore.

## Setup
1. Open the project in **Android Studio**.
2. Place your `google-services.json` inside `app/` (gitignored).
3. Sync Gradle and run on an emulator or physical device.
