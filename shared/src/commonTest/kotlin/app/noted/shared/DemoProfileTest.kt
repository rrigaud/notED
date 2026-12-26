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

    @Test
    fun demoDatesStayDynamicAcrossYearsAndMonths() {
        val sampleDates = listOf("2027-05-14", "2028-10-03", "2029-01-01")
        for (today in sampleDates) {
            val hw = DemoProfileProvider.createHomeworkPayload(todayIso = today)
            val upcoming = hw.days.filter { day -> day.entries.any { it.hasHomework } }
            assertTrue(upcoming.size >= 10, "Expected >= 10 upcoming homework days for $today")
            assertTrue(upcoming.all { it.date > today }, "All upcoming homework must be after $today")
            assertTrue(upcoming.all { DemoProfileProvider.isWeekdayIso(it.date) }, "All homework days must be weekdays")

            val msgs = DemoProfileProvider.createMessagesPayload(todayIso = today)
            assertTrue(msgs.messages.all { it.date.take(10) <= today }, "All demo messages must be <= $today")

            val notes = DemoProfileProvider.createNotesPayload(todayIso = today)
            val expectedStartYear = DemoProfileProvider.schoolYearStart(today)
            assertTrue(notes.periodes.first().dateDebut.startsWith("$expectedStartYear-09"))
            assertTrue(notes.periodes.last().dateFin.startsWith("${expectedStartYear + 1}-06"))
        }
    }
}
