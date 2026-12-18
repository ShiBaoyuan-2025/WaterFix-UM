# WaterFix

Android native app for reporting faulty water facilities at Universiti Malaya (UM).
WIA2007 Mobile Application Development — group project.

**Current status:** Phase 1 — Authentication & Roles (M1) skeleton.
Working: register / login / role-based routing. Firebase credentials are placeholders — see setup below.

## Tech stack

- **Language / UI:** Kotlin, XML layouts, Activities, Kotlin Coroutines
- **Backend:** Firebase Authentication, Cloud Firestore, Firebase Storage, FCM
- **AI (planned):** Gemini Vision API via Retrofit/OkHttp
- **Build:** Gradle 8.14, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compileSdk 35

## Prerequisites

- Android Studio (Ladybug or newer) or JDK 17+
- Android SDK with platform 35 (already installed at `C:\Android\Sdk` on this machine)
- A Firebase project (you create it in the Firebase console)

## Firebase setup (REQUIRED before login/register works)

The checked-in `app/google-services.json` is a **placeholder** so the project compiles.
To make authentication actually work:

1. Go to <https://console.firebase.google.com> → Create a project (e.g. `waterfix`).
2. Add an Android app with package name **`com.um.waterfix`**.
3. Download `google-services.json` and replace `app/google-services.json`.
4. In the console, enable **Authentication → Sign-in method → Email/Password**.
5. Create a **Cloud Firestore** database, then:
   - In **Rules**, paste the contents of `firestore.rules` from this repo (see below) and publish, OR
   - for a quick semester prototype only, temporarily use test mode (open rules) — do **not** ship this.
6. Rebuild and run.

### Data model

```
users/{uid}                     # uid = Firebase Auth UID
  ├─ name: String
  ├─ email: String
  ├─ role: "student" | "staff" | "jpphb" | "admin"
  └─ createdAt: Long (epoch millis)
```

Passwords are managed by Firebase Authentication and are **never** written to Firestore.
Roles are read from Firestore (trusted source), never from client input.

## Build & run

Command line:

```bash
./gradlew assembleDebug
```

Then install to the running emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or simply open the folder in Android Studio and click **Run**.

## Project structure

```
app/src/main/java/com/um/waterfix/
├── WaterFixApp.kt              # Application, Firebase init
├── model/User.kt               # User data class + role constants
├── data/UserRepository.kt      # Auth + Firestore operations
├── ui/auth/LoginActivity.kt    # Login screen (launcher)
├── ui/auth/RegisterActivity.kt # Registration + role selection
├── ui/role/RoleRouterActivity.kt  # Route by Firestore role
├── ui/student/StudentHomeActivity.kt  # Placeholder — M2 will go here
└── ui/admin/AdminHomeActivity.kt      # Placeholder — M5 will go here
```

## Roadmap

- [x] M1 Authentication & roles
- [ ] M2 Water facility reporting (GPS + photo upload)
- [ ] M3 AI image classification (Gemini)
- [ ] M4 Issue tracking & map
- [ ] M5 Admin & maintenance dashboard
