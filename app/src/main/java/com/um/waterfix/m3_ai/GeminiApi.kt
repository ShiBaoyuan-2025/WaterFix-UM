package com.um.waterfix.m3_ai

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/** Google's generateContent endpoint; no Firebase Cloud Function is involved. */
internal interface GeminiApi {
    @POST("models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiRequest
    ): JsonObject
}

// Field names below use the official Gemini REST snake_case names so the
// request is valid regardless of Gson's default camelCase naming.
internal data class GeminiRequest(
    val contents: List<GeminiContent>,
    @SerializedName("generation_config")
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig()
)

internal data class GeminiContent(val parts: List<GeminiPart>)

internal data class GeminiPart(
    val text: String? = null,
    @SerializedName("inline_data")
    val inlineData: GeminiInlineData? = null
)

internal data class GeminiInlineData(
    @SerializedName("mime_type")
    val mimeType: String,
    val data: String
)

internal data class GeminiGenerationConfig(
    @SerializedName("response_mime_type")
    val responseMimeType: String = "application/json",
    val temperature: Double = 0.1,
    @SerializedName("max_output_tokens")
    val maxOutputTokens: Int = 512
)
