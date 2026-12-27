# M3 ↔ M2 Integration Contract

M3 can start from any Activity. It does not replace M1's login, M2's report form, or the existing launcher.

## Launch with M2's existing photo URI

```kotlin
private val classifyLauncher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult()
) { response ->
    if (response.resultCode == Activity.RESULT_OK) {
        val result = response.data ?: return@registerForActivityResult
        val category = result.getStringExtra("m3_category") ?: return@registerForActivityResult
        val severity = result.getStringExtra("m3_severity") ?: "UNKNOWN"
        val department = result.getStringExtra("m3_department") ?: "Manual review"
        // M2 owner: populate form fields, allow user to review and edit.
    }
}

fun classifyPhoto(photoUri: Uri) {
    val intent = Intent(this, ImageClassificationActivity::class.java).apply {
        data = photoUri
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    classifyLauncher.launch(intent)
}
```

Required imports: `android.app.Activity`, `android.content.Intent`, `android.net.Uri`, `androidx.activity.result.contract.ActivityResultContracts`, and `com.um.waterfix.m3_ai.ImageClassificationActivity`.

## Returned extras

| Extra key | Data type | Meaning |
| --- | --- | --- |
| `m3_category` | String | Category from shared Constants.REPORT_CATEGORIES |
| `m3_severity` | String | Low/Medium/High/Critical |
| `m3_department` | String | Provisional UM unit suggestion |
| `m3_explanation` | String | Short AI-generated explanation |
| `m3_manual_review` | Boolean | Whether model input requires review |

M3 returns `RESULT_OK` only for a real response that is eligible for report prefill. The user must still confirm all fields. The M2 report repository and Firestore write remain owned by the M2 developer.
