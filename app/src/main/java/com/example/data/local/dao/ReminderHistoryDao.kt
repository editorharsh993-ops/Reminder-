package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ReminderHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderHistoryDao {
    @Query("SELECT * FROM reminder_history ORDER BY completedAtMillis DESC")
    fun observeAll(): Flow<List<ReminderHistoryEntity>>

    @Query("SELECT * FROM reminder_history ORDER BY completedAtMillis DESC")
    suspend fun getAllSync(): List<ReminderHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ReminderHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<ReminderHistoryEntity>)

    @Query("DELETE FROM reminder_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reminder_history")
    suspend fun deleteAll()
}
