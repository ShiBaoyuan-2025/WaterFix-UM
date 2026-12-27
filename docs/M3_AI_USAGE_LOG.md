# M3 AI Usage Log — add your actual commits and evidence

This log transparently records AI assistance and observed testing. Add actual commit hashes, screenshots and any subsequent changes; do not manufacture test results.

| Date | Activity | Evidence / status |
| --- | --- | --- |
| 2026-12-25/26 | AI-assisted conversion of M3 from Firebase Cloud Functions to direct Gemini REST (Kotlin). | Code drafts provided; student review and final local build required. |
| 2026-12-25/26 | Tested Gemini API using PowerShell. | `WaterFix API OK` returned in user's own test. |
| 2026-12-25/26 | Tested image classification in AI Studio Playground. | JSON result returned; this does not prove on-device functionality. |
| 2026-12-26 | Debugged Android image URI and compression logic. | Emulator logs show cache copy and image compression completed. |
| 2026-12-26 | Tested Android direct API request. | Emulator Logcat showed HTTP 503. Server-side success not yet confirmed. |
| 2026-12-26 | Added HTTP 503 retries and fixed missing `Bitmap` import. | Awaiting rebuild and runtime confirmation in actual Android project. |
| 2026-12-27 | Integrated M3 into `feat/m3-m5-integration`: merged `origin/feat/m3-ai` + `origin/main`, resolved `AndroidManifest.xml`, added Retrofit/Converter-Gson/OkHttp + `buildConfig` key injection, removed stray `1` files. | Commit `6415935 Integrate M3 AI build config and Gemini client`; `assembleDebug` and `testDebugUnitTest` (`ClassificationMapperTest`) pass. |
| 2026-12-27 | On-device (emulator API 35) direct Gemini test with `gemini-3.5-flash-lite`. | Leaking pipe -> Leaking Pipe / High (5055 ms, repeat 1854 ms); dripping tap -> Broken Faucet / Low (3552 ms); non-water desk -> Other / Low + manual review (7512 ms). See `docs/M3_TEST_PLAN.md`. |
| 2026-12-27 | API key configured in `local.properties` (`GEMINI_API_KEY`, not committed). | Key validated against `GET /v1beta/models` (HTTP 200); `gemini-3.5-flash-lite` present in account model list. |

Remaining: M3-04/05/06 tests, M2 -> M3 integration (M3-07), more latency trials for NFR1, README checkbox check.
