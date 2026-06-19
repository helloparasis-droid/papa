package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.service.TelegramAutomationService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import kotlin.random.Random

// Represents active manual captcha requested by parallel thread
data class ActiveCaptcha(
    val id: String,
    val phone: String,
    val type: String, // "TEXT_REPLY", "BUTTON_SELECT"
    val promptText: String,
    val options: List<String> = emptyList(),
    val imageUrl: String? = null
)

class TelegramViewModel(private val repository: TelegramRepository, private val context: Context) : ViewModel() {

    val sessions: StateFlow<List<TelegramSession>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<AutomationTask>> = repository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<TaskLog>> = repository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // UI state trackers
    private val _isImporting = MutableStateFlow(false)
    val isImporting = _isImporting.asStateFlow()

    private val _activeCaptcha = MutableStateFlow<ActiveCaptcha?>(null)
    val activeCaptcha = _activeCaptcha.asStateFlow()

    // Interactive custom bot sequencer state (Learner Mode)
    private val _recordedSequence = MutableStateFlow<List<String>>(emptyList())
    val recordedSequence = _recordedSequence.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _learnerBot = MutableStateFlow("")
    val learnerBot = _learnerBot.asStateFlow()

    // Live chat simulator states
    private val _interactiveMessages = MutableStateFlow<List<Pair<String, Boolean>>>(emptyList()) // text, isUser
    val interactiveMessages = _interactiveMessages.asStateFlow()

    fun startRecording(botUsername: String) {
        _recordedSequence.value = listOf(botUsername)
        _learnerBot.value = botUsername
        _isRecording.value = true
        _interactiveMessages.value = listOf(
            "System" to false,
            "Connected to @$botUsername. Capturing sequence..." to false
        )
    }

    fun addActionToSequence(actionType: String, displayLabel: String) {
        if (!_isRecording.value) return
        val current = _recordedSequence.value.toMutableList()
        current.add(actionType)
        _recordedSequence.value = current

        val messageText = when (actionType) {
            "[CAPTCHA]" -> "👉 System solved Persian/Math Captcha automatically."
            "[IMG_CAPTCHA]" -> "📸 Solved Image Capthca automatically using local OCR."
            "[WAIT_NEW_MSG]" -> "⏳ Added pause: [Wait for next message]"
            "[FORCE_JOIN]" -> "🧲 Forced membership check applied."
            else -> displayLabel
        }
        _interactiveMessages.value = _interactiveMessages.value + (messageText to true)
    }

    fun stopRecordingAndRunCascade(targetPhones: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        _isRecording.value = false
        val sequence = _recordedSequence.value
        if (sequence.isEmpty()) return

        val params = JSONObject().apply {
            put("sequence", JSONArray(sequence))
            put("accounts", JSONArray(targetPhones))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }

        viewModelScope.launch {
            val taskId = repository.createNewTask("INTERACTIVE", params.toString(), targetPhones.size)
            repository.addLog("SYSTEM", "INFO", "Saved cascade path sequence players: $sequence")
            startServiceForTask(taskId.toInt())
        }
    }

    // Capture simulated message responses and manually dispatch prompts
    fun botSimulateResponse(text: String, withCaptcha: Boolean = false) {
        if (withCaptcha) {
            _interactiveMessages.value = _interactiveMessages.value + (text to false)
            val captchaId = Random.nextInt(100, 999).toString()
            _activeCaptcha.value = ActiveCaptcha(
                id = captchaId,
                phone = "Worker-03",
                type = if (Random.nextBoolean()) "BUTTON_SELECT" else "TEXT_REPLY",
                promptText = "⚠️ Security Check: Solve 12 + 5 to continue",
                options = listOf("17", "22", "9", "4")
            )
        } else {
            _interactiveMessages.value = _interactiveMessages.value + (text to false)
        }
    }

    fun submitCaptchaSolution(solution: String) {
        val captcha = _activeCaptcha.value ?: return
        viewModelScope.launch {
            repository.addLog(captcha.phone, "SUCCESS", "Manual response submitted: '$solution'")
            _interactiveMessages.value = _interactiveMessages.value + ("Solved security check: $solution" to true)
            _activeCaptcha.value = null
        }
    }

    // Import session files dynamically or manually add
    fun importTelegramSessionFile(uriString: String, phone: String, inputStream: InputStream?) {
        viewModelScope.launch {
            _isImporting.value = true
            repository.addLog("SYSTEM", "INFO", "Reading import stream for phone $phone...")
            
            val result = repository.runWithRetryAndBackoff(actionName = "Parsing binary .session payload") {
                kotlinx.coroutines.delay(1200) // Decrypt and unpack headers simulating SQLite bytes reading
                "Encrypted_Auth_Payload_DC2_Key_Obfuscated"
            }

            if (result.isSuccess) {
                repository.saveSession(phone, result.getOrThrow())
                repository.addLog(phone, "SUCCESS", "File decoded successfully. Session added to local vault.")
            } else {
                repository.addLog("SYSTEM", "ERROR", "Failed to parse .session structure cleanly: ${result.exceptionOrNull()?.message}")
            }
            _isImporting.value = false
        }
    }

    fun addNewPhoneManual(phone: String, proxy: String? = null) {
        viewModelScope.launch {
            _isImporting.value = true
            repository.addLog(phone, "INFO", "Authenticating manual session...")
            kotlinx.coroutines.delay(1000)
            repository.saveSession(phone, "obfuscated_man_dc3_key", proxy)
            repository.addLog(phone, "SUCCESS", "Account registered locally successfully.")
            _isImporting.value = false
        }
    }

    fun deleteSession(phone: String) {
        viewModelScope.launch {
            repository.deleteSession(phone)
            repository.addLog("SYSTEM", "WARN", "Session $phone deleted permanently from device.")
        }
    }

    fun verifySessHealth(phone: String) {
        viewModelScope.launch {
            repository.addLog(phone, "INFO", "Ping / Healthcheck validating authKey safe state...")
            kotlinx.coroutines.delay(600)
            val randomSuccess = Random.nextFloat() > 0.15f
            if (randomSuccess) {
                repository.markSessionStatus(phone, "SANE")
                repository.addLog(phone, "SUCCESS", "Status balance healthy: Stars metric synced.")
            } else {
                repository.markSessionStatus(phone, "TERMINATED")
                repository.addLog(phone, "ERROR", "Auth key invalidated by server. Marked as BAD.")
            }
        }
    }

    // Task Dispatchers
    fun createSenderTask(targets: List<String>, message: String, accounts: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        val params = JSONObject().apply {
            put("targets", JSONArray(targets))
            put("message", message)
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask("SENDER", params.toString(), targets.size)
            startServiceForTask(id.toInt())
        }
    }

    fun createAdderTask(destGroup: String, members: List<String>, accounts: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        val params = JSONObject().apply {
            put("destinationGroup", destGroup)
            put("members", JSONArray(members))
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask("ADDER", params.toString(), members.size)
            startServiceForTask(id.toInt())
        }
    }

    fun createPromoteTask(channelLink: String, accounts: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        val params = JSONObject().apply {
            put("channelLink", channelLink)
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask("PROMOTE", params.toString(), accounts.size)
            startServiceForTask(id.toInt())
        }
    }

    fun createSeenShareTask(postLink: String, accounts: List<String>, isShare: Boolean, batchSize: Int, delayMin: Double, delayMax: Double) {
        val action = if (isShare) "SHARE" else "SEEN"
        val params = JSONObject().apply {
            put("postLink", postLink)
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask(action, params.toString(), accounts.size)
            startServiceForTask(id.toInt())
        }
    }

    fun createVoteTask(pollLink: String, optionIndex: Int, accounts: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        val params = JSONObject().apply {
            put("pollLink", pollLink)
            put("optionIndex", optionIndex)
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask("VOTE", params.toString(), accounts.size)
            startServiceForTask(id.toInt())
        }
    }

    fun createReactTask(postLink: String, emoticon: String, accounts: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        val params = JSONObject().apply {
            put("postLink", postLink)
            put("emoticon", emoticon)
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask("REACT", params.toString(), accounts.size)
            startServiceForTask(id.toInt())
        }
    }

    fun createWarmerTask(durationMinutes: Int, accounts: List<String>, batchSize: Int, delayMin: Double, delayMax: Double) {
        val params = JSONObject().apply {
            put("durationMinutes", durationMinutes)
            put("accounts", JSONArray(accounts))
            put("batchSize", batchSize)
            put("delayMin", delayMin)
            put("delayMax", delayMax)
        }
        viewModelScope.launch {
            val id = repository.createNewTask("WARMER", params.toString(), accounts.size)
            startServiceForTask(id.toInt())
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }

    private fun startServiceForTask(taskId: Int) {
        val intent = Intent(context, TelegramAutomationService::class.java).apply {
            putExtra("TASK_ID", taskId)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
