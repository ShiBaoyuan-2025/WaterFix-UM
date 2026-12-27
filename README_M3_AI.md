# WaterFix-UM — Module 3: AI Image Classification

**Course:** WIA2007 Mobile Application Development (OCC5)  
**Module:** M3 — Image Classification  
**Branch:** `feat/m3-ai`  
**Target:** Existing native Android (Kotlin/XML) WaterFix team project.

## Scope of this upload

This archive is an **M3-only Git overlay**, not an independent Android Studio project.
It contains six Kotlin source files, M3 XML UI/resources, a mapper unit test,
and M3 integration/testing/AI-use documentation, organized in their intended repository paths.

It **does not replace** the team's `app/build.gradle.kts`, `AndroidManifest.xml`,
`firebase.json`, `google-services.json`, `functions/`, `scripts/`, or other modules.
These shared files must be integrated separately with the team as needed.

## Features

1. Select a gallery image and immediately copy it to the app's private cache to avoid transient URI permission failures.
2. Inspect bitmap dimensions, downsample and JPEG-compress the selected image, then base64-encode it for Gemini.
3. Call the Gemini `generateContent` endpoint directly with `gemini-3.5-flash-lite` using Retrofit/Gson/OkHttp.
4. Request structured JSON and normalize category and severity to existing `core/Constants.kt` values.
5. Return eligible suggestions to M2 using Activity result extras; unclear classifications require manual review.
6. Log non-secret request diagnostics and automatically retry **HTTP 503 only** (three attempts max, 1s/2s backoff).

## Merge into the existing project

1. Checkout `feat/m3-ai` in your **local clone** of WaterFix-UM. Check `git status` first; resolve or back up unrelated local changes before copying anything.
2. **Unzip** this archive and copy the contained `app/` and `docs/` directories **into the existing repo root**, merging folders. Do not add a second nested `app/` directory.
3. Six Kotlin files belong under `app/src/main/java/com/um/waterfix/m3_ai/`.
4. XML goes under `app/src/main/res/layout`, `drawable`, and `values` as provided. Unit test goes under `app/src/test/...`.
5. If you already have the same file(s), review Git diff before replacing; preserve teammate changes.
6. Read `M3_INTEGRATION_CHECKLIST.md` before running and committing.

### Suggested Git commands (run from repository root)

```sh
git status
git add app/src/main/java/com/um/waterfix/m3_ai app/src/main/res/layout/activity_ai_classification.xml app/src/main/res/drawable/wf_blue_card.xml app/src/main/res/drawable/wf_white_card.xml app/src/main/res/drawable/wf_yellow_card.xml app/src/main/res/values/m3_colors.xml app/src/main/res/values/m3_strings.xml app/src/test/java/com/um/waterfix/m3_ai docs/M3_M2_CONTRACT.md docs/M3_TEST_PLAN.md docs/M3_AI_USAGE_LOG.md README_M3_GITHUB.md M3_INTEGRATION_CHECKLIST.md
git diff --cached --stat
git commit -m "feat(m3): integrate direct Gemini image classification and retry"
git push origin feat/m3-ai
```

If your checkout contains an unresolved merge conflict or if a path is different, resolve that first rather than blindly running these commands.

## Key / security

This design deliberately matches the team's direct-API coursework prototype. `AiConfig.kt` reads `BuildConfig.GEMINI_API_KEY`.
Use `local.properties` in the root of your **local** Android project:

```properties
GEMINI_API_KEY=YOUR_OWN_NEW_PRIVATE_KEY
```

Do not commit or screenshot a real key. `local.properties` should remain ignored by Git. The BuildConfig key is embedded in debug APKs and **can be extracted**; never distribute a debug APK publicly or treat this as a secure production architecture. Use a protected backend for real deployments.

## Validation status

The user's local emulator screenshots have shown successful photo caching, JPEG compression, and the start of a Gemini network request. The most recent *runtime API result* shared was **HTTP 503** (service unavailable), not a successful Android image classification. The next uploaded Repository version added 503-only retries; a later screenshot showed a missing `Bitmap` import, which has been fixed in this package. **This exact packaged revision has not been compiled or tested in the user's Android Studio after the final fix.**

See `docs/M3_TEST_PLAN.md` and fill in actual results rather than marking pending tests as passed.
