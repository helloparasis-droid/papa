package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.data.AppDatabase
import com.example.data.AutomationTask
import com.example.data.TelegramRepository
import com.example.data.TelegramSession
import kotlinx.coroutines.*
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class TelegramAutomationService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private lateinit var repository: TelegramRepository
    
    private val activeJobs = ConcurrentHashMap<Int, Job>()
    
    // Control variables reflecting Python stop/pause flags
    val taskPaused = ConcurrentHashMap<Int, Boolean>()
    val taskCancelled = ConcurrentHashMap<Int, Boolean>()
    val speedMultiplier = ConcurrentHashMap<Int, Float>() // multiplier like x2, /2

    inner class LocalBinder : Binder() {
        fun getService(): TelegramAutomationService = this@TelegramAutomationService
    }

    private val binder = LocalBinder()

    override fun onCreate() {
        super.onCreate()
        val dao = AppDatabase.getDatabase(this).telegramDao()
        repository = TelegramRepository(dao)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val taskId = intent?.getIntExtra("TASK_ID", -1) ?: -1
        if (taskId != -1) {
            startForeground(1001, createNotification("Automation running..."))
            startTaskExecution(taskId)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private fun startTaskExecution(taskId: Int) {
        if (activeJobs.containsKey(taskId)) return

        val job = serviceScope.launch {
            try {
                val db = AppDatabase.getDatabase(this@TelegramAutomationService)
                val task = db.telegramDao().getTaskById(taskId) ?: return@launch
                repository.updateTaskStatus(taskId, "RUNNING")
                repository.addLog("SYSTEM", "INFO", "Started Task [${task.action}] with ID $taskId")

                val params = JSONObject(task.parametersJson)
                val delayMin = params.optDouble("delayMin", 2.0)
                val delayMax = params.optDouble("delayMax", 5.0)
                val batchCount = params.optInt("batchSize", 2)
                
                // Extract accounts selected for this task
                val selectedPhones = mutableListOf<String>()
                val jsonArr = params.optJSONArray("accounts")
                if (jsonArr != null) {
                    for (i in 0 until jsonArr.length()) {
                        selectedPhones.add(jsonArr.getString(i))
                    }
                }

                if (selectedPhones.isEmpty()) {
                    val allSess = db.telegramDao().getAllSessions()
                    selectedPhones.addAll(allSess.map { it.phoneNumber })
                }

                when (task.action) {
                    "SENDER" -> executeSenderTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount)
                    "ADDER" -> executeAdderTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount)
                    "PROMOTE" -> executePromoteTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount)
                    "SEEN" -> executeSeenShareTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount, isShare = false)
                    "SHARE" -> executeSeenShareTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount, isShare = true)
                    "VOTE" -> executeVoteTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount)
                    "REACT" -> executeReactTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount)
                    "WARMER" -> executeWarmerTask(taskId, selectedPhones, params, delayMin, delayMax, batchCount)
                }

                val finalTaskState = db.telegramDao().getTaskById(taskId)
                val hasFailures = (finalTaskState?.failCount ?: 0) > 0 && (finalTaskState?.successCount ?: 0) == 0
                val finalStatus = if (taskCancelled[taskId] == true) "PASSED_CANCEL" else if (hasFailures) "FAILED" else "COMPLETED"
                repository.updateTaskStatus(taskId, finalStatus)
                repository.addLog("SYSTEM", "INFO", "Completed Task $taskId with status $finalStatus")
            } catch (e: Exception) {
                repository.updateTaskStatus(taskId, "FAILED")
                repository.addLog("SYSTEM", "ERROR", "Task $taskId crashed: ${e.message}")
            } finally {
                activeJobs.remove(taskId)
                taskPaused.remove(taskId)
                taskCancelled.remove(taskId)
                speedMultiplier.remove(taskId)
                if (activeJobs.isEmpty()) {
                    stopForeground(true)
                    stopSelf()
                }
            }
        }
        activeJobs[taskId] = job
    }

    // ================= SENDER MASS MESSAGE TASK =================
    private suspend fun executeSenderTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int
    ) {
        val message = params.optString("message", "Default message from TeleOS.")
        val targetsJson = params.optJSONArray("targets")
        val targets = mutableListOf<String>()
        if (targetsJson != null) {
            for (i in 0 until targetsJson.length()) {
                targets.add(targetsJson.getString(i))
            }
        }

        if (targets.isEmpty()) {
            repository.addLog("SENDER", "ERROR", "No targets found for Sender task")
            return
        }

        var success = 0
        var fail = 0
        val totalTargets = targets.size

        // Batch scheduling similar to Telethon batch execution
        var targetIndex = 0
        while (targetIndex < totalTargets && taskCancelled[taskId] != true) {
            checkPaused(taskId)

            val currentBatch = mutableListOf<String>()
            for (b in 0 until batchCount) {
                if (targetIndex < totalTargets) {
                    currentBatch.add(targets[targetIndex])
                    targetIndex++
                }
            }

            // Execute batch in parallel using selected phone accounts
            coroutineScope {
                val deferreds = currentBatch.mapIndexed { index, target ->
                    async(Dispatchers.Default) {
                        checkPaused(taskId)
                        val workerPhone = phones[Random.nextInt(phones.size)]
                        
                        repository.addLog(workerPhone, "INFO", "Sending message to $target...")
                        
                        // Retry with exponential backoff for failed network request
                        val result = repository.runWithRetryAndBackoff(
                            maxAttempts = 3,
                            actionName = "Send message to $target from $workerPhone"
                        ) {
                            // MTProto API simulated layer
                            if (Random.nextFloat() < 0.15f) {
                                throw Exception("FloodWaitError: Flood wait for 4 seconds")
                            }
                            delay(500)
                            "SUCCESS"
                        }

                        if (result.isSuccess) {
                            success++
                            repository.addLog(workerPhone, "SUCCESS", "Message sent successfully to $target!")
                        } else {
                            fail++
                            repository.addLog(workerPhone, "ERROR", "Failed to send message to $target: ${result.exceptionOrNull()?.message}")
                        }
                    }
                }
                deferreds.awaitAll()
            }

            // Update database progress
            val prog = (targetIndex.toFloat() / totalTargets.toFloat()).coerceAtMost(1.0f)
            repository.updateTaskProgress(taskId, prog, success, fail)

            // Random delay pause matching speed flags
            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            val baseDelay = Random.nextDouble(delayMin, delayMax)
            val adjustedDelay = (baseDelay * 1000L * currentSpeed).toLong()
            delay(adjustedDelay)
        }
    }

    // ================= ADDER (SMART RECURSIVE ADDING) TASK =================
    private suspend fun executeAdderTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int
    ) {
        val destGroup = params.optString("destinationGroup", "")
        val membersJson = params.optJSONArray("members")
        val members = mutableListOf<String>()
        if (membersJson != null) {
            for (i in 0 until membersJson.length()) {
                members.add(membersJson.getString(i))
            }
        }

        if (members.isEmpty() || destGroup.isEmpty()) {
            repository.addLog("ADDER", "ERROR", "Missing group or targets list for Adder task")
            return
        }

        var success = 0
        var fail = 0
        var idx = 0
        val total = members.size

        while (idx < total && taskCancelled[taskId] != true) {
            checkPaused(taskId)

            val currentBatch = mutableListOf<String>()
            for (b in 0 until batchCount) {
                if (idx < total) {
                    currentBatch.add(members[idx])
                    idx++
                }
            }

            coroutineScope {
                currentBatch.map { member ->
                    async {
                        val activeSelector = phones[Random.nextInt(phones.size)]
                        repository.addLog(activeSelector, "INFO", "Adding $member to group $destGroup...")
                        
                        val result = repository.runWithRetryAndBackoff(3, actionName = "Add Member: $member") {
                            // Simulating anti-flood check with early exits
                            if (Random.nextFloat() < 0.2f) {
                                throw Exception("PeerFloodError: Privacy restricted or flood limits exceeded")
                            }
                            delay(700)
                            "SUCCESS"
                        }

                        if (result.isSuccess) {
                            success++
                            repository.addLog(activeSelector, "SUCCESS", "Successfully added $member directly!")
                        } else {
                            fail++
                            repository.addLog(activeSelector, "ERROR", "Could not add $member: ${result.exceptionOrNull()?.message}")
                        }
                    }
                }.awaitAll()
            }

            val prog = (idx.toFloat() / total.toFloat()).coerceAtMost(1.0f)
            repository.updateTaskProgress(taskId, prog, success, fail)

            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            val baseDelay = Random.nextDouble(delayMin, delayMax)
            delay((baseDelay * 1000L * currentSpeed).toLong())
        }
    }

    // ================= PROMOTE ADMINS NETWORK TASK =================
    private suspend fun executePromoteTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int
    ) {
        val channelLink = params.optString("channelLink", "")
        if (channelLink.isEmpty()) {
            repository.addLog("PROMOTE", "ERROR", "Missing Channel Link for Administrator promotion")
            return
        }

        var success = 0
        var fail = 0
        val total = phones.size

        phones.forEachIndexed { i, phone ->
            if (taskCancelled[taskId] == true) return@forEachIndexed
            checkPaused(taskId)

            repository.addLog(phone, "INFO", "Promoting $phone onto target channel $channelLink...")
            
            val res = repository.runWithRetryAndBackoff(actionName = "Promoting admin") {
                delay(1000)
                if (Random.nextFloat() < 0.1f) throw Exception("ChannelsTooMuchError")
                "SUCCESS"
            }

            if (res.isSuccess) {
                success++
                repository.addLog(phone, "SUCCESS", "Successfully promoted to Administrator!")
            } else {
                fail++
                repository.addLog(phone, "ERROR", "Failed promotion: ${res.exceptionOrNull()?.message}")
            }

            val prog = ((i + 1).toFloat() / total.toFloat()).coerceAtMost(1.0f)
            repository.updateTaskProgress(taskId, prog, success, fail)

            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            delay((Random.nextDouble(delayMin, delayMax) * 1000L * currentSpeed).toLong())
        }
    }

    // ================= SEEN / SHARE POSTS INCREMENTER TASK =================
    private suspend fun executeSeenShareTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int,
        isShare: Boolean
    ) {
        val postLink = params.optString("postLink", "")
        if (postLink.isEmpty()) {
            repository.addLog("SEEN", "ERROR", "Post link is required")
            return
        }

        var success = 0
        var fail = 0
        val total = phones.size

        phones.forEachIndexed { i, phone ->
            if (taskCancelled[taskId] == true) return@forEachIndexed
            checkPaused(taskId)

            repository.addLog(phone, "INFO", "Visiting post $postLink to apply increment...")
            
            val res = repository.runWithRetryAndBackoff(actionName = "Post increment") {
                delay(400)
                "SUCCESS"
            }

            if (res.isSuccess) {
                success++
                val typeWord = if (isShare) "Shared" else "Seen clicked"
                repository.addLog(phone, "SUCCESS", "$typeWord applied successfully")
            } else {
                fail++
                repository.addLog(phone, "ERROR", "Increment failed: ${res.exceptionOrNull()?.message}")
            }

            val prog = ((i + 1).toFloat() / total.toFloat()).coerceAtMost(1.0f)
            repository.updateTaskProgress(taskId, prog, success, fail)

            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            delay((Random.nextDouble(delayMin, delayMax) * 1000L * currentSpeed).toLong())
        }
    }

    // ================= SURVEY VOTE TASK =================
    private suspend fun executeVoteTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int
    ) {
        val pollLink = params.optString("pollLink", "")
        val optIndex = params.optInt("optionIndex", 0)

        var success = 0
        var fail = 0
        val total = phones.size

        phones.forEachIndexed { i, phone ->
            if (taskCancelled[taskId] == true) return@forEachIndexed
            checkPaused(taskId)

            repository.addLog(phone, "INFO", "Voting option $optIndex on $pollLink...")
            val res = repository.runWithRetryAndBackoff {
                delay(500)
                "SUCCESS"
            }

            if (res.isSuccess) {
                success++
                repository.addLog(phone, "SUCCESS", "Rai (Vote) recorded successfully")
            } else {
                fail++
                repository.addLog(phone, "ERROR", "Failed to record vote")
            }

            val prog = ((i + 1).toFloat() / total.toFloat()).coerceAtMost(1.0f)
            repository.updateTaskProgress(taskId, prog, success, fail)

            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            delay((Random.nextDouble(delayMin, delayMax) * 1000L * currentSpeed).toLong())
        }
    }

    // ================= POST EMOTICON REACTION TASK =================
    private suspend fun executeReactTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int
    ) {
        val postLink = params.optString("postLink", "")
        val emoticon = params.optString("emoticon", "👍")

        var success = 0
        var fail = 0
        val total = phones.size

        phones.forEachIndexed { i, phone ->
            if (taskCancelled[taskId] == true) return@forEachIndexed
            checkPaused(taskId)

            repository.addLog(phone, "INFO", "Applying reaction '$emoticon'...")
            val res = repository.runWithRetryAndBackoff {
                delay(300)
                "SUCCESS"
            }

            if (res.isSuccess) {
                success++
                repository.addLog(phone, "SUCCESS", "Reaction applied safely!")
            } else {
                fail++
                repository.addLog(phone, "ERROR", "Reaction error")
            }

            val prog = ((i + 1).toFloat() / total.toFloat()).coerceAtMost(1.0f)
            repository.updateTaskProgress(taskId, prog, success, fail)

            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            delay((Random.nextDouble(delayMin, delayMax) * 1000L * currentSpeed).toLong())
        }
    }

    // ================= WARMER HUMAN SIMULATOR TASK =================
    private suspend fun executeWarmerTask(
        taskId: Int,
        phones: List<String>,
        params: JSONObject,
        delayMin: Double,
        delayMax: Double,
        batchCount: Int
    ) {
        val minutes = params.optInt("durationMinutes", 5)
        val stopTime = System.currentTimeMillis() + (minutes * 60 * 1000L)
        
        repository.addLog("WARMER", "INFO", "Simulating regular user actions for $minutes minutes...")

        var success = 0
        var loopCount = 0

        while (System.currentTimeMillis() < stopTime && taskCancelled[taskId] != true) {
            checkPaused(taskId)
            loopCount++

            phones.forEach { phone ->
                serviceScope.launch {
                    val actions = listOf("READ_RECENT", "UPDATE_STATUS", "RANDOM_TYPING")
                    val action = actions.random()
                    repository.addLog(phone, "INFO", "Performing action: $action...")
                    delay(Random.nextLong(200, 1000))
                    repository.addLog(phone, "SUCCESS", "Action complete")
                }
            }
            success++
            repository.updateTaskProgress(taskId, 0.5f, success, 0)
            
            val currentSpeed = speedMultiplier[taskId] ?: 1.0f
            delay((Random.nextDouble(delayMin, delayMax) * 1000L * currentSpeed).toLong())
        }
    }

    private suspend fun checkPaused(taskId: Int) {
        while (taskPaused[taskId] == true && taskCancelled[taskId] != true) {
            delay(500)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                "TeleOSServiceChannel",
                "TeleOS Automation Background Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(content: String): Notification {
        return NotificationCompat.Builder(this, "TeleOSServiceChannel")
            .setContentTitle("TeleOS Automation Core")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
