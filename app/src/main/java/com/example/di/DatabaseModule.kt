package com.example.di

import android.content.Context
import com.example.core.DataStorePrefs
import com.example.data.local.LocalDataRepository
import com.example.data.local.NexoraDao
import com.example.data.local.NexoraDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideNexoraDatabase(
        @ApplicationContext context: Context
    ): NexoraDatabase = NexoraDatabase.getInstance(context)

    @Provides
    @Singleton
    fun provideNexoraDao(
        database: NexoraDatabase
    ): NexoraDao = database.nexoraDao()

    @Provides
    @Singleton
    fun provideLocalDataRepository(
        dao: NexoraDao
    ): LocalDataRepository = LocalDataRepository(dao)

    @Provides
    @Singleton
    fun provideDataStorePrefs(
        @ApplicationContext context: Context
    ): DataStorePrefs = DataStorePrefs(context)
}
