package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "telegram_sessions")
data class TelegramSession(
    @PrimaryKey val phoneNumber: String,
    val status: String, // "ACTIVE", "LIMIT", "BAD"
    val starsBalance: Int,
    val isPremium: Boolean,
    val authKey: String, // Encrypted payload representing MTProto credentials
    val proxyHost: String? = null,
    val proxyPort: Int? = null,
    val proxyUser: String? = null,
    val proxyPass: String? = null,
    val firstLanguageCode: String? = "fa",
    val lastChecked: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_tasks")
data class AutomationTask(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val action: String, // "SENDER", "ADDER", "PROMOTE", "SEEN", "VOTE", "REACT"
    val parametersJson: String,
    val status: String, // "PENDING", "RUNNING", "COMPLETED", "FAILED", "PAUSED"
    val progress: Float,
    val targetCount: Int,
    val successCount: Int,
    val failCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_logs")
data class TaskLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val sessionPhone: String,
    val logType: String, // "INFO", "SUCCESS", "ERROR", "WARNING"
    val message: String
)
