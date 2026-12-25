package com.um.waterfix.m3_ai

import com.google.gson.JsonParser
import com.um.waterfix.core.Constants
import org.junit.Assert.*
import org.junit.Test

class ClassificationMapperTest {
    @Test fun mapsWaterLeakToM2Constant() {
        val result = ClassificationMapper.fromObject(
            JsonParser.parseString("""{"category":"LEAKING_PIPE","severity":"HIGH","needsManualReview":false,"explanation":"Water is visibly spraying."}""").asJsonObject,
            "test", 120L
        )
        assertEquals(Constants.CATEGORY_LEAKING_PIPE, result.category)
        assertEquals(Constants.SEVERITY_HIGH, result.severity)
        assertTrue(result.canAutoFillReport())
    }

    @Test fun unknownCategoryForcesManualReview() {
        val result = ClassificationMapper.fromObject(
            JsonParser.parseString("""{"category":"Infrastructure/Leakage","severity":"HIGH","needsManualReview":false,"explanation":"Unclear fault"}""").asJsonObject,
            "test", 100L
        )
        assertEquals(Constants.CATEGORY_OTHER, result.category)
        assertTrue(result.needsManualReview)
        assertFalse(result.canAutoFillReport())
    }

    @Test fun missingSeverityPreventsAutofill() {
        val result = ClassificationMapper.fromObject(
            JsonParser.parseString("""{"category":"BROKEN_FAUCET","needsManualReview":false,"explanation":"Tap broken."}""").asJsonObject,
            "test", 100L
        )
        assertTrue(result.needsManualReview)
        assertFalse(result.canAutoFillReport())
    }
}
