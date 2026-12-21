package com.example.data.ads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Represents ad-removal entitlement state so a future Google Play Billing integration
 * can drop in without rewriting gameplay, ViewModel, or ad frequency code.
 */
data class AdEntitlementState(
    val adsRemoved: Boolean = false,
    val billingAvailable: Boolean = false
)

interface AdEntitlementManager {
    val state: StateFlow<AdEntitlementState>
    suspend fun refreshEntitlements()
}

/**
 * Default ads-only entitlement manager when Play Billing is not configured in this build.
 */
class LocalAdEntitlementManager(
    initialState: AdEntitlementState = AdEntitlementState(
        adsRemoved = false,
        billingAvailable = false
    )
) : AdEntitlementManager {
    private val _state = MutableStateFlow(initialState)
    override val state: StateFlow<AdEntitlementState> = _state.asStateFlow()

    override suspend fun refreshEntitlements() = Unit
}
