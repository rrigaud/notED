package app.noted.shared

import app.noted.shared.demo.DemoProfileProvider
import app.noted.shared.domain.calculator.AverageCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DemoProfileTest {
    @Test
    fun demoProfileContainsThreePeriodsWithValidAverages() {
        val payload = DemoProfileProvider.createNotesPayload()
        val periods = AverageCalculator.selectablePeriods(payload)

        assertEquals(3, periods.size)
        for (period in periods) {
            val summary = AverageCalculator.computePeriod(payload, period.codePeriode)
            assertNotNull(summary.generalAverage, "Missing general average for ${period.codePeriode}")
            assertNotNull(summary.classGeneralAverage, "Missing class average for ${period.codePeriode}")
            assertTrue(summary.subjects.isNotEmpty())
        }
    }
}
