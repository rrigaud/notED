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
    }
}
