package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_tasks")
data class CachedTaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val assignedAgentName: String,
    val status: String,
    val resultContent: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_projects")
data class CachedProjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val department: String,
    val summary: String,
    val agentName: String,
    val status: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_knowledge")
data class CachedKnowledgeEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val content: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "offline_commands")
data class OfflineCommandEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val userId: String,
    val commandText: String,
    val modelName: String,
    val syncStatus: String = "PENDING",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "scheduled_tasks")
data class ScheduledTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val title: String,
    val notes: String = "",
    val category: String = "Productivity",
    val assignedAgentId: String = "ceo_orchestrator",
    val priority: String = "MEDIUM",
    val scheduledAtMillis: Long,
    val recurrence: String = "NONE",
    val status: String = "PENDING",
    val autoRunWithAi: Boolean = false,
    val reminderEnabled: Boolean = true,
    val subtasksSerialized: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_agents")
data class CustomAgentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val roleTitle: String,
    val departmentName: String,
    val instructions: String,
    val capabilitiesCsv: String,
    val toolsCsv: String,
    val preferredModel: String = "gemini-3.8-flash",
    val requiresApprovalForExternal: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_ai_responses")
data class CachedAiResponseEntity(
    @PrimaryKey val cacheKey: String,
    val agentId: String,
    val modelName: String,
    val promptPreview: String,
    val responseText: String,
    val estimatedTokensSaved: Long,
    val hitCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val expiresAtMillis: Long = System.currentTimeMillis() + 86_400_000L
)

@Dao
interface NexoraDao {
    @Query("SELECT * FROM cached_tasks WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeCachedTasks(userId: String): Flow<List<CachedTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(items: List<CachedTaskEntity>)

    @Query("DELETE FROM cached_tasks WHERE userId = :userId")
    suspend fun clearTasksForUser(userId: String)

    @Query("SELECT * FROM cached_projects WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeCachedProjects(userId: String): Flow<List<CachedProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(items: List<CachedProjectEntity>)

    @Query("DELETE FROM cached_projects WHERE userId = :userId")
    suspend fun clearProjectsForUser(userId: String)

    @Query("SELECT * FROM cached_knowledge WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeCachedKnowledge(userId: String): Flow<List<CachedKnowledgeEntity>>

    @Query(
        "SELECT * FROM cached_knowledge WHERE userId = :userId " +
            "AND (title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%') " +
            "ORDER BY updatedAtMillis DESC"
    )
    fun searchCachedKnowledge(userId: String, query: String): Flow<List<CachedKnowledgeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledge(items: List<CachedKnowledgeEntity>)

    @Query("DELETE FROM cached_knowledge WHERE userId = :userId")
    suspend fun clearKnowledgeForUser(userId: String)

    @Query("SELECT * FROM offline_commands WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeOfflineCommands(userId: String): Flow<List<OfflineCommandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfflineCommand(command: OfflineCommandEntity): Long

    @Query("DELETE FROM offline_commands WHERE localId = :localId")
    suspend fun deleteOfflineCommand(localId: Long)

    @Query("DELETE FROM offline_commands WHERE userId = :userId")
    suspend fun clearOfflineCommandsForUser(userId: String)

    @Query("SELECT * FROM scheduled_tasks WHERE userId = :userId ORDER BY CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END ASC, scheduledAtMillis ASC")
    fun observeScheduledTasks(userId: String): Flow<List<ScheduledTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduledTask(task: ScheduledTaskEntity): Long

    @Query("DELETE FROM scheduled_tasks WHERE id = :taskId")
    suspend fun deleteScheduledTask(taskId: Long)

    @Query("DELETE FROM scheduled_tasks WHERE userId = :userId")
    suspend fun clearScheduledTasksForUser(userId: String)

    @Query("SELECT * FROM custom_agents WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeCustomAgents(userId: String): Flow<List<CustomAgentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomAgent(agent: CustomAgentEntity)

    @Query("DELETE FROM custom_agents WHERE id = :agentId")
    suspend fun deleteCustomAgent(agentId: String)

    @Query("DELETE FROM custom_agents WHERE userId = :userId")
    suspend fun clearCustomAgentsForUser(userId: String)

    @Query("SELECT * FROM cached_ai_responses WHERE cacheKey = :cacheKey AND expiresAtMillis > :nowMillis LIMIT 1")
    suspend fun getValidCachedAiResponse(cacheKey: String, nowMillis: Long): CachedAiResponseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedAiResponse(entry: CachedAiResponseEntity)

    @Query("UPDATE cached_ai_responses SET hitCount = hitCount + 1 WHERE cacheKey = :cacheKey")
    suspend fun incrementAiCacheHit(cacheKey: String)

    @Query("SELECT COUNT(*) FROM cached_ai_responses WHERE expiresAtMillis > :nowMillis")
    fun observeAiCacheCount(nowMillis: Long = System.currentTimeMillis()): Flow<Int>

    @Query("DELETE FROM cached_ai_responses WHERE expiresAtMillis <= :nowMillis")
    suspend fun pruneExpiredAiCache(nowMillis: Long)

    @Query("DELETE FROM cached_ai_responses")
    suspend fun clearAllAiCache()

    @Transaction
    suspend fun clearAllUserLocalData(userId: String) {
        clearTasksForUser(userId)
        clearProjectsForUser(userId)
        clearKnowledgeForUser(userId)
        clearOfflineCommandsForUser(userId)
        clearScheduledTasksForUser(userId)
        clearCustomAgentsForUser(userId)
        clearAllAiCache()
    }
}

@Database(
    entities = [
        CachedTaskEntity::class,
        CachedProjectEntity::class,
        CachedKnowledgeEntity::class,
        OfflineCommandEntity::class,
        ScheduledTaskEntity::class,
        CustomAgentEntity::class,
        CachedAiResponseEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class NexoraDatabase : RoomDatabase() {
    abstract fun nexoraDao(): NexoraDao

    companion object {
        @Volatile
        private var INSTANCE: NexoraDatabase? = null

        fun getInstance(context: Context): NexoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexoraDatabase::class.java,
                    "nexora_offline_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
