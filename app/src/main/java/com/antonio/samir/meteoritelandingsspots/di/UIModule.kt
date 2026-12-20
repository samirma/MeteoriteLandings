package com.antonio.samir.meteoritelandingsspots.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.antonio.samir.meteoritelandingsspots.data.local.LocationPromptRepository
import com.antonio.samir.meteoritelandingsspots.data.local.LocationPromptRepositoryImpl
import com.antonio.samir.meteoritelandingsspots.data.local.UIThemeRepository
import com.antonio.samir.meteoritelandingsspots.data.local.UIThemeRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    /**
     * Provided through the graph rather than via a top-level `Context.dataStore` delegate, so a
     * test can point it at a temporary directory.
     */
    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create {
        context.preferencesDataStoreFile(DATA_STORE_NAME)
    }

    /**
     * Kept in `noBackupFilesDir`, unlike the theme preference. This flag describes the state of
     * the meteorite database, which is itself excluded from backup: restoring "complete" onto a
     * device whose database was just recreated from the asset would skip the pass it still needs.
     */
    @Provides
    @Singleton
    @AddressRecoveryPreferences
    fun provideAddressRecoveryDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create {
        File(context.noBackupFilesDir, ADDRESS_RECOVERY_FILE)
    }

    private const val DATA_STORE_NAME = "ui_theme"
    private const val ADDRESS_RECOVERY_FILE = "address_recovery.preferences_pb"
}

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AddressRecoveryPreferences

@Module
@InstallIn(SingletonComponent::class)
abstract class UIModule {

    @Binds
    @Singleton
    abstract fun bindUIThemeRepository(impl: UIThemeRepositoryImpl): UIThemeRepository

    @Binds
    @Singleton
    abstract fun bindLocationPromptRepository(
        impl: LocationPromptRepositoryImpl,
    ): LocationPromptRepository
}
