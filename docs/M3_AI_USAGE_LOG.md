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

Project owner should update this file with dated commits, test outcomes, and reviewer notes.
