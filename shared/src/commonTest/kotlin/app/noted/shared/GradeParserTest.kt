package app.noted.shared

import app.noted.shared.domain.calculator.GradeParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradeParserTest {
    @Test
    fun parsesFrenchAndEnglishDecimals() {
        assertEquals(14.5, GradeParser.parseNumber("14,5"))
        assertEquals(14.5, GradeParser.parseNumber("14.5"))
        assertEquals(12.25, GradeParser.parseNumber(" 12,25 "))
        assertNull(GradeParser.parseNumber(""))
        assertNull(GradeParser.parseNumber("Abs"))
    }

    @Test
    fun detectsExcludedStatuses() {
        listOf("Abs", "Disp", "NE", "EA", "ND", "N.Not", "").forEach { status ->
            assertTrue(GradeParser.isExcludedStatus(status), "Should exclude $status")
        }
        assertFalse(GradeParser.isExcludedStatus("14,5"))
        assertFalse(GradeParser.isExcludedStatus("0"))
    }

    @Test
    fun normalizesGradesTo20() {
        assertEquals(17.0, GradeParser.parseAndNormalizeTo20("8,5", "10"))
        assertEquals(15.0, GradeParser.parseAndNormalizeTo20("30", "40"))
        assertEquals(12.5, GradeParser.parseAndNormalizeTo20("12,5", "20"))
        assertNull(GradeParser.parseAndNormalizeTo20("Abs", "20"))
        assertNull(GradeParser.parseAndNormalizeTo20("10", "0"))
    }

    @Test
    fun parsesCoefficientsWithFallback() {
        assertEquals(2.5, GradeParser.parseCoefficient("2,5"))
        assertEquals(1.0, GradeParser.parseCoefficient(""))
        assertEquals(1.0, GradeParser.parseCoefficient("0"))
        assertEquals(1.0, GradeParser.parseCoefficient("-2"))
    }

    @Test
    fun roundsToTwoDecimals() {
        assertEquals(14.67, GradeParser.roundTo2Decimals(14.6666))
        assertEquals(15.0, GradeParser.roundTo2Decimals(15.001))
    }
}
