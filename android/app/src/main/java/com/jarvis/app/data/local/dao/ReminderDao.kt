package com.jarvis.app.data.local.dao

import androidx.room.*
import com.jarvis.app.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE status = 'scheduled' ORDER BY scheduled_at ASC")
    fun observeScheduled(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE status = 'scheduled' AND scheduled_at >= :from ORDER BY scheduled_at ASC")
    fun observeUpcoming(from: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: String): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity)

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("UPDATE reminders SET status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long)

    @Query("UPDATE reminders SET scheduled_at = :newTime, updated_at = :updatedAt WHERE id = :id")
    suspend fun reschedule(id: String, newTime: Long, updatedAt: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: String)

    // Used by BootReceiver to restore all active alarms after reboot.
    @Query("SELECT * FROM reminders WHERE status = 'scheduled' AND scheduled_at > :now")
    suspend fun getAllActiveAfter(now: Long): List<ReminderEntity>

    @Query("SELECT MAX(alarm_request_code) FROM reminders")
    suspend fun getMaxRequestCode(): Int?
}
