# Testing and Validation Results — WaterFix (WIA2007)

**Test date:** 2027-01-02 | **Build:** `c9ceb71` (main, Merge PR #10 "Testing")
**Device:** Android emulator `Pixel_9_Pro_XL_API_35` (API 35), `com.um.waterfix` debug build
**AI service:** `gemini-3.5-flash-lite`, direct REST via Retrofit/OkHttp
**Scope:** JUnit unit tests, Espresso UI tests, NFR1 (AI latency), NFR2 (100 concurrent users)

## 1. Functional Testing

### 1.1 JUnit Unit Tests — 22/22 passed (0 failures, 0 errors, 0 skipped)
Executed: `./gradlew test` (debug + release variants), 2027-01-02.

| Test class | Cases | Coverage | Result |
|---|---|---|---|
| `m2_report/ReportValidatorTest` | 9 | Title/category/severity/description validation (mirrors `firestore.rules`), GPS fix required, off-campus allowed, photo required, all field errors | 9/9 pass |
| `m2_report/UmCampusBoundsTest` | 5 | Coordinate validity, UM bounding box, distance from campus centre | 5/5 pass |
| `m3_ai/ClassificationMapperTest` | 3 | AI JSON normalization, unknown category → manual review, missing severity blocks auto-fill | 3/3 pass |
| `Section4UnitTest` | 5 | M1 email→role mapping, M5 7/30/all statistics filtering, severity→location and location→severity sorting | 5/5 pass |

### 1.2 Espresso UI Tests — 2/3 passed
Executed: `./gradlew connectedDebugAndroidTest` on `Pixel_9_Pro_XL_API_35`.

| Test | Result | Note |
|---|---|---|
| `loginEmptyInput_staysOnLoginScreen` | Pass | — |
| `loginInvalidEmail_staysOnLoginScreen` | Pass | — |
| `reportFormEmptyFields_showsValidationErrors` | **Fail** | `NoActivityResumedException`: launching `ReportFormActivity` triggers the runtime location permission dialog, which pauses the Activity so Espresso cannot interact. Test-harness issue (permission not granted in test), not an app crash. |

## 2. NFR1 — AI analysis within 5 seconds (5000 ms target)

Requirement (Proposal §3.1.3): *"The system analyses an image with the AI model and returns the result within 5 seconds."*

Measured end-to-end with `SystemClock.elapsedRealtime()` around JPEG compression + Gemini REST call + JSON parse (`ImageClassificationActivity`, `Total elapsed` field). Three UM-relevant test photos, three trials each, 2027-01-02.

| Photo / case | Trial 1 | Trial 2 | Trial 3 | Classification result |
|---|---|---|---|---|
| Leaking pipe under sink | 2553 ms | 2638 ms | 4538 ms | Leaking Pipe / High, no manual review (3/3) |
| Broken / dripping tap | 2673 ms | 2282 ms | 2501 ms | Broken Faucet / Low, no manual review (3/3) |
| Non-water study desk | 2440 ms | 2503 ms | 3172 ms | Other / Low + `manualReview=true` (3/3) |

**Summary (n = 9):** min 2282 ms, median 2553 ms, mean 2811 ms, max 4538 ms. **9/9 calls ≤ 5000 ms → NFR1 MET** in this test run.

**Context / limitations:** earlier 2026-12-27 pilot (`docs/M3_TEST_PLAN.md`) recorded 4 calls of 1854 / 3552 / 5055 / 7512 ms with 2 overruns; the improved result here reflects a warm key/configured build and HTTP-503 retry handling. Cloud inference latency still depends on network and Gemini service load; classification runs in a background coroutine and manual reporting is never blocked on failure.

## 3. NFR2 — Stable with up to 100 concurrent users

Requirement (Proposal §3.1.3): *"The database stays stable and supports up to 100 concurrent users during peak campus hours."*

**Method:** authenticated concurrent read-only `GET /v1/projects/waterfix-um/databases/(default)/documents/reports?pageSize=10` requests against Cloud Firestore REST API using a valid Firebase ID token, 3 rounds per concurrency level (`ThreadPoolExecutor`), 2027-01-02. Backend: `waterfix-um` (the Firebase project holding the test account; note that `main`'s `app/google-services.json` now points to `watefix`, which has no seeded test account).

| Concurrency | Requests | p50 | p95 | p99 | max | HTTP 200 | Error rate |
|---|---|---|---|---|---|---|---|
| 50 users | 150 | 190 ms | 385 ms | 433 ms | 472 ms | 150/150 | 0.0% |
| 100 users | 300 | 226 ms | 300 ms | 309 ms | 323 ms | 300/300 | 0.0% |

**Verdict:** NFR2 MET for the concurrent read workload (0% errors, p95 300 ms at 100 concurrent users).

**Limitations / scope:** this load test covers authenticated Firestore read/list traffic only; it does not stress concurrent report uploads with Base64 images, JPPHB status writes, or Gemini API rate limits. `firestore.rules` restricts status edits to `jpphb`/`admin`; each report embeds ≤ 600 KB inline JPEG (Firestore 1 MiB document limit); `firestore.rules` currently allows any signed-in user to read all reports; the debug APK embeds `BuildConfig.GEMINI_API_KEY` and is not for public distribution. Full end-to-end write + AI concurrency testing remains future work.

## 4. Evidence Index
- `app/build/test-results/testDebugUnitTest/TEST-*.xml` — 22 JUnit results
- `app/build/outputs/androidTest-results/connected/debug/TEST-*.xml` — 3 Espresso results
- `.nfr1_results.json` — 9 raw AI latency measurements
- `.nfr2_results.json` — 50/100 concurrent load-test summary
- `docs/M3_TEST_PLAN.md`, `docs/M3_AI_USAGE_LOG.md` — earlier M3 pilot results and AI usage log
- `core/Constants.kt`, `firestore.rules` — shared validation constants and security rules
