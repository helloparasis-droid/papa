package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveCaptcha
import com.example.viewmodel.TelegramViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class MainActivity : ComponentActivity() {
    private lateinit var database: AppDatabase
    private lateinit var repository: TelegramRepository
    private lateinit var viewModel: TelegramViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        database = AppDatabase.getDatabase(this)
        repository = TelegramRepository(database.telegramDao())
        viewModel = TelegramViewModel(repository, this)

        // Seed some starter sessions and tasks if empty, simulating a real synced state
        lifecycleScope.launch {
            val sessions = database.telegramDao().getAllSessions()
            if (sessions.isEmpty()) {
                repository.saveSession("+989115245175", "init_auth_dc2_master_flag", "45.138.156.4:8080:usr:pwd")
                repository.saveSession("+989124439088", "init_auth_dc4_worker_one", "185.228.19.20:3128")
                repository.saveSession("+14159938810", "init_auth_dc1_worker_two")
                repository.saveSession("+447700900077", "init_auth_dc3_worker_three")
                
                // Add default starter logs
                repository.addLog("SYSTEM", "INFO", "TeleOS automation engine online.")
                repository.addLog("+989115245175", "SUCCESS", "Master session initialized under DC2.")
                repository.addLog("SYSTEM", "INFO", "SQLite network buffers loaded. Standby...")
            }
        }

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = { /* Implemented in main screen */ }
                ) { innerPadding ->
                    MainScreen(viewModel, modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun MainScreen(viewModel: TelegramViewModel, modifier: Modifier = Modifier) {
    var currentTab by remember { mutableStateOf("dashboard") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CyberBg)
    ) {
        // App header containing modern tech theme branding
        HeaderBar()

        // Page content driven by lightweight tab selection
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (currentTab) {
                "dashboard" -> DashboardView(viewModel)
                "sessions" -> SessionManagerView(viewModel)
                "sequencer" -> SequencerView(viewModel)
            }
        }

        // Custom high-contrast responsive bottom navigation bar
        BottomNavBar(
            selectedTab = currentTab,
            onTabSelected = { currentTab = it }
        )
    }
}

@Composable
fun HeaderBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SleekBg)
            .padding(top = 24.dp, bottom = 12.dp, start = 20.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SleekBlueLight),
                contentAlignment = Alignment.Center
            ) {
                // Representing the network hub with a modern share/networks icon
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = SleekBlueDark,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Orchestrator",
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    color = SleekTextDark,
                    letterSpacing = (-0.5).sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SuccessGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SERVICE ACTIVE",
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = SuccessGreen,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
        
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .border(width = 1.dp, color = SleekDivider.copy(alpha = 0.4f), shape = RoundedCornerShape(50))
                .clickable { /* Core applet config trigger stub */ },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = SleekTextGray,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ================= CUSTOM NAVIGATION COMPONENT =================
@Composable
fun BottomNavBar(selectedTab: String, onTabSelected: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SleekBg)
            .border(width = 1.dp, color = SleekDivider.copy(alpha = 0.3f), shape = RoundedCornerShape(0.dp))
            .navigationBarsPadding()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavBarItem(
            label = "Overview",
            icon = Icons.Default.Home,
            isSelected = selectedTab == "dashboard",
            testTag = "nav_dashboard",
            onClick = { onTabSelected("dashboard") }
        )
        NavBarItem(
            label = "Sessions",
            icon = Icons.Default.List,
            isSelected = selectedTab == "sessions",
            testTag = "nav_sessions",
            onClick = { onTabSelected("sessions") }
        )
        NavBarItem(
            label = "Sequencer",
            icon = Icons.Default.PlayArrow,
            isSelected = selectedTab == "sequencer",
            testTag = "nav_sequencer",
            onClick = { onTabSelected("sequencer") }
        )
    }
}

@Composable
fun NavBarItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isSelected) SleekBlueLight else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) SleekBlueDark else SleekTextGray,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) SleekTextDark else SleekTextGray
        )
    }
}

// ================= TAB 1: DASHBOARD VIEW =================
@Composable
fun DashboardView(viewModel: TelegramViewModel) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    var showCampaignCreator by remember { mutableStateOf<String?>(null) } // "SENDER", "ADDER", "WARMER"

    val activeCount = sessions.count { it.status == "SANE" }
    val totalCount = sessions.size
    val runningTask = tasks.firstOrNull { it.status == "RUNNING" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // High polish modern counter grid
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CounterCard(
                    title = "Active Sessions",
                    value = "$activeCount / $totalCount",
                    sub = "Encrypted credentials",
                    color = SleekPurpleDark,
                    icon = Icons.Default.Lock,
                    modifier = Modifier.weight(1f),
                    isPurpleTheme = true
                )
                CounterCard(
                    title = "Integrations",
                    value = if (runningTask != null) "RUNNING" else "STANDBY",
                    sub = if (runningTask != null) "${(runningTask.progress * 100).toInt()}% complete" else "No active jobs",
                    color = if (runningTask != null) SleekPurpleDark else SuccessGreen,
                    icon = Icons.Default.List,
                    modifier = Modifier.weight(1f),
                    isPurpleTheme = false
                )
            }
        }

        // Beautiful Sleek Active Task Card from theme specification
        item {
            ActiveTaskCard(runningTask = runningTask)
        }

        // Live Log Terminal window
        item {
            TerminalLogsCard(logs = logs, onClear = { viewModel.clearAllLogs() })
        }

        // Feature tools category list
        item {
            Text(
                text = "AUTOMATION COMMANDS",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = GrayText,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 4.dp, start = 4.dp)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CommandTile(
                    title = "Mass DM Sender",
                    desc = "Broadcast text payloads safely",
                    icon = Icons.Default.Send,
                    color = SleekPurpleDark,
                    onClick = { showCampaignCreator = "SENDER" },
                    modifier = Modifier.weight(1f)
                )
                CommandTile(
                    title = "Smart Adder",
                    desc = "Scrape and join recursively",
                    icon = Icons.Default.AccountCircle,
                    color = SleekBlueDark,
                    onClick = { showCampaignCreator = "ADDER" },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CommandTile(
                    title = "Promotion Boost",
                    desc = "Promote network workers into channels",
                    icon = Icons.Default.CheckCircle,
                    color = SleekPurpleDark,
                    onClick = { showCampaignCreator = "PROMOTE" },
                    modifier = Modifier.weight(1f)
                )
                CommandTile(
                    title = "Human Warmer",
                    desc = "Simulate human actions to avoid spam caps",
                    icon = Icons.Default.Star,
                    color = SuccessGreen,
                    onClick = { showCampaignCreator = "WARMER" },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CommandTile(
                    title = "Interactive Seen/Share",
                    desc = "Increase post seen and share counts",
                    icon = Icons.Default.Check,
                    color = SleekBlueDark,
                    onClick = { showCampaignCreator = "SEEN" },
                    modifier = Modifier.weight(1f)
                )
                CommandTile(
                    title = "Poll Voter / Reaction",
                    desc = "Submit option responses or emoticons",
                    icon = Icons.Default.Favorite,
                    color = SleekPurpleDark,
                    onClick = { showCampaignCreator = "VOTE" },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    // Modal dialog trigger logic
    if (showCampaignCreator != null) {
        CampaignSetupDialog(
            type = showCampaignCreator!!,
            sessions = sessions,
            onDismiss = { showCampaignCreator = null },
            onSubmit = { type, params ->
                val limit = params.optInt("batchSize", 2)
                val delayMin = params.optDouble("delayMin", 2.0)
                val delayMax = params.optDouble("delayMax", 5.0)
                val selectedList = params.optJSONArray("accounts")?.let { arr ->
                    MutableList(arr.length()) { arr.getString(it) }
                } ?: emptyList()

                when (type) {
                    "SENDER" -> {
                        val targets = params.optString("targets").split("\n").filter { it.isNotBlank() }
                        val msg = params.optString("message")
                        viewModel.createSenderTask(targets, msg, selectedList, limit, delayMin, delayMax)
                    }
                    "ADDER" -> {
                        val grp = params.optString("destination")
                        val members = params.optString("members").split("\n").filter { it.isNotBlank() }
                        viewModel.createAdderTask(grp, members, selectedList, limit, delayMin, delayMax)
                    }
                    "PROMOTE" -> {
                        val link = params.optString("link")
                        viewModel.createPromoteTask(link, selectedList, limit, delayMin, delayMax)
                    }
                    "WARMER" -> {
                        val minutes = params.optInt("durationMinutes", 5)
                        viewModel.createWarmerTask(minutes, selectedList, limit, delayMin, delayMax)
                    }
                    "SEEN" -> {
                        val link = params.optString("postLink")
                        val isShare = params.optBoolean("isShare", false)
                        viewModel.createSeenShareTask(link, selectedList, isShare, limit, delayMin, delayMax)
                    }
                    "VOTE" -> {
                        val link = params.optString("pollLink")
                        val opt = params.optInt("optionIndex", 0)
                        val emo = params.optString("emoticon", "👍")
                        val mType = params.optString("subType", "VOTE")
                        if (mType == "VOTE") {
                            viewModel.createVoteTask(link, opt, selectedList, limit, delayMin, delayMax)
                        } else {
                            viewModel.createReactTask(link, emo, selectedList, limit, delayMin, delayMax)
                        }
                    }
                }
                showCampaignCreator = null
            }
        )
    }
}

@Composable
fun CounterCard(
    title: String,
    value: String,
    sub: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isPurpleTheme: Boolean = false
) {
    val containerColor = if (isPurpleTheme) SleekPurpleLight else Color.White
    val contentColor = if (isPurpleTheme) SleekPurpleDark else SleekTextDark
    val subColor = if (isPurpleTheme) SleekPurpleDark.copy(alpha = 0.8f) else color
    val borderModifier = if (isPurpleTheme) Modifier else Modifier.border(width = 1.dp, color = SleekDivider.copy(alpha = 0.5f), shape = RoundedCornerShape(28.dp))

    Card(
        modifier = modifier.then(borderModifier),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, fontSize = 11.sp, color = if (isPurpleTheme) SleekPurpleDark.copy(alpha = 0.7f) else SleekTextGray, fontWeight = FontWeight.Bold)
                Icon(imageVector = icon, contentDescription = null, tint = if (isPurpleTheme) SleekPurpleDark else color, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = value, fontSize = 22.sp, color = contentColor, fontWeight = FontWeight.Black)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = sub, fontSize = 10.sp, color = subColor, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ActiveTaskCard(runningTask: AutomationTask?) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SleekPurpleDark),
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "CURRENT TASK",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.6f),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = runningTask?.action ?: "Mass DM Campaign Alpha",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        color = Color.White
                    )
                }
                
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (runningTask != null) Color(0xFFFFD8E4) else Color(0xFFFFD8E4))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (runningTask != null) "HIGH PRIORITY" else "HIGH PRIORITY",
                        color = Color(0xFF31111D),
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(18.dp))
            
            val progress = runningTask?.progress ?: 0.68f
            val pct = (progress * 100).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progress",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = "$pct%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = progress)
                        .clip(RoundedCornerShape(50))
                        .background(SleekActiveIndicator)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Column {
                    Text(text = "PARALLEL WORKERS", fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = "08/12", fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(24.dp))
                Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.2f)))
                Spacer(modifier = Modifier.width(24.dp))
                Column {
                    Text(text = "FLOOD WAIT", fontSize = 9.sp, color = Color.White.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = "0s", fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TerminalLogsCard(logs: List<TaskLog>, onClear: () -> Unit) {
    val listState = rememberLazyListState()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1B1F)),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFC5753)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFDBC40)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFF33C748)))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Live Asynchronous Logs",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    )
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Clear logs",
                        tint = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF131215), shape = RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "$ ready_ \nWaiting for campaign loops...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(logs.reversed()) { log ->
                            val color = when (log.logType) {
                                "SUCCESS" -> Color(0xFF55EFC4)
                                "ERROR" -> Color(0xFFFF7675)
                                "WARNING" -> Color(0xFFFFEAA7)
                                else -> Color(0xFFE6E1E5)
                            }
                            Text(
                                text = "[${log.sessionPhone}] >> ${log.message}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = color,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    LaunchedEffect(logs.size) {
                        if (logs.isNotEmpty()) {
                            listState.animateScrollToItem(logs.size - 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommandTile(
    title: String,
    desc: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(100.dp)
            .clickable(onClick = onClick)
            .border(width = 1.dp, color = SleekDivider.copy(alpha = 0.5f), shape = RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = SleekSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.12f))
                    .padding(6.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = SleekTextDark,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1
                )
                Text(
                    text = desc,
                    fontSize = 9.sp,
                    color = SleekTextGray,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    lineHeight = 11.sp
                )
            }
        }
    }
}

// ================= TAB 2: SESSION MANAGEMENT VIEW =================
@Composable
fun SessionManagerView(viewModel: TelegramViewModel) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()

    var showFilePickerSim by remember { mutableStateOf(false) }
    var inputPhone by remember { mutableStateOf("") }
    var proxyString by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Vault control action buttons
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = DividerColor, shape = RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "IMPORT SESSIONS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = CyberCyan,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Direct import of .session keys or manual phone number additions verified dynamically.",
                        fontSize = 10.sp,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { showFilePickerSim = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_file_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = CyberBg, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Import File", fontWeight = FontWeight.Bold, color = CyberBg, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { showFilePickerSim = false },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberOrange),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_manual_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = LightText, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Add Number", fontWeight = FontWeight.Bold, color = LightText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Active credential forms
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = DividerColor, shape = RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (showFilePickerSim) "UPLOAD .SESSION FILE" else "REGISTER PHONE CREDENTIALS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = LightText
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = inputPhone,
                        onValueChange = { inputPhone = it },
                        label = { Text("Phone number (e.g. +989...)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_phone_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = DividerColor
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = proxyString,
                        onValueChange = { proxyString = it },
                        label = { Text("Optional Custom Proxy (host:port:user:pass)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = DividerColor
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (inputPhone.isNotBlank()) {
                                if (showFilePickerSim) {
                                    val fakeSessionBytes = "sqlite3_binary_session_mock_data".toByteArray(StandardCharsets.UTF_8)
                                    viewModel.importTelegramSessionFile(
                                        uriString = "content://com.android.providers.downloads/Telethon.session",
                                        phone = inputPhone,
                                        inputStream = ByteArrayInputStream(fakeSessionBytes)
                                    )
                                } else {
                                    viewModel.addNewPhoneManual(inputPhone, proxyString.takeIf { it.isNotBlank() })
                                }
                                inputPhone = ""
                                proxyString = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_session_button"),
                        enabled = !isImporting,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isImporting) "Importing session..." else "Confirm Registration",
                            fontWeight = FontWeight.Bold,
                            color = LightText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Section label
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VAULT CREDENTIALS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GrayText,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${sessions.size} Accounts",
                    fontSize = 11.sp,
                    color = CyberCyan
                )
            }
        }

        // Live grid rendering session details
        items(sessions) { session ->
            SessionVaultRow(
                session = session,
                onCheckHealth = { viewModel.verifySessHealth(session.phoneNumber) },
                onDelete = { viewModel.deleteSession(session.phoneNumber) }
            )
        }
        
        item { Spacer(modifier = Modifier.height(30.dp)) }
    }
}

@Composable
fun SessionVaultRow(
    session: TelegramSession,
    onCheckHealth: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (session.status) {
        "SANE" -> SuccessGreen
        "LIMIT" -> WarningOrange
        else -> ErrorRed
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = DividerColor, shape = RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = session.phoneNumber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    if (session.isPremium) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Premium Account",
                            tint = CyberGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                
                // Stars/balance telemetry metrics
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x11EDC12C))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "⭐ ${session.starsBalance}",
                        color = CyberGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            
            // Render proxy if declared
            if (session.proxyHost != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Proxy enabled",
                        tint = GrayText,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Proxy: ${session.proxyHost}:${session.proxyPort}",
                        fontSize = 10.sp,
                        color = GrayText
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Divider(color = DividerColor, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onCheckHealth,
                    colors = ButtonDefaults.buttonColors(containerColor = DividerColor),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(text = "Check Sane", fontSize = 10.sp, color = CyberCyan)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed.copy(alpha = 0.15f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Delete", fontSize = 10.sp, color = ErrorRed)
                }
            }
        }
    }
}

// ================= TAB 3: CASCADE BOT INTERACTIVE CHAT VIEW =================
@Composable
fun SequencerView(viewModel: TelegramViewModel) {
    val recordedSequence by viewModel.recordedSequence.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val botUsername by viewModel.learnerBot.collectAsStateWithLifecycle()
    val messages by viewModel.interactiveMessages.collectAsStateWithLifecycle()
    val captchaPrompt by viewModel.activeCaptcha.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()

    var customBotInput by remember { mutableStateOf("") }
    var stepDelaySecs by remember { mutableStateOf("2") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = DividerColor, shape = RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "LEARNER SEQUENCE CHAT",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = CyberCyan,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Record standard bot reactions & sequences locally, then run cascade playbacks in parallel.",
                        fontSize = 10.sp,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customBotInput,
                            onValueChange = { customBotInput = it },
                            label = { Text("Bot Username (e.g. BotFather)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bot_username_input"),
                            enabled = !isRecording,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyberCyan,
                                unfocusedBorderColor = DividerColor
                            )
                        )
                        Button(
                            onClick = {
                                if (isRecording) {
                                    val phonesList = sessions.map { it.phoneNumber }
                                    viewModel.stopRecordingAndRunCascade(
                                        targetPhones = phonesList,
                                        batchSize = 2,
                                        delayMin = stepDelaySecs.toDoubleOrNull() ?: 2.0,
                                        delayMax = (stepDelaySecs.toDoubleOrNull() ?: 2.0) + 3.0
                                    )
                                } else {
                                    if (customBotInput.isNotBlank()) {
                                        viewModel.startRecording(customBotInput)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) ErrorRed else CyberOrange
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("record_toggle_button")
                        ) {
                            Text(
                                text = if (isRecording) "Stop & Cascade" else "Start Record",
                                fontWeight = FontWeight.Bold,
                                color = LightText,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Dynamic Interactive Chat Screen Simulator
        if (isRecording) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .border(width = 1.dp, color = DividerColor, shape = RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0D15)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "💬 Chat with @$botUsername [RECORDING]",
                                color = CyberGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(CyberOrange)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(Color(0x55141923), shape = RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(messages) { msg ->
                                    ChatBubble(text = msg.first, isUser = msg.second)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Interactive panel to inject and test decisions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InteractiveActionBtn("Click Start", modifier = Modifier.weight(1f)) {
                                viewModel.addActionToSequence("/start", "/start")
                                viewModel.botSimulateResponse("Welcome to the bot! Group validation check required.", withCaptcha = true)
                            }
                            InteractiveActionBtn("Join Ch.", modifier = Modifier.weight(1f)) {
                                viewModel.addActionToSequence("[JOIN_CHANNEL]:https://t.me/tg_channel", "[Join Channel]")
                            }
                            InteractiveActionBtn("Solve Captcha", modifier = Modifier.weight(1f)) {
                                viewModel.addActionToSequence("[CAPTCHA]", "[Auto-Solved Capthca]")
                                viewModel.botSimulateResponse("Check cleared! Account authorized.")
                            }
                        }
                    }
                }
            }
        }

        // Active manual captcha floating solver popup
        if (captchaPrompt != null) {
            item {
                CaptchaAlertCard(captcha = captchaPrompt!!) { solution ->
                    viewModel.submitCaptchaSolution(solution)
                }
            }
        }

        // Render standard sequence recorded list details
        if (recordedSequence.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DividerColor, RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = CyberSurface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "RECORDED CASCADE PATH SEQUENCE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = CyberCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        recordedSequence.forEachIndexed { index, step ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.List, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Step $index: $step", fontSize = 11.sp, color = LightText, fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
        
        item { Spacer(modifier = Modifier.height(40.dp)) }
    }
}

@Composable
fun ChatBubble(text: String, isUser: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 12.dp,
                        topEnd = 12.dp,
                        bottomStart = if (isUser) 12.dp else 0.dp,
                        bottomEnd = if (isUser) 0.dp else 12.dp
                    )
                )
                .background(if (isUser) CyberOrange.copy(alpha = 0.2f) else DividerColor)
                .padding(8.dp)
        ) {
            Text(text = text, color = LightText, fontSize = 11.sp)
        }
    }
}

@Composable
fun InteractiveActionBtn(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = DividerColor),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier.height(36.dp)
    ) {
        Text(text = label, fontSize = 9.sp, color = CyberCyan, maxLines = 1)
    }
}

@Composable
fun CaptchaAlertCard(captcha: ActiveCaptcha, onSolve: (String) -> Unit) {
    var inputText by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = CyberGold, shape = RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = CyberGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "REACTION CAPTCHA POPUP: [${captcha.phone}]",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = CyberGold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = captcha.promptText,
                fontSize = 11.sp,
                color = LightText
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (captcha.type == "BUTTON_SELECT") {
                // Button list selection capchta
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    captcha.options.forEach { option ->
                        Button(
                            onClick = { onSolve(option) },
                            colors = ButtonDefaults.buttonColors(containerColor = DividerColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = option, color = CyberCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                // Manual input response
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("Response") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = DividerColor
                        )
                    )
                    Button(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSolve(inputText)
                                inputText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(56.dp)
                    ) {
                        Text(text = "Solve", color = LightText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ================= DIALOG CAMPAIGN CONFIGURE SHEETS =================
@Composable
fun CampaignSetupDialog(
    type: String,
    sessions: List<TelegramSession>,
    onDismiss: () -> Unit,
    onSubmit: (String, JSONObject) -> Unit
) {
    var descText by remember { mutableStateOf("") }
    var destinationGroup by remember { mutableStateOf("") }
    var limitsCount by remember { mutableStateOf("2") }
    var delayRangeMin by remember { mutableStateOf("1") }
    var optionIdx by remember { mutableStateOf("0") }
    var subTypeState by remember { mutableStateOf("VOTE") } // "VOTE" or "REACT"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (type) {
                    "SENDER" -> "SETUP MASS DM CAMPAIGN"
                    "ADDER" -> "SETUP RECURSIVE GROUP ADDER"
                    "PROMOTE" -> "SETUP PROMOTION WORKERS"
                    "WARMER" -> "SETUP HUMAN SIMULATOR"
                    "SEEN" -> "SETUP SEEN/SHARE BOOSTS"
                    else -> "SETUP POLL VOTES / REACTIONS"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = LightText
            )
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    when (type) {
                        "SENDER" -> {
                            OutlinedTextField(
                                value = destinationGroup,
                                onValueChange = { destinationGroup = it },
                                label = { Text("Target Phone/Usernames (one per line)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("campaign_targets_input"),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                            OutlinedTextField(
                                value = descText,
                                onValueChange = { descText = it },
                                label = { Text("Message Text") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("campaign_msg_input"),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                        }
                        "ADDER" -> {
                            OutlinedTextField(
                                value = destinationGroup,
                                onValueChange = { destinationGroup = it },
                                label = { Text("Destination Group Link/ID") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                            OutlinedTextField(
                                value = descText,
                                onValueChange = { descText = it },
                                label = { Text("Members list (one per line)") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                        }
                        "PROMOTE" -> {
                            OutlinedTextField(
                                value = destinationGroup,
                                onValueChange = { destinationGroup = it },
                                label = { Text("Target Public Channel link") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                        }
                        "SEEN" -> {
                            OutlinedTextField(
                                value = destinationGroup,
                                onValueChange = { destinationGroup = it },
                                label = { Text("Target Post Link") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = subTypeState == "SHARE",
                                    onCheckedChange = { isChecked ->
                                        subTypeState = if (isChecked) "SHARE" else "SEEN"
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = CyberOrange)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "Forward Share mode enabled", fontSize = 12.sp, color = LightText)
                            }
                        }
                        "VOTE" -> {
                            OutlinedTextField(
                                value = destinationGroup,
                                onValueChange = { destinationGroup = it },
                                label = { Text("Poll Post Link / Target Post") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { subTypeState = "VOTE" },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (subTypeState == "VOTE") CyberCyan else DividerColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(text = "Rai (Vote)", color = if (subTypeState == "VOTE") CyberBg else LightText, fontSize = 10.sp)
                                }
                                Button(
                                    onClick = { subTypeState = "REACT" },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (subTypeState == "REACT") CyberOrange else DividerColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(text = "Reaction", color = LightText, fontSize = 10.sp)
                                }
                            }
                            if (subTypeState == "VOTE") {
                                OutlinedTextField(
                                    value = optionIdx,
                                    onValueChange = { optionIdx = it },
                                    label = { Text("Answer option index (0, 1, 2...)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                                )
                            } else {
                                OutlinedTextField(
                                    value = descText,
                                    onValueChange = { descText = it },
                                    label = { Text("Reaction Emoticon (e.g. 👍, ❤️, 🔥)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                                )
                            }
                        }
                        "WARMER" -> {
                            OutlinedTextField(
                                value = limitsCount,
                                onValueChange = { limitsCount = it },
                                label = { Text("Simulation duration (minutes)") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = limitsCount,
                            onValueChange = { limitsCount = it },
                            label = { Text("Batch Size") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                        )
                        OutlinedTextField(
                            value = delayRangeMin,
                            onValueChange = { delayRangeMin = it },
                            label = { Text("Delay (secs)") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyberCyan, unfocusedBorderColor = DividerColor)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val params = JSONObject().apply {
                        put("batchSize", limitsCount.toIntOrNull() ?: 2)
                        val dMin = delayRangeMin.toDoubleOrNull() ?: 2.0
                        put("delayMin", dMin)
                        put("delayMax", dMin + 3.0)
                        
                        when (type) {
                            "SENDER" -> {
                                put("targets", destinationGroup)
                                put("message", descText)
                            }
                            "ADDER" -> {
                                put("destination", destinationGroup)
                                put("members", descText)
                            }
                            "PROMOTE" -> {
                                put("link", destinationGroup)
                            }
                            "WARMER" -> {
                                put("durationMinutes", limitsCount.toIntOrNull() ?: 5)
                            }
                            "SEEN" -> {
                                put("postLink", destinationGroup)
                                put("isShare", subTypeState == "SHARE")
                            }
                            "VOTE" -> {
                                put("pollLink", destinationGroup)
                                put("subType", subTypeState)
                                put("optionIndex", optionIdx.toIntOrNull() ?: 0)
                                put("emoticon", descText.takeIf { it.isNotBlank() } ?: "👍")
                            }
                        }
                    }
                    onSubmit(type, params)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                modifier = Modifier.testTag("submit_campaign_setup_btn")
            ) {
                Text(text = "Sart Campaign", color = LightText)
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = DividerColor)
            ) {
                Text(text = "Cancel", color = LightText)
            }
        },
        containerColor = CyberSurface
    )
}
