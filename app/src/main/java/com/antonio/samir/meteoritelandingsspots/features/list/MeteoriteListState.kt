package com.antonio.samir.meteoritelandingsspots.features.list

import androidx.compose.runtime.Immutable
import com.antonio.samir.meteoritelandingsspots.common.ui.permission.LocationPermissionStatus

/**
 * Everything the list screen renders, as a single value.
 *
 * The paging stream is deliberately *not* part of this state. It used to be — `Loaded` held a
 * `Flow<PagingData<…>>` — which made the state unstable to the Compose compiler, restarted paging
 * on every state emission, and reset the scroll position each time.
 */
@Immutable
data class MeteoriteListUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val isSearching: Boolean = false,
    val isOnline: Boolean = true,
    val locationPermission: LocationPermissionStatus = LocationPermissionStatus.DENIED,
    val isLocationPromptDismissed: Boolean = false,
    val addressProgress: Float = 0f,
) {
    /**
     * Only worth offering once the list itself is up, and never again after the user has said
     * "not now" — location is optional and the list works without it.
     */
    val shouldOfferLocationPermission: Boolean
        get() = !isLoading &&
            !isLocationPromptDismissed &&
            locationPermission != LocationPermissionStatus.GRANTED
}
