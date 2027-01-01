package app.noted.shared

import app.noted.shared.domain.entitlement.ProAccessState
import app.noted.shared.domain.entitlement.WelcomeBonusManager
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WelcomeBonusManagerTest {
    private val baseTime = 1_800_000_000_000L

    @Test
    fun unsetBonusIsActiveWith30DaysAndDoesNotStartInDemo() {
        val manager = WelcomeBonusManager(MapSettings())
        val demoSnap = manager.evaluate(nowEpochMillis = baseTime, isPurchasedPro = false, isDemoMode = true)
        assertEquals(ProAccessState.DEMO, demoSnap.state)
        assertTrue(demoSnap.isUnlocked)
        assertEquals(null, manager.firstRealLoginEpochMillis())

        val initialSnap = manager.evaluate(nowEpochMillis = baseTime, isPurchasedPro = false, isDemoMode = false)
        assertEquals(ProAccessState.WELCOME_ACTIVE, initialSnap.state)
        assertEquals(30, initialSnap.daysRemaining)
    }

    @Test
    fun recordFirstRealLoginIsIdempotentAndExpiresAfter30Days() {
        val manager = WelcomeBonusManager(MapSettings())
        val first = manager.recordFirstRealLoginIfNeeded(baseTime)
        val second = manager.recordFirstRealLoginIfNeeded(baseTime + 10L * WelcomeBonusManager.MILLIS_PER_DAY)
        assertEquals(first, second)

        val day29 = manager.evaluate(baseTime + 29L * WelcomeBonusManager.MILLIS_PER_DAY, isPurchasedPro = false, isDemoMode = false)
        assertEquals(ProAccessState.WELCOME_ACTIVE, day29.state)
        assertEquals(1, day29.daysRemaining)
        assertTrue(day29.isUnlocked)

        val day30 = manager.evaluate(baseTime + 30L * WelcomeBonusManager.MILLIS_PER_DAY, isPurchasedPro = false, isDemoMode = false)
        assertEquals(ProAccessState.EXPIRED, day30.state)
        assertEquals(0, day30.daysRemaining)
        assertFalse(day30.isUnlocked)
    }

    @Test
    fun purchasedAndDemoOverrideExpiration() {
        val manager = WelcomeBonusManager(MapSettings())
        manager.debugSimulateExpired(baseTime)

        val expired = manager.evaluate(baseTime, isPurchasedPro = false, isDemoMode = false)
        assertEquals(ProAccessState.EXPIRED, expired.state)

        val purchased = manager.evaluate(baseTime, isPurchasedPro = true, isDemoMode = false)
        assertEquals(ProAccessState.PURCHASED, purchased.state)
        assertTrue(purchased.isUnlocked)

        val demo = manager.evaluate(baseTime, isPurchasedPro = false, isDemoMode = true)
        assertEquals(ProAccessState.DEMO, demo.state)
        assertTrue(demo.isUnlocked)

        manager.debugResetToDayZero(baseTime)
        val reset = manager.evaluate(baseTime, isPurchasedPro = false, isDemoMode = false)
        assertEquals(ProAccessState.WELCOME_ACTIVE, reset.state)
        assertEquals(30, reset.daysRemaining)
        assertTrue(manager.shouldShowWelcomeOverlay(baseTime, isPurchasedPro = false, isDemoMode = false))
        manager.markWelcomeOverlayShown()
        assertFalse(manager.shouldShowWelcomeOverlay(baseTime, isPurchasedPro = false, isDemoMode = false))
        manager.debugResetToDayZero(baseTime)
        assertTrue(manager.shouldShowWelcomeOverlay(baseTime, isPurchasedPro = false, isDemoMode = false))
    }

    @Test
    fun reminderMilestonesFireOnceAt7_3_1() {
        val manager = WelcomeBonusManager(MapSettings())
        manager.recordFirstRealLoginIfNeeded(baseTime)
        manager.markWelcomeOverlayShown()

        // J-8 : aucun rappel
        assertEquals(null, manager.pendingReminderDaysRemaining(baseTime + 22L * WelcomeBonusManager.MILLIS_PER_DAY, false, false))

        // J-7 : rappel puis silence jusqu'à J-4
        val j7 = baseTime + 23L * WelcomeBonusManager.MILLIS_PER_DAY
        assertEquals(7, manager.pendingReminderDaysRemaining(j7, false, false))
        manager.markReminderShown(7)
        assertEquals(null, manager.pendingReminderDaysRemaining(baseTime + 24L * WelcomeBonusManager.MILLIS_PER_DAY, false, false))
        assertEquals(null, manager.pendingReminderDaysRemaining(baseTime + 26L * WelcomeBonusManager.MILLIS_PER_DAY, false, false))

        // J-3 : rappel puis silence à J-2
        val j3 = baseTime + 27L * WelcomeBonusManager.MILLIS_PER_DAY
        assertEquals(3, manager.pendingReminderDaysRemaining(j3, false, false))
        manager.markReminderShown(3)
        assertEquals(null, manager.pendingReminderDaysRemaining(baseTime + 28L * WelcomeBonusManager.MILLIS_PER_DAY, false, false))

        // J-1 : rappel puis silence
        val j1 = baseTime + 29L * WelcomeBonusManager.MILLIS_PER_DAY
        assertEquals(1, manager.pendingReminderDaysRemaining(j1, false, false))
        manager.markReminderShown(1)
        assertEquals(null, manager.pendingReminderDaysRemaining(j1, false, false))

        // Simuler J-3 depuis debug
        manager.debugSimulateDaysRemaining(3, baseTime)
        assertEquals(3, manager.pendingReminderDaysRemaining(baseTime, false, false))

        // Simuler J+31 : popup expiration unique
        manager.debugSimulateExpired(baseTime)
        assertTrue(manager.shouldShowExpiredOverlay(baseTime, false, false))
        manager.markExpiredOverlayShown()
        assertFalse(manager.shouldShowExpiredOverlay(baseTime, false, false))
    }
}
