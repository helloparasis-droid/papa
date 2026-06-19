package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TelegramDao {
    // Session management queries
    @Query("SELECT * FROM telegram_sessions ORDER BY phoneNumber ASC")
    fun getAllSessionsFlow(): Flow<List<TelegramSession>>

    @Query("SELECT * FROM telegram_sessions")
    suspend fun getAllSessions(): List<TelegramSession>

    @Query("SELECT * FROM telegram_sessions WHERE phoneNumber = :phone")
    suspend fun getSessionByPhone(phone: String): TelegramSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: TelegramSession)

    @Update
    suspend fun updateSession(session: TelegramSession)

    @Delete
    suspend fun deleteSession(session: TelegramSession)

    @Query("DELETE FROM telegram_sessions WHERE phoneNumber = :phone")
    suspend fun deleteSessionByPhone(phone: String)

    // Automation task queries
    @Query("SELECT * FROM automation_tasks ORDER BY id DESC")
    fun getAllTasksFlow(): Flow<List<AutomationTask>>

    @Query("SELECT * FROM automation_tasks WHERE id = :id")
    suspend fun getTaskById(id: Int): AutomationTask?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AutomationTask): Long

    @Update
    suspend fun updateTask(task: AutomationTask)

    @Query("UPDATE automation_tasks SET status = :status WHERE id = :id")
    suspend fun updateTaskStatus(id: Int, status: String)

    // Log management queries
    @Query("SELECT * FROM task_logs ORDER BY id DESC LIMIT 300")
    fun getRecentLogsFlow(): Flow<List<TaskLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: TaskLog)

    @Query("DELETE FROM task_logs")
    suspend fun clearAllLogs()
}
