package com.antonio.samir.meteoritelandingsspots.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.antonio.samir.meteoritelandingsspots.di.AddressRecoveryPreferences
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers that the reverse-geocoding pass has been over every meteorite once.
 *
 * Some coordinates never resolve to a place name (open ocean, Antarctica), so "rows without an
 * address" never reaches zero and cannot be the stop condition. Without this the app re-ran the
 * pass, and re-queried the same unresolvable coordinates, on every single launch.
 */
interface AddressRecoveryStore {

    suspend fun isComplete(): Boolean

    suspend fun setComplete(complete: Boolean)
}

@Singleton
class AddressRecoveryStoreImpl @Inject constructor(
    @param:AddressRecoveryPreferences private val dataStore: DataStore<Preferences>,
) : AddressRecoveryStore {

    override suspend fun isComplete(): Boolean = dataStore.data
        // An unreadable file means "not known to be complete": run the pass again.
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .first()[COMPLETE_KEY] == true

    override suspend fun setComplete(complete: Boolean) {
        dataStore.edit { preferences -> preferences[COMPLETE_KEY] = complete }
    }

    private companion object {
        val COMPLETE_KEY = booleanPreferencesKey("address_recovery_complete")
    }
}
