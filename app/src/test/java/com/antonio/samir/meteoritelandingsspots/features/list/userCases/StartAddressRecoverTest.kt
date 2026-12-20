package com.antonio.samir.meteoritelandingsspots.features.list.userCases

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.antonio.samir.meteoritelandingsspots.service.address.AddressRecoverWorker
import com.antonio.samir.meteoritelandingsspots.testing.FakeAddressRecoveryStore
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Test

class StartAddressRecoverTest {

    private val workManager = mockk<WorkManager>(relaxed = true)
    private val store = FakeAddressRecoveryStore()
    private val startAddressRecover = StartAddressRecover(workManager, store)

    private fun verifyEnqueued(times: Int) = verify(exactly = times) {
        workManager.enqueueUniqueWork(
            AddressRecoverWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            any<OneTimeWorkRequest>(),
        )
    }

    @Test
    fun `enqueues the pass while there is still something to resolve`() = runTest {
        startAddressRecover()

        verifyEnqueued(times = 1)
    }

    @Test
    fun `does nothing once a pass has been over every meteorite`() = runTest {
        // The regression this guards: the list screen started the pass on every launch, and it
        // re-queried the same unresolvable coordinates each time.
        store.complete = true

        startAddressRecover()

        verifyEnqueued(times = 0)
    }

    @Test
    fun `forcing clears the record and runs the pass again`() = runTest {
        store.complete = true

        startAddressRecover(force = true)

        assertFalse(store.complete)
        verifyEnqueued(times = 1)
    }
}
