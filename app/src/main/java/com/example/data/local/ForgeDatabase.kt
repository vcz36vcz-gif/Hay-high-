package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalModelEntity::class,
        TaskConfigEntity::class,
        BenchmarkRunEntity::class,
        ChatMessageEntity::class,
        GeneratedImageEntity::class,
        IdeProjectEntity::class,
        IdeFileEntity::class,
        TuningDatasetEntity::class,
        TuningJobEntity::class,
        ModelLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ForgeDatabase : RoomDatabase() {
    abstract fun localModelDao(): LocalModelDao
    abstract fun taskConfigDao(): TaskConfigDao
    abstract fun benchmarkRunDao(): BenchmarkRunDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun generatedImageDao(): GeneratedImageDao
    abstract fun ideDao(): IdeDao
    abstract fun tuningDao(): TuningDao
    abstract fun modelLogDao(): ModelLogDao

    companion object {
        @Volatile
        private var INSTANCE: ForgeDatabase? = null

        fun getInstance(context: Context): ForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ForgeDatabase::class.java,
                    "localforge_studio.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
