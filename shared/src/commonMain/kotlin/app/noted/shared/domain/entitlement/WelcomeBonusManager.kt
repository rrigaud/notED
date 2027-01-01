package app.noted.shared.domain.entitlement

import com.russhwolf.settings.Settings

/**
 * État effectif d'accès au Pack PRO (`noted_pro_lifetime`).
 */
enum class ProAccessState {
    /** Achat unique validé sur le store (débloqué à vie). */
    PURCHASED,

    /** Mode Démo : 100 % des fonctionnalités accessibles (exploration & revue store). */
    DEMO,

    /** Bonus de bienvenue : accès complet offert pendant 30 jours à partir de la 1re vraie connexion. */
    WELCOME_ACTIVE,

    /** Période de bienvenue de 30 jours terminée et Pack PRO non acheté. */
    EXPIRED,
}

data class ProAccessSnapshot(
    val state: ProAccessState,
    val daysRemaining: Int,
    val firstRealLoginEpochMillis: Long?,
) {
    val isUnlocked: Boolean
        get() = state != ProAccessState.EXPIRED
}

/**
 * Gestionnaire partagé du bonus de bienvenue de 30 jours :
 * - Démarre uniquement lors de la **première vraie connexion** EcoleDirecte (pas en Démo).
 * - Stocké dans un `Settings` persistant (Keychain sur iOS, stockage chiffré/sauvegardé sur Android).
 * - Conserve toujours la vraie constante métier de **30 jours** ; les tests se font via les
 *   méthodes `debugSimulateExpired` et `debugResetToDayZero` exposées uniquement en build `DEBUG`.
 */
class WelcomeBonusManager(
    private val settings: Settings,
) {
    fun firstRealLoginEpochMillis(): Long? {
        val raw = settings.getLong(KEY_FIRST_REAL_LOGIN, -1L)
        return if (raw > 0L) raw else null
    }

    fun recordFirstRealLoginIfNeeded(nowEpochMillis: Long): Long {
        val existing = firstRealLoginEpochMillis()
        if (existing != null) return existing
        settings.putLong(KEY_FIRST_REAL_LOGIN, nowEpochMillis)
        return nowEpochMillis
    }

    fun daysRemaining(nowEpochMillis: Long): Int {
        val start = firstRealLoginEpochMillis() ?: return WELCOME_DURATION_DAYS.toInt()
        val elapsedMillis = (nowEpochMillis - start).coerceAtLeast(0L)
        val elapsedDays = elapsedMillis / MILLIS_PER_DAY
        return (WELCOME_DURATION_DAYS - elapsedDays).coerceIn(0L, WELCOME_DURATION_DAYS).toInt()
    }

    fun evaluate(
        nowEpochMillis: Long,
        isPurchasedPro: Boolean,
        isDemoMode: Boolean,
    ): ProAccessSnapshot {
        val start = firstRealLoginEpochMillis()
        return when {
            isPurchasedPro -> ProAccessSnapshot(
                state = ProAccessState.PURCHASED,
                daysRemaining = 0,
                firstRealLoginEpochMillis = start,
            )
            isDemoMode -> ProAccessSnapshot(
                state = ProAccessState.DEMO,
                daysRemaining = 0,
                firstRealLoginEpochMillis = start,
            )
            else -> {
                val remaining = daysRemaining(nowEpochMillis)
                if (remaining > 0) {
                    ProAccessSnapshot(
                        state = ProAccessState.WELCOME_ACTIVE,
                        daysRemaining = remaining,
                        firstRealLoginEpochMillis = start,
                    )
                } else {
                    ProAccessSnapshot(
                        state = ProAccessState.EXPIRED,
                        daysRemaining = 0,
                        firstRealLoginEpochMillis = start,
                    )
                }
            }
        }
    }

    /** À appeler **uniquement** derrière `#if DEBUG` (iOS) / `if (BuildConfig.DEBUG)` (Android). */
    fun debugSimulateExpired(nowEpochMillis: Long) {
        settings.putLong(KEY_FIRST_REAL_LOGIN, nowEpochMillis - 31L * MILLIS_PER_DAY)
    }

    /** À appeler **uniquement** derrière `#if DEBUG` (iOS) / `if (BuildConfig.DEBUG)` (Android). */
    fun debugResetToDayZero(nowEpochMillis: Long) {
        settings.remove(KEY_FIRST_REAL_LOGIN)
        settings.putLong(KEY_FIRST_REAL_LOGIN, nowEpochMillis)
    }

    companion object {
        const val WELCOME_DURATION_DAYS = 30L
        const val MILLIS_PER_DAY = 86_400_000L
        const val DEFAULT_PRICE_LABEL = "3,99 €"
        private const val KEY_FIRST_REAL_LOGIN = "noted.pro.firstRealLoginEpochMillis"
    }
}
