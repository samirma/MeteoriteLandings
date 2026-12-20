package com.antonio.samir.meteoritelandingsspots.data.local.database

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.antonio.samir.meteoritelandingsspots.data.local.model.MeteoriteAddress
import com.antonio.samir.meteoritelandingsspots.data.local.model.MeteoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeteoriteDao {

    @Query(
        """
        SELECT * FROM meteorites
        WHERE reclong IS NOT NULL
          AND (LOWER(address) GLOB '*' || :filter || '*' OR LOWER(name) GLOB '*' || :filter || '*')
        ORDER BY name ASC
        """
    )
    fun meteoriteFiltered(filter: String): PagingSource<Int, MeteoriteEntity>

    /**
     * Nearest-first ordering.
     *
     * [lngScale] is `cos(latitude)^2`, supplied by the repository. Without it the comparison runs
     * in raw degrees, where a degree of longitude is treated as the same distance as a degree of
     * latitude — so away from the equator the ordering disagrees with the distances the UI shows.
     *
     * Rows at exactly 0°, 0° go last. That is how NASA records an unknown landing site (some 6,200
     * rows), not a cluster of meteorites in the Gulf of Guinea, so a distance to it means nothing.
     * So do coordinates that are not on Earth at all — see `MeteoriteEntity.hasKnownLocation`.
     */
    @Query(
        """
        SELECT * FROM meteorites
        WHERE reclong IS NOT NULL
          AND (LOWER(address) GLOB '*' || :filter || '*' OR LOWER(name) GLOB '*' || :filter || '*')
        ORDER BY (reclat IS NULL OR (reclat = 0 AND reclong = 0)
                  OR reclat NOT BETWEEN -90 AND 90 OR reclong NOT BETWEEN -180 AND 180) ASC,
                 ((reclat - :lat) * (reclat - :lat))
               + ((reclong - :lng) * (reclong - :lng) * :lngScale) ASC
        """
    )
    fun meteoriteOrderedByLocationFiltered(
        lat: Double,
        lng: Double,
        lngScale: Double,
        filter: String,
    ): PagingSource<Int, MeteoriteEntity>

    /**
     * One-shot batch of rows still missing an address, walking the table by id.
     *
     * Deliberately not a [Flow]: the address recovery writes back into this same table, so an
     * observable query would re-trigger itself and never complete.
     *
     * [afterId] is a cursor. Without it the query returned the same first rows whenever they could
     * not be resolved, so one batch of unresolvable coordinates blocked every row behind it.
     *
     * Rows without a usable location (the 0°, 0° placeholders, out-of-range coordinates) are
     * excluded: there is no place name to find for them. A null coordinate fails BETWEEN too.
     */
    @Query(
        """
        SELECT * FROM meteorites
        WHERE id > :afterId
          AND reclat BETWEEN -90 AND 90 AND reclong BETWEEN -180 AND 180
          AND NOT (reclat = 0 AND reclong = 0)
          AND (address IS NULL OR LENGTH(TRIM(address)) = 0)
        ORDER BY id
        LIMIT :limit
        """
    )
    suspend fun meteoritesWithoutAddress(afterId: Int, limit: Int): List<MeteoriteEntity>

    @Query("SELECT * FROM meteorites WHERE id = :meteoriteId LIMIT 1")
    fun getMeteoriteById(meteoriteId: Int): Flow<MeteoriteEntity?>

    /** Same predicate as [meteoritesWithoutAddress], so the count is the size of its workload. */
    @Query(
        """
        SELECT count(id) FROM meteorites
        WHERE reclat BETWEEN -90 AND 90 AND reclong BETWEEN -180 AND 180
          AND NOT (reclat = 0 AND reclong = 0)
          AND (address IS NULL OR LENGTH(TRIM(address)) = 0)
        """
    )
    suspend fun getMeteoritesWithoutAddressCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MeteoriteEntity>)

    @Query(
        """
        SELECT id, address FROM meteorites
        WHERE id IN (:ids) AND address IS NOT NULL AND LENGTH(TRIM(address)) > 0
        """
    )
    suspend fun addressesFor(ids: List<Int>): List<MeteoriteAddress>

    /**
     * Refreshes rows from the remote feed without losing locally reverse-geocoded addresses.
     *
     * The feed carries no address column, so a plain REPLACE insert silently blanks every address
     * the app has geocoded — tens of thousands of them, and there is no way to get them back
     * except by geocoding the whole dataset again.
     */
    @Transaction
    suspend fun refresh(items: List<MeteoriteEntity>) {
        val knownAddresses = addressesFor(items.map { it.id }).associate { it.id to it.address }
        insertAll(
            items.map { item ->
                knownAddresses[item.id]?.let { item.copy(address = it) } ?: item
            }
        )
    }

    @Query("UPDATE meteorites SET address = :address WHERE id = :id")
    suspend fun updateAddress(id: Int, address: String)

    /** Writes a whole geocoding batch in one transaction so the UI sees one invalidation. */
    @Transaction
    suspend fun updateAddresses(addressById: Map<Int, String>) {
        addressById.forEach { (id, address) -> updateAddress(id, address) }
    }
}
