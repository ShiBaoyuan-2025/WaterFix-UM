package com.um.waterfix.m3_ai

import com.um.waterfix.BuildConfig

/**
 * M3 direct-Gemini configuration (classroom prototype only).
 * The API key and optional model override come from local.properties at build
 * time and are injected into debug BuildConfig only; never commit them.
 */
internal object AiConfig {
    const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/"
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    /** Override with GEMINI_MODEL=... in local.properties if the default is unavailable. */
    val MODEL: String get() = BuildConfig.GEMINI_MODEL.ifBlank { DEFAULT_MODEL }

    val apiKey: String get() = BuildConfig.GEMINI_API_KEY.trim()
}
