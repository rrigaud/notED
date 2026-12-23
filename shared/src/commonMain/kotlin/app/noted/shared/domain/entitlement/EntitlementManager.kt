package app.noted.shared.domain.entitlement

import app.noted.shared.NotEdConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * État d'accès au Pack Pro (`noted_pro_lifetime`), piloté par StoreKit 2 (iOS)
 * et ultérieurement par Google Play Billing (Android).
 */
enum class EntitlementState {
    LOCKED,
    PENDING,
    UNLOCKED,
}

class EntitlementManager(
    initialState: EntitlementState = EntitlementState.LOCKED,
) {
    val productId: String = NotEdConfig.PRO_PRODUCT_ID

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<EntitlementState> = _state.asStateFlow()

    val isProUnlocked: Boolean
        get() = _state.value == EntitlementState.UNLOCKED

    val isPendingApproval: Boolean
        get() = _state.value == EntitlementState.PENDING

    fun updateState(newState: EntitlementState) {
        _state.value = newState
    }
}
