# M3 Integration Checklist (English)

## Already present in the existing team project? Verify instead of overwriting

- `app/build.gradle.kts`: Kotlin/Android plugin, Retrofit 2.11.0, Gson converter 2.11.0, OkHttp 4.12.0, coroutines, AndroidX lifecycle and activity dependencies; `buildFeatures { buildConfig = true }`.
- The app module must define `BuildConfig.GEMINI_API_KEY` for **both** debug and release build types. Debug reads a safely escaped `GEMINI_API_KEY` from root `local.properties`; release should use an empty value. **Do not add a second `android {}` block or duplicate buildTypes.**
- `app/src/main/AndroidManifest.xml`: has `android.permission.INTERNET`, and inside its existing `<application>`: 

  ```xml
  <activity android:name=".m3_ai.ImageClassificationActivity" android:exported="false" />
  ```

- There should be **one intended** launcher (`MAIN` and `LAUNCHER`) for the team app, normally M1 `LoginActivity` if your team has agreed on this. Do not make M3 the launcher in the final shared commit.
- `app/src/main/java/com/um/waterfix/core/Constants.kt`: must provide `REPORT_CATEGORIES`, `REPORT_SEVERITIES`, `CATEGORY_LEAKING_PIPE`, `CATEGORY_BROKEN_FAUCET`, `CATEGORY_WATER_COOLER`, `CATEGORY_DRAINAGE`, `CATEGORY_LAKE_POLLUTION`, `CATEGORY_OTHER`, and LOW/MEDIUM/HIGH/CRITICAL severity constants.

### Example Gradle additions only, NOT a full replacement

```kotlin
import java.util.Properties

val localConfig = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val safeGeminiKey = (localConfig.getProperty("GEMINI_API_KEY") ?: "")
    .replace("\\", "\\\\").replace("\"", "\\\"")

// Merge these into your existing android {} block:
buildFeatures { buildConfig = true }

// Merge this into your existing buildTypes { debug {} }:
buildConfigField("String", "GEMINI_API_KEY", "\"$safeGeminiKey\"")

// Merge this into your existing buildTypes { release {} }:
buildConfigField("String", "GEMINI_API_KEY", "\"\"")

// Merge these into existing dependencies {}:
implementation("com.squareup.retrofit2:retrofit:2.11.0")
implementation("com.squareup.retrofit2:converter-gson:2.11.0")
implementation("com.squareup.okhttp3:okhttp:4.12.0")
```

Do not overwrite current team `build.gradle.kts` or Manifest from an older snapshot. The `local.properties` file, Google API key, and any real Firebase secrets are **not included** in this ZIP.

## Local verification sequence

1. Android Studio: **Sync Project with Gradle Files → Rebuild Project → Run**.
2. In the app, navigate to M3. For isolated local testing only, you can temporarily set M3 as the sole launcher, then restore the team launcher before committing.
3. Pick a real water-facility image, analyze and check `tag:WaterFixM3` logs. A 503 may be retried up to two more times. Retry quota can be limited on free-tier projects.
4. Check classification category, severity, suggested unit, manual review, and M2 result extras.
5. Run `./gradlew :app:testDebugUnitTest` (on Windows `gradlew.bat :app:testDebugUnitTest`).
6. Before committing: `git status` and `git diff --cached`; ensure no `local.properties`, API key, real photos, credentials, local SDK settings, or unrelated teammates' files are staged.

## Known constraints

- M3 is a coursework prototype. A debug APK with an embedded key is not secure for public distribution.
- The model can be overloaded; HTTP 503 is temporary server rejection and retry is not guaranteed to succeed.
- Unknown categories / malformed JSON must be reviewed manually, not written to reports automatically.
- The M2 developer must wire the ActivityResult launcher (see `docs/M3_M2_CONTRACT.md`).
