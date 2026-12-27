# M3 Verification Plan (results recorded by the team)

| Test ID | Input | Expected | Actual result | Latency (ms) | Pass? |
|---|---|---|---|---|---|
| M3-01 | Visible leaking pipe | Leaking Pipe; severity; proposed JPPHB | Category: **Leaking Pipe**; Severity: **High**; Suggested unit: UM JPPHB / Facilities Maintenance; explanation given; `needsManualReview`: false | 5055 (first call), 1854 (repeat) | Pass |
| M3-02 | Broken tap | Broken Faucet | Category: **Broken Faucet**; Severity: **Low**; Suggested unit: UM JPPHB / Facilities Maintenance | 3552 | Pass |
| M3-03 | Non-water photo | Other; manual review required | Category: **Other**; Severity: Low; `needsManualReview`: true ("Manual review required.") | 7512 | Pass (manual-review gate works; latency above 5 s target on this call) |
| M3-04 | Blurry photo | Manual review suggested | Pending | Pending | Pending |
| M3-05 | No key | Graceful configuration error | Not run in UI (key present); covered by code path `apiKey.isBlank()` -> user-facing message | n/a | Pending |
| M3-06 | Offline / 429 | Graceful error; user can report manually | Not run | Pending | Pending |
| M3-07 | M2 integration | Correct extras, user can edit suggestion | Pending — `ReportFormActivity` does not launch `ImageClassificationActivity` yet | Pending | Pending |

## Tool & environment
- Device: Android emulator `Pixel_9_Pro_XL_API_35` (API 35), debug build `com.um.waterfix`.
- Model: `gemini-3.5-flash-lite` via `generativelanguage.googleapis.com/v1beta` (direct REST, no Cloud Functions).
- Date: 2026-12-27. Build: `6415935 Integrate M3 AI build config and Gemini client`.
- Latency measured by `ImageClassificationActivity` (`SystemClock.elapsedRealtime()` around compress + network + parse).
- Test photos: web-sourced photos of a leaking sink pipe, a dripping faucet, and a non-water (study desk) photo, copied into the app cache for the run.

## NFR1 (5-second target) observation
Measured end-to-end: 1854, 3552, 5055, 7512 ms (median 4303 ms, max 7512 ms).
3 of 4 calls were around or below 5 s; the non-water photo call (7512 ms) and the cold first leak call (5055 ms) exceeded the 5 s target.
The 5-second criterion from the proposal is a target, not a proven result; more trials are needed before claiming compliance.

Run at least three different real photos and multiple trials per photo to assess average, median, and worst-case end-to-end latency.
