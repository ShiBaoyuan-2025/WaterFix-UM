package com.um.waterfix.m3_ai

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.um.waterfix.core.Constants

/** Normalizes model output to values M2 actually supports. Never trust free-text labels. */
internal object ClassificationMapper {
    fun parse(raw: String, model: String, elapsedMs: Long): ClassificationResult {
        val stripped = raw.trim().removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        val obj = JsonParser.parseString(stripped).asJsonObject
        return fromObject(obj, model, elapsedMs)
    }

    private fun read(obj: JsonObject, key: String): String = try {
        if (obj.has(key) && !obj.get(key).isJsonNull) obj.get(key).asString.trim() else ""
    } catch (_: Exception) { "" }

    private fun bool(obj: JsonObject, key: String): Boolean = try {
        if (!obj.has(key) || obj.get(key).isJsonNull) true
        else when (obj.get(key).asString.lowercase()) { "false" -> false; else -> true }
    } catch (_: Exception) { true }

    fun fromObject(obj: JsonObject, model: String, elapsedMs: Long): ClassificationResult {
        val proposedCategory = read(obj, "category")
        val category = when (proposedCategory.uppercase().replace(Regex("[^A-Z0-9]+"), "_")) {
            "LEAKING_PIPE", "PIPE_LEAK", "LEAKING_PIPELINE" -> Constants.CATEGORY_LEAKING_PIPE
            "BROKEN_FAUCET", "FAULTY_TAP", "BROKEN_TAP" -> Constants.CATEGORY_BROKEN_FAUCET
            "WATER_COOLER_MALFUNCTION", "WATER_COOLER", "BROKEN_WATER_COOLER" -> Constants.CATEGORY_WATER_COOLER
            "DRAINAGE_FLOODING", "FLOODING", "DRAINAGE" -> Constants.CATEGORY_DRAINAGE
            "LAKE_STREAM_POLLUTION", "LAKE_POLLUTION", "STREAM_POLLUTION" -> Constants.CATEGORY_LAKE_POLLUTION
            else -> Constants.CATEGORY_OTHER
        }
        val severity = when (read(obj, "severity").uppercase()) {
            "LOW" -> Constants.SEVERITY_LOW
            "MEDIUM" -> Constants.SEVERITY_MEDIUM
            "HIGH" -> Constants.SEVERITY_HIGH
            "CRITICAL" -> Constants.SEVERITY_CRITICAL
            else -> Constants.SEVERITY_MEDIUM
        }
        val department = when (category) {
            Constants.CATEGORY_LAKE_POLLUTION -> "UM JPPHB / Environmental Services (verify routing)"
            Constants.CATEGORY_OTHER -> "UM JPPHB (manual triage)"
            else -> "UM JPPHB / Facilities Maintenance (verify routing)"
        }
        val explanation = read(obj, "explanation").take(500)
        val uncertain = category == Constants.CATEGORY_OTHER ||
            read(obj, "severity").uppercase() !in setOf("LOW", "MEDIUM", "HIGH", "CRITICAL") ||
            explanation.isBlank()
        return ClassificationResult(
            category = category,
            severity = severity,
            department = department,
            explanation = explanation.ifBlank { "Insufficient information. Please report manually." },
            needsManualReview = bool(obj, "needsManualReview") || uncertain,
            model = model,
            processingTimeMs = elapsedMs
        )
    }
}
