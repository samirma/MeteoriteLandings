package com.antonio.samir.meteoritelandingsspots.service.address

import com.antonio.samir.meteoritelandingsspots.common.DataError
import com.antonio.samir.meteoritelandingsspots.common.ResultOf
import com.antonio.samir.meteoritelandingsspots.data.location.GeocodeResult
import com.antonio.samir.meteoritelandingsspots.data.location.GeocoderDataSource
import com.antonio.samir.meteoritelandingsspots.testing.FakeAddressRecoveryStore
import com.antonio.samir.meteoritelandingsspots.testing.FakeMeteoriteLocalRepository
import com.antonio.samir.meteoritelandingsspots.testing.meteorite
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddressServiceImplTest {

    private val geocoder = mockk<GeocoderDataSource> {
        every { isAvailable() } returns true
    }
    private val store = FakeAddressRecoveryStore()

    // The dispatcher has to share runTest's scheduler, otherwise the pacing delay between
    // geocoder calls runs in real time instead of virtual time and the test hangs.
    private fun TestScope.service(repository: FakeMeteoriteLocalRepository) = AddressServiceImpl(
        meteoriteLocalRepository = repository,
        geocoderDataSource = geocoder,
        addressRecoveryStore = store,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `completes once every meteorite has an address`() = runTest {
        // The regression this guards: the old implementation collected an observable Room query
        // that its own writes re-triggered, so the flow never finished and the worker driving it
        // ran until WorkManager killed it.
        val repository = FakeMeteoriteLocalRepository((1..5).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } returns GeocodeResult.Found("Somewhere")

        val results = service(repository).recoveryAddress().toList()

        assertTrue(results.last() is ResultOf.Success)
        assertEquals(0, repository.getMeteoritesWithoutAddressCount())
        assertTrue(store.complete)
    }

    @Test
    fun `asks about each meteorite once even when none can be resolved`() = runTest {
        // The regression this guards: the pass re-fetched "the first 30 rows without an address",
        // so unresolvable rows at the head of the table were asked about three times per launch,
        // on every launch, and the rows behind them were never reached.
        val repository = FakeMeteoriteLocalRepository((1..100).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } returns GeocodeResult.NotFound

        val results = service(repository).recoveryAddress().toList()

        assertTrue(results.last() is ResultOf.Success)
        coVerify(exactly = 100) { geocoder.reverseGeocode(any(), any()) }
    }

    @Test
    fun `a pass with only definitive answers is recorded so it never runs again`() = runTest {
        val repository = FakeMeteoriteLocalRepository((1..40).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } returns GeocodeResult.NotFound

        service(repository).recoveryAddress().toList()

        assertTrue(store.complete)
    }

    @Test
    fun `unresolvable rows do not block the ones behind them`() = runTest {
        val repository = FakeMeteoriteLocalRepository((1..70).map { meteorite(it) })
        // Latitude is 50 + id in the fixtures: the first 60 rows resolve to nothing.
        coEvery { geocoder.reverseGeocode(any(), any()) } answers {
            if (firstArg<Double>() <= 110.0) GeocodeResult.NotFound else GeocodeResult.Found("Found")
        }

        service(repository).recoveryAddress().toList()

        assertEquals("Found", repository.stored.getValue(70).address)
        assertNull(repository.stored.getValue(1).address)
    }

    @Test
    fun `stops instead of working through the table when the geocoder is down`() = runTest {
        val repository = FakeMeteoriteLocalRepository((1..100).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } returns GeocodeResult.Failed

        val results = service(repository).recoveryAddress().toList()

        assertEquals(ResultOf.Error(DataError.GEOCODER_UNAVAILABLE), results.last())
        // One batch, not all hundred rows.
        coVerify(exactly = 30) { geocoder.reverseGeocode(any(), any()) }
        assertFalse(store.complete)
    }

    @Test
    fun `a pass with transient failures finishes but is not recorded as complete`() = runTest {
        val repository = FakeMeteoriteLocalRepository((1..10).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } answers {
            if (firstArg<Double>() == 55.0) GeocodeResult.Failed else GeocodeResult.Found("Found")
        }

        val results = service(repository).recoveryAddress().toList()

        assertTrue(results.last() is ResultOf.Success)
        // Left unset so the next launch tries the row that failed again.
        assertFalse(store.complete)
        assertEquals(1, repository.getMeteoritesWithoutAddressCount())
    }

    @Test
    fun `a long pass reports increasing progress`() = runTest {
        val repository = FakeMeteoriteLocalRepository((1..400).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } returns GeocodeResult.Found("Somewhere")

        val progress = service(repository).recoveryAddress()
            .toList()
            .filterIsInstance<ResultOf.InProgress>()
            .mapNotNull { it.progress }

        assertTrue("expected progress updates", progress.isNotEmpty())
        assertEquals(progress.sorted(), progress)
        assertTrue("stays below 100 until Success", progress.all { it < 100f })
    }

    @Test
    fun `a short pass reports no percentage`() = runTest {
        // A few dozen rows take seconds; the list screen should not flash a progress bar for it.
        val repository = FakeMeteoriteLocalRepository((1..40).map { meteorite(it) })
        coEvery { geocoder.reverseGeocode(any(), any()) } returns GeocodeResult.Found("Somewhere")

        val progress = service(repository).recoveryAddress()
            .toList()
            .filterIsInstance<ResultOf.InProgress>()

        assertTrue(progress.isNotEmpty())
        assertTrue(progress.all { it.progress == null })
    }

    @Test
    fun `fails fast when the device has no geocoder`() = runTest {
        val repository = FakeMeteoriteLocalRepository(listOf(meteorite(1)))
        every { geocoder.isAvailable() } returns false

        val result = service(repository).recoveryAddress().toList().single()

        assertEquals(ResultOf.Error(DataError.GEOCODER_UNAVAILABLE), result)
    }

    @Test
    fun `meteorites without a location are never sent to the geocoder`() = runTest {
        val repository = FakeMeteoriteLocalRepository(
            listOf(meteorite(1, latitude = null, longitude = null))
        )

        val results = service(repository).recoveryAddress().toList()

        assertTrue(results.single() is ResultOf.Success)
        assertTrue(store.complete)
        coVerify(exactly = 0) { geocoder.reverseGeocode(any(), any()) }
    }
}
