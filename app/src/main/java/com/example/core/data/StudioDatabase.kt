package com.example.core.data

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
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val packageName: String,
    val versionName: String,
    val originalApkName: String?,
    val workspacePath: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val lastOpenedAt: Long,
    val stagedEditsCount: Int = 0,
    val notes: String = ""
)

@Entity(tableName = "mod_profiles")
data class ModProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val targetAppName: String,
    val cleanMetadata: Boolean,
    val stripUnusedLocales: Boolean,
    val signV1: Boolean,
    val signV2: Boolean,
    val createdAt: Long,
    val lastUsedAt: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC LIMIT :limit")
    fun observeRecentProjects(limit: Int = 5): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("UPDATE projects SET lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun touchProject(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET stagedEditsCount = :count, sizeBytes = :sizeBytes, lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun updateStagedCount(
        id: String,
        count: Int,
        sizeBytes: Long,
        timestamp: Long = System.currentTimeMillis()
    )
}

@Dao
interface ModProfileDao {
    @Query("SELECT * FROM mod_profiles ORDER BY lastUsedAt DESC")
    fun observeAllProfiles(): Flow<List<ModProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ModProfileEntity)

    @Query("DELETE FROM mod_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: String)
}

@Database(
    entities = [ProjectEntity::class, ModProfileEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun modProfileDao(): ModProfileDao

    companion object {
        @Volatile
        private var instance: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "vikku_studio.db"
                ).build().also { instance = it }
            }
        }
    }
}
