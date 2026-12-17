# Flick-A-Verse (Android) — Technical & Product Context (`APP_CONTEXT.md`)

> **Audit Scope:** Read-only technical audit of `C:\Users\Vansh\AndroidStudioProjects\Flick-A-Verse`.

---

## 1. Project Overview & Tech Stack

### App Purpose & Core User Journey
**Flick-A-Verse** is a native Android series & watchlist tracker built with Jetpack Compose and backed by **Firebase Authentication** and **Cloud Firestore**.
- **Core User Journey:**
  1. **Startup Splash:** 900ms animated splash screen (`Flick-a-Verse` logo + `CircularProgressIndicator`) in `MainActivity.kt`.
  2. **Authentication (`LoginScreen.kt`):** Users sign in via Email/Password or Google Sign-In (Credential Manager), or create a new account. New accounts are created with `status = "pending"` and blocked from entering the app until approved by the Super Admin (`flick@flickaverse.app`).
  3. **Dashboard / Library (`MainActivity.kt`):** Displays the user's personal series collection in a 2-column grid with status filtering (`All`, `Watching`, `Completed`, `Plan to Watch`, `On Hold`, `Dropped`), live search, and a liquid-glass bottom navigation bar (`Library`, `Watching`, `Done`, `Studio`).
  4. **Series Detail (`SeriesDetailScreen.kt`):** Tapping any series card opens a full-screen detail view with poster, season progress, status, notes, and Edit/Delete actions.
  5. **Admin Studio (`AdminStudioScreen.kt`):** Add or edit series with TVMaze API search/autofill, a **Fetch TVMaze** poster button, or gallery image upload (compressed base64).
  6. **Profile (`ProfileScreen.kt`):** Accessible from the left navigation drawer (`My Profile`). Displays circular avatar (gallery upload), editable `username` & `bio`, auto-generated 6-digit `friend_id`, and a 3-column Instagram-style poster grid.
  7. **Super Admin (`SuperAdminScreen.kt`):** Accessible to `flick@flickaverse.app`. Lists all users, supports Approve / Ban / Soft-Delete (30-day restore window), and lets the Super Admin inspect any user's full dashboard view (read-only, without bottom navbar).

### Tech Stack & Exact Versions
- **AGP:** `9.2.1` (`gradle/libs.versions.toml`)
- **SDK:** `compileSdk = 36`, `minSdk = 26`, `targetSdk = 35` (`app/build.gradle.kts`)
- **JVM Target:** `JavaVersion.VERSION_17` / `JvmTarget.JVM_17`
- **Compose BOM:** `2024.12.01` (`androidx.compose:compose-bom:2024.12.01`)
- **Activity Compose:** `1.9.3`
- **Material:** Material 3 (`androidx.compose.material3:material3`) + `material-icons-extended`

### Libraries & Dependencies (`app/build.gradle.kts`)
- **Firebase:** `com.google.firebase:firebase-bom:33.7.0` (`firebase-auth-ktx`, `firebase-firestore-ktx`)
- **Google Sign-In:** `androidx.credentials:credentials:1.3.0`, `androidx.credentials:credentials-play-services-auth:1.3.0`, `com.google.android.libraries.identity.googleid:googleid:1.1.1`
- **Image Loading:** `io.coil-kt:coil-compose:2.7.0`
- **Coroutines:** `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0`
- **Liquid Glass UI:** `io.github.kyant0:backdrop:1.0.6`, `io.github.kyant0:shapes:1.2.0`
- **DI / Room / DataStore / Navigation Compose:** Not implemented yet (uses single-activity state-driven navigation + `SharedPreferences` JSON cache).

---

## 2. Project Structure & Key Files

```text
app/src/main/java/com/flickworks/flickaverse/
├── MainActivity.kt          # Single-activity host, splash, drawer, dashboard grid, state-driven screen routing, SharedPreferences cache
├── FirebaseRepo.kt          # FirebaseAuth & FirebaseFirestore singleton (series CRUD, user approval/ban/soft-delete, profile & 6-digit friend_id)
├── LoginScreen.kt           # Email/Password + Credential Manager Google Sign-In + Signup + pending/banned/deleted checks
├── AdminStudioScreen.kt     # Add/Edit series form, TVMaze search/autofill, "Fetch TVMaze" poster button, gallery image upload
├── SeriesDetailScreen.kt    # Full-screen series detail view with poster, progress, notes, edit/delete triggers
├── ProfileScreen.kt         # Instagram-style profile: avatar upload, editable username/bio, 6-digit friend_id, 3-column series grid
├── SuperAdminScreen.kt      # User management (approve, ban, 30-day soft-delete/restore, inspect user's dashboard)
└── LiquidBottomNav.kt       # Custom liquid-glass bottom navigation bar with hold-and-drag tab switching
```

### Architecture Pattern
- **Single-Activity, State-Driven Compose Architecture** (no Jetpack Navigation Component, no ViewModels, no Hilt/Koin).
- State lives in `remember { mutableStateOf(...) }` inside `FlickAVerseApp` (`MainActivity.kt`) and individual screens, calling `FirebaseRepo` suspend functions via `rememberCoroutineScope()`.

---

## 3. Data Models & Firebase Schema

### Data Classes (`FirebaseRepo.kt` & `MainActivity.kt`)
- **`SeriesItem`**:
  - `id: Int` (legacy/local numeric hash)
  - `docId: String` (Firestore document ID)
  - `userId: Int`
  - `title: String`
  - `year: Int?`
  - `seasonsTotal: Int`
  - `seasonsWatched: Int`
  - `status: String` (`"Plan to Watch"`, `"Watching"`, `"Completed"`, `"On Hold"`, `"Dropped"`)
  - `description: String?`
  - `posterPath: String?` (URL or `data:image/jpeg;base64,...`)
- **`AppUser`**:
  - `id: Int`, `username: String`, `email: String`, `role: String`, `status: String`, `seriesCount: Int`
- **`UserProfile`**:
  - `email: String = ""`, `username: String = ""`, `bio: String = ""`, `photoUrl: String = ""`, `friendId: String = ""`

### Firestore Collections
1. **`users/{normalized_email}`**
   - `email`: string (lowercase)
   - `role`: `"super_admin"` (for `flick@flickaverse.app`) | `"user"`
   - `status`: `"approved"` | `"pending"` | `"banned"` | `"deleted"`
   - `created_at`: ISO-8601 string
   - `username`: string
   - `bio`: string
   - `photo_url`: string (base64 data URI)
   - `friend_id`: 6-digit string (e.g. `"518673"`)
   - `deleted_at` / `delete_after`: ISO-8601 strings (for 30-day soft delete)
2. **`series/{autoId}`**
   ```json
   {
     "owner_email": "flick@flickaverse.app",
     "title": "The Mentalist",
     "year": 2008,
     "seasons_total": 7,
     "seasons_watched": 1,
     "status": "Watching",
     "description": "Patrick Jane...",
     "poster_path": "https://static.tvmaze.com/...",
     "updated_at": "2026-12-13T17:00:00Z"
   }
   ```

### Local Caching
- `MainActivity.kt` caches the active user's `series` list as a JSON array in `SharedPreferences` for instant startup rendering before `FirebaseRepo.fetchSeries(targetEmail)` completes.

---

## 4. Core Business Logic & Workflows

- **Auth & Approval Gate:** `LoginScreen.kt` authenticates with Firebase Auth, then calls `FirebaseRepo.ensureUserDoc(email)`. Non-super-admin users with `status != "approved"` are signed out immediately with a status-specific message (`pending`, `banned`, or `deleted`).
- **Series CRUD:** `FirebaseRepo.fetchSeries(email)` queries `series` where `owner_email == email` and sorts client-side by `title`. `AdminStudioScreen.kt` handles both creating (`add`) and updating (`set`/`update`) documents.
- **TVMaze Integration & Poster Handling:** `AdminStudioScreen.kt` queries `https://api.tvmaze.com/singlesearch/shows?q=...` on `Dispatchers.IO` for autofill and the **Fetch TVMaze** button. Gallery uploads are resized/compressed to JPEG base64 (`data:image/jpeg;base64,...`) and decoded for Coil via `decodePosterModel()`.
- **Search & Filtering:** Performed **client-side** in `MainActivity.kt` over the loaded `series` list by `activeStatus` and search query.
- **Super Admin User Inspection:** `SuperAdminScreen.kt` triggers `onInspectUser(email)` in `MainActivity.kt`, which sets `inspectingUserEmail`, reloads `series` for that email, hides `LiquidBottomTabs`, and replaces the drawer menu icon with a Close/Back button.

---

## 5. UI, Navigation & Design System

- **Navigation:** State-based routing in `MainActivity.kt` (`showSplash`, `showProfile`, `showSuperAdmin`, `selectedSeries`, `showAdminStudio`, `bottomTab`). No `NavHost`.
- **Theme & Typography:**
  - Dark (`0xFF0A090C` bg, `0xFF141216` card) and Light (`0xFFF6F6F9` bg, `Color.White` card) mode toggle in Settings.
  - Accent color: `CinemaRed = Color(0xFFE50914)`.
  - Fonts: `SyneFont` (headings/brand) and `ManropeFont` (body/labels).
  - Branding: `R.drawable.flick_logo`.
- **Reusable Components:** `LiquidBottomTabs` / `LiquidBottomTab` (`LiquidBottomNav.kt`), `decodePosterModel()` (`ProfileScreen.kt` / `AdminStudioScreen.kt`).

---

## 6. Performance, Constraints & Known Limitations

- **Client-Side Filtering & Unpaginated Reads:** `fetchSeries(email)` loads all series documents for a user at once (no pagination).
- **Base64 Images in Firestore:** Storing uploaded posters and profile photos as base64 strings inside Firestore documents is subject to Firestore's 1 MiB document size limit; Firebase Storage is not used.
- **Duplicate Helpers:** `decodePosterModel()` exists locally in multiple screens rather than a shared `Utils.kt`.
- **No ViewModel / Unit Tests:** All state is held in Composables; automated UI/unit tests are not implemented yet.

---

## 7. Quick Reference for Future Development

- **Adding a New Screen:** Create a `@Composable` file in `app/src/main/java/com/flickworks/flickaverse/`, add a boolean/state flag in `MainActivity.kt` (`FlickAVerseApp`), and handle back-navigation state cleanly (e.g., `returnToProfile`).
- **Adding Firestore Fields:** Update `FirebaseRepo.kt` (`UserProfile`, `SeriesItem`, `fetch*`, `update*`) and keep `MainActivity.kt` `SharedPreferences` JSON serialization in sync if cached.
- **Consistent Styling:** Use `SyneFont` for titles, `ManropeFont` for body text, `CinemaRed (0xFFE50914)` for primary accents, and `CircleShape` / `RoundedCornerShape(14.dp)` for buttons and inputs.
