package com.example.di

import android.content.Context
import com.example.core.AndroidNetworkMonitor
import com.example.core.DataStorePrefs
import com.example.core.NetworkMonitor
import com.example.core.TaskReminderScheduler
import com.example.core.TokenAndQuotaManager
import com.example.core.WorkManagerTaskReminderScheduler
import com.example.data.ai.NexoraAiService
import com.example.data.local.LocalDataRepository
import com.example.data.local.NexoraDao
import com.example.data.remote.NexoraFirestoreRepository
import com.example.domain.agent.SpecialistAgentFactory
import com.example.domain.orchestrator.CEOOrchestratorAgent
import com.example.domain.orchestrator.FirebaseCeoOrchestratorBackend
import com.example.domain.video.NexoraVideoEngine
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideNetworkMonitor(
        @ApplicationContext context: Context
    ): NetworkMonitor = AndroidNetworkMonitor(context)

    @Provides
    @Singleton
    fun provideTaskReminderScheduler(
        @ApplicationContext context: Context
    ): TaskReminderScheduler = WorkManagerTaskReminderScheduler(context)

    @Provides
    @Singleton
    fun provideTokenAndQuotaManager(): TokenAndQuotaManager = TokenAndQuotaManager()

    @Provides
    @Singleton
    fun provideNexoraVideoEngine(
        @ApplicationContext context: Context
    ): NexoraVideoEngine = NexoraVideoEngine(context)

    @Provides
    @Singleton
    fun provideNexoraFirestoreRepository(
        firestore: FirebaseFirestore,
        dao: NexoraDao,
        auth: FirebaseAuth,
        localRepo: LocalDataRepository
    ): NexoraFirestoreRepository = NexoraFirestoreRepository(
        db = firestore,
        dao = dao,
        auth = auth,
        localRepo = localRepo
    )

    @Provides
    @Singleton
    fun provideSpecialistAgentFactory(
        aiService: NexoraAiService,
        tokenManager: TokenAndQuotaManager,
        dao: NexoraDao,
        prefs: DataStorePrefs
    ): SpecialistAgentFactory {
        aiService.attachOptimizationShield(tokenManager, dao, prefs)
        return SpecialistAgentFactory(aiService)
    }

    @Provides
    @Singleton
    fun provideOrchestratorBackend(
        aiService: NexoraAiService,
        agentFactory: SpecialistAgentFactory
    ): CEOOrchestratorAgent.OrchestratorBackend = FirebaseCeoOrchestratorBackend(aiService, agentFactory)

    @Provides
    @Singleton
    fun provideCeoOrchestratorAgent(
        backend: CEOOrchestratorAgent.OrchestratorBackend
    ): CEOOrchestratorAgent = CEOOrchestratorAgent(backend = backend)
}
