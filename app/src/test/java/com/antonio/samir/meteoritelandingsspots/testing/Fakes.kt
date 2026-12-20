package com.antonio.samir.meteoritelandingsspots.testing

import android.location.Location
import androidx.paging.PagingData
import com.antonio.samir.meteoritelandingsspots.data.connectivity.ConnectivityRepository
import com.antonio.samir.meteoritelandingsspots.data.local.AddressRecoveryStore
import com.antonio.samir.meteoritelandingsspots.data.local.LocationPromptRepository
import com.antonio.samir.meteoritelandingsspots.data.local.MeteoriteLocalRepository
import com.antonio.samir.meteoritelandingsspots.data.local.UIThemeRepository
import com.antonio.samir.meteoritelandingsspots.data.local.model.UITheme
import com.antonio.samir.meteoritelandingsspots.data.location.LocationRepository
import com.antonio.samir.meteoritelandingsspots.data.model.Meteorite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/**
 * Hand-written fakes rather than mocks, per Google's testing guidance: they exercise the real
 * contract (ordering, filtering, write-then-read) instead of asserting on call sequences.
 */

fun meteorite(
    id: Int,
    name: String = "Meteorite $id",
    year: Int? = 1900 + id,
    latitude: Double? = 50.0 + id,
    longitude: Double? = 6.0,
    address: String? = null,
    massInGrams: Double? = 100.0,
    recClass: String? = "L5",
) = Meteorite(
    id = id,
    name = name,
    nameType = "Valid",
    recClass = recClass,
    fall = "Fell",
    massInGrams = massInGrams,
    year = year,
    latitude = latitude,
    longitude = longitude,
    address = address,
)

class FakeMeteoriteLocalRepository(
    initial: List<Meteorite> = emptyList(),
) : MeteoriteLocalRepository {

    val stored = initial.associateBy { it.id }.toMutableMap()

    /** Records what the last [meteorites] call was asked to order by. */
    var lastQuery: String? = null
    var lastLatitude: Double? = null
    var lastLongitude: Double? = null

    override fun meteorites(
        filter: String?,
        latitude: Double?,
        longitude: Double?,
    ): Flow<PagingData<Meteorite>> {
        lastQuery = filter
        lastLatitude = latitude
        lastLongitude = longitude
        val matches = stored.values
            .filter { meteorite ->
                filter.isNullOrBlank() ||
                    meteorite.name.orEmpty().contains(filter, ignoreCase = true) ||
                    meteorite.address.orEmpty().contains(filter, ignoreCase = true)
            }
            .sortedBy { it.name }
        return flowOf(PagingData.from(matches))
    }

    override fun getMeteoriteById(id: Int): Flow<Meteorite?> = flowOf(stored[id])

    /** Mirrors the DAO: only rows with a location can be geocoded, walked in id order. */
    private fun awaitingAddress() = stored.values
        .filter { it.address.isNullOrBlank() && it.latitude != null && it.longitude != null }
        .sortedBy { it.id }

    override suspend fun meteoritesWithoutAddress(afterId: Int, limit: Int): List<Meteorite> =
        awaitingAddress().filter { it.id > afterId }.take(limit)

    override suspend fun updateAddresses(addressById: Map<Int, String>) {
        addressById.forEach { (id, address) ->
            stored[id]?.let { stored[id] = it.copy(address = address) }
        }
    }

    override suspend fun getMeteoritesWithoutAddressCount() = awaitingAddress().size

    override suspend fun insertAll(meteorites: List<Meteorite>) {
        meteorites.forEach { incoming ->
            // Mirrors the production behaviour of carrying a known address forward.
            val existingAddress = stored[incoming.id]?.address
            stored[incoming.id] = incoming.copy(address = incoming.address ?: existingAddress)
        }
    }
}

class FakeAddressRecoveryStore(var complete: Boolean = false) : AddressRecoveryStore {
    override suspend fun isComplete(): Boolean = complete
    override suspend fun setComplete(complete: Boolean) {
        this.complete = complete
    }
}

class FakeLocationPromptRepository(dismissed: Boolean = false) : LocationPromptRepository {
    private val state = MutableStateFlow(dismissed)
    override val isDismissed: Flow<Boolean> = state
    override suspend fun dismiss() {
        state.value = true
    }
}

class FakeLocationRepository(
    var location: Location? = null,
    private var granted: Boolean = true,
) : LocationRepository {
    override suspend fun currentLocation(): Location? = location.takeIf { granted }
}

class FakeConnectivityRepository(online: Boolean = true) : ConnectivityRepository {
    val onlineState = MutableStateFlow(online)
    override val isOnline: Flow<Boolean> = onlineState
    override fun isCurrentlyOnline(): Boolean = onlineState.value
}

class FakeUIThemeRepository(theme: UITheme = UITheme.SYSTEM) : UIThemeRepository {
    val themeState = MutableStateFlow(theme)
    override fun getTheme(): Flow<UITheme> = themeState
    override suspend fun setTheme(uiTheme: UITheme) {
        themeState.value = uiTheme
    }
}
