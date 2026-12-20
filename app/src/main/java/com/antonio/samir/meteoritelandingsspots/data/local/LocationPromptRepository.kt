package com.antonio.samir.meteoritelandingsspots.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the user has waved away the "allow location" banner.
 *
 * Location is optional, so "no" has to be an answer the app remembers. Before this the banner
 * came back on every launch for as long as the permission was not granted.
 */
interface LocationPromptRepository {

    val isDismissed: Flow<Boolean>

    suspend fun dismiss()
}

@Singleton
class LocationPromptRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : LocationPromptRepository {

    override val isDismissed: Flow<Boolean> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences -> preferences[DISMISSED_KEY] == true }

    override suspend fun dismiss() {
        dataStore.edit { preferences -> preferences[DISMISSED_KEY] = true }
    }

    private companion object {
        val DISMISSED_KEY = booleanPreferencesKey("location_prompt_dismissed")
    }
}
