package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalModelDao {
    @Query("SELECT * FROM local_models ORDER BY isActive DESC, addedAtMs DESC")
    fun observeAll(): Flow<List<LocalModelEntity>>

    @Query("SELECT * FROM local_models")
    suspend fun getAllOnce(): List<LocalModelEntity>

    @Query("SELECT * FROM local_models WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(model: LocalModelEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(models: List<LocalModelEntity>)

    @Query("DELETE FROM local_models WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE local_models SET isActive = (id = :activeId) WHERE modality = :modality")
    suspend fun setActiveForModality(modality: String, activeId: String)
}

@Dao
interface TaskConfigDao {
    @Query("SELECT * FROM task_configs ORDER BY jobType ASC")
    fun observeAll(): Flow<List<TaskConfigEntity>>

    @Query("SELECT * FROM task_configs WHERE jobType = :jobType LIMIT 1")
    suspend fun getByJob(jobType: String): TaskConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: TaskConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(configs: List<TaskConfigEntity>)
}

@Dao
interface BenchmarkRunDao {
    @Query("SELECT * FROM benchmark_runs ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<BenchmarkRunEntity>>

    @Query("SELECT * FROM benchmark_runs ORDER BY timestampMs DESC")
    suspend fun getAllOnce(): List<BenchmarkRunEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: BenchmarkRunEntity): Long

    @Query("DELETE FROM benchmark_runs")
    suspend fun clearAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMs ASC, id ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface GeneratedImageDao {
    @Query("SELECT * FROM generated_images ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<GeneratedImageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(image: GeneratedImageEntity): Long

    @Query("DELETE FROM generated_images WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface IdeDao {
    @Query("SELECT * FROM ide_projects ORDER BY updatedAtMs DESC")
    fun observeProjects(): Flow<List<IdeProjectEntity>>

    @Query("SELECT * FROM ide_files WHERE projectId = :projectId ORDER BY id ASC")
    fun observeFiles(projectId: String): Flow<List<IdeFileEntity>>

    @Query("SELECT * FROM ide_files WHERE projectId = :projectId ORDER BY id ASC")
    suspend fun getFilesOnce(projectId: String): List<IdeFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: IdeProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<IdeFileEntity>)

    @Update
    suspend fun updateFile(file: IdeFileEntity)

    @Query("DELETE FROM ide_projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: String)

    @Query("DELETE FROM ide_files WHERE projectId = :projectId")
    suspend fun deleteFilesForProject(projectId: String)
}

@Dao
interface TuningDao {
    @Query("SELECT * FROM tuning_datasets ORDER BY createdAtMs DESC")
    fun observeDatasets(): Flow<List<TuningDatasetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDataset(dataset: TuningDatasetEntity): Long

    @Query("SELECT * FROM tuning_jobs ORDER BY updatedAtMs DESC")
    fun observeJobs(): Flow<List<TuningJobEntity>>

    @Query("SELECT * FROM tuning_jobs WHERE id = :id LIMIT 1")
    suspend fun getJobById(id: Long): TuningJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: TuningJobEntity): Long

    @Query("DELETE FROM tuning_jobs WHERE id = :id")
    suspend fun deleteJob(id: Long)
}

@Dao
interface ModelLogDao {
    @Query("SELECT * FROM model_logs ORDER BY timestampMs DESC, id DESC LIMIT 500")
    fun observeRecent(): Flow<List<ModelLogEntity>>

    @Query("SELECT * FROM model_logs ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllOnce(): List<ModelLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ModelLogEntity): Long

    @Query("DELETE FROM model_logs")
    suspend fun clearAll()
}
