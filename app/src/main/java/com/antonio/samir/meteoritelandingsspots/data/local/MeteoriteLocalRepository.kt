package com.antonio.samir.meteoritelandingsspots.data.local

import androidx.paging.PagingData
import com.antonio.samir.meteoritelandingsspots.data.model.Meteorite
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for meteorite data.
 *
 * The contract is in terms of the domain [Meteorite] and `Flow<PagingData<…>>`; Room entities and
 * `PagingSource` stay inside the implementation.
 */
interface MeteoriteLocalRepository {

    /**
     * Every meteorite with coordinates. There is no cap: the list is paged, and the 5,000-row
     * limit this used to carry made everything past the letter D unreachable without searching.
     *
     * @param filter free-text match against name and address; blank matches everything.
     * @param latitude/longitude when both are present the results are ordered nearest-first,
     *   otherwise alphabetically.
     */
    fun meteorites(
        filter: String?,
        latitude: Double?,
        longitude: Double?,
    ): Flow<PagingData<Meteorite>>

    fun getMeteoriteById(id: Int): Flow<Meteorite?>

    /**
     * The next [limit] meteorites after [afterId] that have a real location but no address yet.
     */
    suspend fun meteoritesWithoutAddress(afterId: Int, limit: Int): List<Meteorite>

    suspend fun updateAddresses(addressById: Map<Int, String>)

    /** How many meteorites [meteoritesWithoutAddress] still has to go through. */
    suspend fun getMeteoritesWithoutAddressCount(): Int

    suspend fun insertAll(meteorites: List<Meteorite>)
}
