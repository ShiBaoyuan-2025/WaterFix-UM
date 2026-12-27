package com.um.waterfix.m3_ai

import com.um.waterfix.BuildConfig

/** Classroom prototype only. Do not distribute APKs containing an embedded API key. */
internal object AiConfig {
    const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/"
    const val MODEL = "gemini-3.5-flash-lite"
    val apiKey: String get() = BuildConfig.GEMINI_API_KEY
}
