package com.antonio.samir.meteoritelandingsspots.data.location

import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.util.Log
import com.antonio.samir.meteoritelandingsspots.common.di.IoDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Outcome of one reverse-geocoding lookup. */
sealed interface GeocodeResult {

    data class Found(val address: String) : GeocodeResult

    /**
     * The geocoder answered and has no place name for these coordinates — open ocean, Antarctica,
     * empty desert. Definitive: asking again will not help.
     */
    data object NotFound : GeocodeResult

    /** The lookup itself failed (offline, throttled, backend error). Worth another go later. */
    data object Failed : GeocodeResult
}

/**
 * Reverse geocoding, replacing the old `GeoLocation` helper.
 *
 * The listener-based `Geocoder` API is used on API 33+ instead of the blocking overload deprecated
 * there.
 *
 * "No place name here" and "the lookup failed" are reported separately. They used to collapse
 * into one null, which left the caller unable to tell an unresolvable coordinate from a geocoder
 * that was down — so it retried the same unresolvable rows on every launch, forever.
 */
@Singleton
class GeocoderDataSource @Inject constructor(
    private val geocoder: Geocoder,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    fun isAvailable(): Boolean = Geocoder.isPresent()

    /** Resolves the coordinates to "City, State, Country". */
    suspend fun reverseGeocode(latitude: Double, longitude: Double): GeocodeResult {
        if (!isAvailable()) return GeocodeResult.Failed
        return try {
            // The platform gives no bound on how long a lookup may take, and a listener that is
            // never called would otherwise park the whole pass.
            withTimeoutOrNull(LOOKUP_TIMEOUT_MILLIS) { lookup(latitude, longitude) }
                ?: GeocodeResult.Failed
        } catch (cancellation: CancellationException) {
            // Not a geocoding failure: the worker is being stopped and must stop promptly.
            throw cancellation
        } catch (invalid: IllegalArgumentException) {
            // The platform rejects coordinates outside ±90° / ±180° by throwing. That is an
            // answer about the coordinates, not a failure of the service: retrying cannot help.
            GeocodeResult.NotFound
        } catch (failure: Exception) {
            // The blocking overload throws IOException for "service not available" and friends.
            Log.w(TAG, "Reverse geocoding failed", failure)
            GeocodeResult.Failed
        }
    }

    private suspend fun lookup(latitude: Double, longitude: Double): GeocodeResult =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.toResult())
                    }

                    override fun onError(errorMessage: String?) {
                        Log.w(TAG, "Geocoder error: $errorMessage")
                        if (continuation.isActive) continuation.resume(GeocodeResult.Failed)
                    }
                })
            }
        } else {
            withContext(ioDispatcher) {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty().toResult()
            }
        }

    private fun List<Address>.toResult(): GeocodeResult =
        firstOrNull()?.toDisplayString()?.let(GeocodeResult::Found) ?: GeocodeResult.NotFound

    private fun Address.toDisplayString(): String? = listOfNotNull(
        locality?.takeIf { it.isNotBlank() },
        adminArea?.takeIf { it.isNotBlank() },
        countryName?.takeIf { it.isNotBlank() },
    ).joinToString(", ").takeIf { it.isNotBlank() }

    private companion object {
        const val LOOKUP_TIMEOUT_MILLIS = 15_000L
        val TAG: String = GeocoderDataSource::class.java.simpleName
    }
}
