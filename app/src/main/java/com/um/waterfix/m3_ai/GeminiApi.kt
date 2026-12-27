package com.um.waterfix.m3_ai

import com.google.gson.JsonObject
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

internal data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig()
)
internal data class GeminiContent(val parts: List<GeminiPart>)
internal data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)
internal data class GeminiInlineData(val mimeType: String, val data: String)
internal data class GeminiGenerationConfig(
    val responseMimeType: String = "application/json",
    val temperature: Double = 0.1,
    val maxOutputTokens: Int = 512
)
