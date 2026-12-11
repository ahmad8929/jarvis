package com.jarvis.app.data.local.dao

import androidx.room.*
import com.jarvis.app.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE status = 'pending' ORDER BY CASE WHEN due_at IS NULL THEN 1 ELSE 0 END, due_at ASC, created_at ASC")
    fun observePending(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'completed' ORDER BY updated_at DESC")
    fun observeCompleted(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'pending' AND due_at IS NOT NULL AND due_at >= :startOfDay AND due_at < :endOfDay ORDER BY due_at ASC")
    fun observeToday(startOfDay: Long, endOfDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM tasks WHERE status = 'pending' ORDER BY created_at DESC")
    suspend fun getAllPending(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE status = 'pending' AND due_at IS NOT NULL AND due_at < :now ORDER BY due_at ASC")
    suspend fun getOverdue(now: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE status = 'completed' AND updated_at >= :since ORDER BY updated_at DESC")
    suspend fun getCompletedSince(since: Long): List<TaskEntity>
}
