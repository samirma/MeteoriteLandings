package com.antonio.samir.meteoritelandingsspots.service.address

import android.util.Log
import com.antonio.samir.meteoritelandingsspots.common.DataError
import com.antonio.samir.meteoritelandingsspots.common.ResultOf
import com.antonio.samir.meteoritelandingsspots.common.di.IoDispatcher
import com.antonio.samir.meteoritelandingsspots.data.local.AddressRecoveryStore
import com.antonio.samir.meteoritelandingsspots.data.local.MeteoriteLocalRepository
import com.antonio.samir.meteoritelandingsspots.data.location.GeocodeResult
import com.antonio.samir.meteoritelandingsspots.data.location.GeocoderDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Walks the "meteorites without an address" queue once, in bounded batches.
 *
 * Two earlier designs both failed to terminate. The first collected an observable Room query and
 * wrote back into the same table, so every write re-triggered it. The second fetched "the first
 * 30 rows without an address" in a loop: whenever those 30 could not be resolved — and in the
 * shipped database they cannot, they are mid-ocean and Antarctic coordinates — it fetched the
 * same 30 again, gave up after three rounds, and started over on the next launch. Nothing behind
 * them was ever reached, and every launch spent ~270 geocoder calls finding that out.
 *
 * This version moves a cursor through the table, so each row is asked about once per pass, and
 * records in [AddressRecoveryStore] when a pass got a definitive answer for every row. After that
 * the pass is not scheduled again.
 */
@Singleton
class AddressServiceImpl @Inject constructor(
    private val meteoriteLocalRepository: MeteoriteLocalRepository,
    private val geocoderDataSource: GeocoderDataSource,
    private val addressRecoveryStore: AddressRecoveryStore,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : AddressService {

    override fun recoveryAddress(): Flow<ResultOf<Float>> = flow {
        if (!geocoderDataSource.isAvailable()) {
            emit(ResultOf.Error(DataError.GEOCODER_UNAVAILABLE))
            return@flow
        }

        val pending = meteoriteLocalRepository.getMeteoritesWithoutAddressCount()
        if (pending == 0) {
            addressRecoveryStore.setComplete(true)
            emit(ResultOf.Success(FULLY_RECOVERED))
            return@flow
        }

        // A fresh install has a few dozen rows left to try, which takes seconds; a progress bar
        // for that is noise. It earns its place only for a long pass.
        val reportProgress = pending >= REPORT_PROGRESS_FROM
        var processed = 0
        var unanswered = 0
        var afterId = Int.MIN_VALUE

        while (true) {
            currentCoroutineContext().ensureActive()

            val batch = meteoriteLocalRepository.meteoritesWithoutAddress(afterId, BATCH_SIZE)
            if (batch.isEmpty()) break

            val found = mutableMapOf<Int, String>()
            var failures = 0
            batch.forEach { meteorite ->
                currentCoroutineContext().ensureActive()
                val latitude = meteorite.latitude
                val longitude = meteorite.longitude
                if (latitude != null && longitude != null) {
                    when (val result = geocoderDataSource.reverseGeocode(latitude, longitude)) {
                        is GeocodeResult.Found -> found[meteorite.id] = result.address
                        GeocodeResult.NotFound -> Unit
                        GeocodeResult.Failed -> failures++
                    }
                    // The platform geocoder throttles aggressively; pacing the calls is the
                    // difference between filling the column and getting failures back.
                    delay(GEOCODE_INTERVAL_MILLIS)
                }
            }

            if (found.isNotEmpty()) meteoriteLocalRepository.updateAddresses(found)

            if (failures == batch.size) {
                // Not one lookup got through: the geocoder is offline or throttling. Carrying on
                // would burn through the rest of the table for nothing, so stop and let
                // WorkManager retry with backoff.
                Log.w(TAG, "Geocoder answered nothing in a batch of ${batch.size}; stopping")
                emit(ResultOf.Error(DataError.GEOCODER_UNAVAILABLE))
                return@flow
            }

            unanswered += failures
            processed += batch.size
            afterId = batch.last().id
            emit(
                ResultOf.InProgress(
                    if (reportProgress) {
                        // Stays below 100 until the terminal Success, which is what hides the bar.
                        (processed * FULLY_RECOVERED / pending).coerceAtMost(ALMOST_DONE)
                    } else {
                        null
                    }
                )
            )
        }

        // Only a pass in which every row got an answer — a place name or a definite "none here" —
        // counts as done. Rows that failed transiently are picked up by the next launch.
        if (unanswered == 0) addressRecoveryStore.setComplete(true)
        emit(ResultOf.Success(FULLY_RECOVERED))
    }.flowOn(ioDispatcher)

    private companion object {
        const val BATCH_SIZE = 30
        const val GEOCODE_INTERVAL_MILLIS = 120L
        const val REPORT_PROGRESS_FROM = 300
        const val FULLY_RECOVERED = 100f
        const val ALMOST_DONE = 99f
        val TAG: String = AddressServiceImpl::class.java.simpleName
    }
}
