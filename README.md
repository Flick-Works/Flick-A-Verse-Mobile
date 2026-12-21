# Flick-a-Verse Mobile

> A sleek, native Android series & watchlist tracker built with **Kotlin**, **Jetpack Compose**, and **Firebase** — designed to keep everything you watch organized in one clean place.

---

## Why Flick-a-Verse?

Most watchlist apps feel cluttered, slow, or packed with ads and features you never asked for. **Flick-a-Verse Mobile** was built to solve one simple problem:

**Track every show and series you watch with speed, clarity, and a modern dark UI.**

Whether you're keeping track of ongoing seasons, switching between multiple shows, or managing your personal library on the go, Flick-a-Verse gives you a distraction-free Android experience that syncs cleanly in the cloud.

---

## What It Does (Key Features)

- **Personal Series Library** — Browse your watchlist in a clean 2-column grid with status filters so you always know what you're watching, finished, or planning next.
- **Season & Progress Tracking** — Open any series card to view its poster, full details, and update your progress effortlessly.
- **TVMaze Search & Autofill** — Quickly search shows and fetch poster artwork automatically using the public TVMaze API.
- **Cloud Sync & Offline Cache** — Backed by Firebase Authentication and Cloud Firestore, with local caching so your library opens fast even on slow connections.
- **Google Sign-In & Email Auth** — Secure sign-in using Credential Manager Google Sign-In or Email/Password.
- **Custom Profile & Liquid Glass UI** — Modern Material 3 + Jetpack Compose interface with custom navigation, smooth splash animations, and profile management.
- **Built-in Admin Controls** — Manage series entries, user approvals, and access cleanly from inside the app.

---

## Tech Stack

| Layer | Technology |
|---|---|
| **Language** | Kotlin |
| **UI Framework** | Jetpack Compose + Material 3 |
| **Auth & Database** | Firebase Authentication & Cloud Firestore |
| **Metadata / Posters** | TVMaze Public API |
| **Image Loading** | Coil Compose |
| **Async / State** | Kotlin Coroutines |
| **Minimum Android** | Android 8.0 (API 26) |

---

## Note on Configuration

For security, private Firebase configuration files (such as `app/google-services.json`, `.env`, and `local.properties`) are **intentionally excluded** via `.gitignore` and are not included in this public repository.

---

## License

**All Rights Reserved — Copyright (c) 2026 Flick (Vansh Patel / Flick-Works)**

This repository is public for **viewing and evaluation only**. You **must obtain written permission** from Flick before copying, modifying, redistributing, compiling, or using any part of this code or app. See the [LICENSE](./LICENSE) file for full terms.

---

Built by **[Flick-Works](https://github.com/Flick-Works)**
