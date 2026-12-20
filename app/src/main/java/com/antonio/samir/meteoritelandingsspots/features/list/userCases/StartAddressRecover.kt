package com.antonio.samir.meteoritelandingsspots.features.list.userCases

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.antonio.samir.meteoritelandingsspots.data.local.AddressRecoveryStore
import com.antonio.samir.meteoritelandingsspots.service.address.AddressRecoverWorker
import javax.inject.Inject

/**
 * Enqueues the reverse-geocoding worker.
 *
 * Returns nothing: the work is unique, so [StatusAddressRecover] observes it by name. Handing back
 * this request's id would be misleading — under [ExistingWorkPolicy.KEEP] the id names a request
 * that is discarded whenever a pass is already running.
 */
class StartAddressRecover @Inject constructor(
    private val workManager: WorkManager,
    private val addressRecoveryStore: AddressRecoveryStore,
) {

    /**
     * @param force run the pass even if an earlier one already went over every meteorite. Used by
     *   the debug screen after refreshing the dataset, which can add rows the last pass never saw.
     */
    suspend operator fun invoke(force: Boolean = false) {
        if (force) {
            addressRecoveryStore.setComplete(false)
        } else if (addressRecoveryStore.isComplete()) {
            // Everything that can be resolved has been. Not even enqueueing keeps a launch from
            // waking WorkManager for a job whose only outcome is "nothing to do".
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = OneTimeWorkRequestBuilder<AddressRecoverWorker>()
            .setConstraints(constraints)
            .build()

        // KEEP rather than plain enqueue(): pressing the button twice used to stack a second
        // full geocoding pass on top of the one already running.
        workManager.enqueueUniqueWork(
            AddressRecoverWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}
