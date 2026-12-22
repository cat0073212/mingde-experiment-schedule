package net.mdsy.schedule

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slaviboy.liquidglass.backdrop.liquidGlassBackdrop
import com.slaviboy.liquidglass.backdrop.rememberLiquidGlassBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val uiPrefs = remember { context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE) }
            var themeMode by remember { mutableStateOf(uiPrefs.getString("theme_mode", "system") ?: "system") }
            var fontScale by remember { mutableStateOf(uiPrefs.getFloat("font_scale", 1f)) }
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            var startupUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
            LaunchedEffect(Unit) {
                runCatching {
                    val info = withContext(Dispatchers.IO) { UpdateChecker.check() }
                    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                    val currentCode = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode
                    else @Suppress("DEPRECATION") packageInfo.versionCode.toLong()
                    if (info.versionCode > currentCode) startupUpdate = info
                }
            }
            AppTheme(darkTheme = darkTheme, fontScale = fontScale) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    AppRoot(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            uiPrefs.edit().putString("theme_mode", mode).apply()
                            themeMode = mode
                        },
                        fontScale = fontScale,
                        onFontScaleChange = { scale ->
                            uiPrefs.edit().putFloat("font_scale", scale).apply()
                            fontScale = scale
                        },
                    )
                    startupUpdate?.let { info ->
                        StartupUpdateDialog(info, onDismiss = { startupUpdate = null })
                    }
                }
            }
        }
    }
}

@Composable
fun AppRoot(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("auth", Context.MODE_PRIVATE) }
    var user by remember { mutableStateOf<User?>(null) }
    var restoring by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val saved = prefs.getString("token", null)
        if (!saved.isNullOrBlank()) {
            Api.token = saved
            try {
                user = withContext(Dispatchers.IO) { Api.me() }
            } catch (e: Exception) { /* 保持未登录 */ }
        }
        restoring = false
    }

    when {
        restoring -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Primary)
                Spacer(Modifier.height(16.dp))
                Text("正在进入排课系统…", fontSize = 14.sp, color = TextFaint)
            }
        }
        user == null -> LoginScreen(onSuccess = { token, u ->
            Api.token = token
            prefs.edit().putString("token", token).putString("user_name", u.name)
                .putString("user_employee_id", u.employeeId).putString("user_role", u.role)
                .putInt("user_can_schedule", u.canSchedule).apply()
            user = u
        })
        else -> MainScreen(
            user = user!!, themeMode = themeMode, onThemeModeChange = onThemeModeChange,
            fontScale = fontScale, onFontScaleChange = onFontScaleChange,
            onLogout = {
                Api.token = null
                prefs.edit().remove("token").remove("user_name").remove("user_employee_id")
                    .remove("user_role").remove("user_can_schedule").apply()
                user = null
            },
        )
    }
}

@Composable
fun MainScreen(
    user: User,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var courses by remember { mutableStateOf(listOf<Course>()) }
    var settings by remember { mutableStateOf(Settings()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Course?>(null) }
    var editing by remember { mutableStateOf<Course?>(null) }
    var creating by remember { mutableStateOf(false) }
    var prefill by remember { mutableStateOf<QuickCreatePrefill?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val noticePrefs = remember { context.getSharedPreferences("launch_notice", Context.MODE_PRIVATE) }
    var showLaunchNotice by remember { mutableStateOf(false) }
    var noticeSeconds by remember { mutableStateOf(5) }
    var noticeNoRemind by remember { mutableStateOf(false) }
    var noticeInitialized by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var adminOpen by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 无论是否授权都保留每日调度，授权后自动生效 */ }

    LaunchedEffect(user.employeeId, user.role, user.canSchedule) {
        context.getSharedPreferences("auth", Context.MODE_PRIVATE).edit()
            .putString("user_name", user.name)
            .putString("user_employee_id", user.employeeId)
            .putString("user_role", user.role)
            .putInt("user_can_schedule", user.canSchedule).apply()
        ReminderScheduler.scheduleDaily(context)
        if (ReminderScheduler.isEnabled(context) && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(settings.noticeText) {
        val notice = settings.noticeText.trim()
        if (notice.isNotBlank() && !noticeInitialized) {
            noticeInitialized = true
            if (noticePrefs.getString("dismissed_notice", null) != notice) {
                noticeSeconds = 5
                noticeNoRemind = false
                showLaunchNotice = true
            }
        }
    }
    LaunchedEffect(showLaunchNotice) {
        if (showLaunchNotice) {
            while (noticeSeconds > 0) {
                kotlinx.coroutines.delay(1000)
                noticeSeconds--
            }
        }
    }

    fun refresh() {
        scope.launch {
            try {
                loadError = null
                val (list, s) = withContext(Dispatchers.IO) {
                    Api.listCourses() to (runCatching { Api.getSettings() }.getOrNull() ?: Settings())
                }
                courses = list
                settings = s
            } catch (e: Exception) {
                loadError = e.message ?: "数据加载失败"
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val canSchedule = user.isAdmin || user.canSchedule == 1
    val formOpen = creating || editing != null

    fun canManage(c: Course) = user.isAdmin || (canSchedule && c.teacherName == user.name)

    fun openCreate(p: QuickCreatePrefill?) {
        if (!canSchedule) {
            scope.launch { snackbar.showSnackbar("您的排课权限已被管理员关闭，仅可查看课表") }
            return
        }
        if (p?.room == "406" && !user.isAdmin) {
            scope.launch { snackbar.showSnackbar("406机房仅管理员可排课") }
            return
        }
        prefill = p
        editing = null
        creating = true
    }

    if (showLaunchNotice) {
        LaunchNoticeDialog(
            text = settings.noticeText.trim(),
            remainingSeconds = noticeSeconds,
            noRemind = noticeNoRemind,
            onNoRemindChange = { noticeNoRemind = it },
            onConfirm = {
                if (noticeNoRemind) {
                    noticePrefs.edit().putString("dismissed_notice", settings.noticeText.trim()).apply()
                }
                showLaunchNotice = false
            },
        )
    }

    if (adminOpen && user.isAdmin) {
        androidx.activity.compose.BackHandler { adminOpen = false }
        AdminScreen(
            initialSettings = settings,
            onBack = { adminOpen = false },
            onChanged = { refresh() },
            onRestored = {
                adminOpen = false
                ReminderScheduler.cancel(context)
                onLogout()
            },
        )
        return
    }

    if (settingsOpen) {
        androidx.activity.compose.BackHandler { settingsOpen = false }
        SettingsScreen(
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            fontScale = fontScale,
            onFontScaleChange = onFontScaleChange,
            onBack = { settingsOpen = false },
            onLogout = {
                settingsOpen = false
                ReminderScheduler.cancel(context)
                onLogout()
            },
        )
        return
    }

    if (formOpen) {
        androidx.activity.compose.BackHandler {
            creating = false
            editing = null
        }
        CourseFormScreen(
            user = user, courses = courses, course = editing, prefill = prefill,
            onDone = { msg ->
                creating = false
                editing = null
                refresh()
                scope.launch { snackbar.showSnackbar(msg) }
            },
            onCancel = { creating = false; editing = null },
        )
        return
    }

    val glassBackdrop = rememberLiquidGlassBackdrop(Bg)
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Bg,
            snackbarHost = {
                SnackbarHost(snackbar, modifier = Modifier.padding(bottom = 88.dp))
            },
            topBar = {
                Surface(color = SurfaceColor, shadowElevation = 1.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Surface(shape = RoundedCornerShape(10.dp)) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(R.mipmap.ic_launcher),
                                contentDescription = "实践教学中心图标",
                                modifier = Modifier.size(34.dp),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (tab) {
                                    0 -> settings.siteTitle
                                    2 -> "AI 排课助手"
                                    else -> if (user.isAdmin) "全部课程" else "我的课程"
                                },
                                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                when (tab) {
                                    0 -> settings.subtitle
                                    2 -> "文字或语音描述需求 · 保存前需确认"
                                    else -> "${user.name} · ${user.employeeId}"
                                },
                                fontSize = 11.sp, color = TextFaint,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (tab == 0) {
                            OutlinedButton(onClick = { refresh() }, contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.height(34.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "刷新课表", tint = TextSub, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("刷新", fontSize = 12.sp, color = TextSub)
                            }
                        } else {
                            IconButton(onClick = { settingsOpen = true }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Settings, contentDescription = "设置", tint = TextMain, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .liquidGlassBackdrop(glassBackdrop)
            ) {
                loadError?.let { msg ->
                    Surface(color = Color(0xFFFEF2F2), modifier = Modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                            Text(msg, fontSize = 13.sp, color = ExamRed, modifier = Modifier.weight(1f))
                            TextButton(onClick = { refresh() }) { Text("重试", color = ExamRed) }
                        }
                    }
                }
                when (tab) {
                    0 -> ScheduleScreen(
                        courses = courses, settings = settings, teacherName = user.name, loading = loading,
                        canSchedule = canSchedule, isAdmin = user.isAdmin, showAllTeachers = user.showAllTeacherCourses,
                        onSelect = { selected = it },
                        onQuickCreate = { openCreate(it) },
                    )
                    2 -> AiAssistantScreen(
                        canSchedule = canSchedule,
                        onCoursesChanged = { refresh() },
                        onError = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
                    )
                    else -> MyCoursesScreen(
                        user = user, courses = courses, loading = loading,
                        onSelect = { selected = it },
                        onEdit = { editing = it },
                        onAdmin = { adminOpen = true },
                    )
                }
            }
        }
        LiquidGlassBottomBar(
            backdrop = glassBackdrop,
            selectedTab = tab,
            canSchedule = canSchedule,
            onScheduleClick = { tab = 0 },
            onCreateClick = { openCreate(null) },
            onAiClick = { tab = 2 },
            onProfileClick = { tab = 1 },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    androidx.activity.compose.BackHandler(enabled = tab != 0) { tab = 0 }

    selected?.let { c ->
        CourseDetailSheet(
            course = c, canManage = canManage(c),
            onDismiss = { selected = null },
            onEdit = {
                selected = null
                editing = mergeCoursesForDisplay(courses).firstOrNull { merged ->
                    merged.records.any { it.id == c.id }
                }?.display ?: c
            },
            onDeleted = {
                selected = null
                refresh()
                scope.launch { snackbar.showSnackbar("课程已删除") }
            },
            onError = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
        )
    }
}

@Composable
fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = Primary,
    selectedTextColor = Primary,
    unselectedIconColor = TextFaint,
    unselectedTextColor = TextFaint,
    indicatorColor = Color.Transparent,
)

@Composable
fun LaunchNoticeDialog(
    text: String,
    remainingSeconds: Int,
    noRemind: Boolean,
    onNoRemindChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { /* 必须等待倒计时并点击按钮 */ },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White,
        title = {
            Text("排课须知", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextMain)
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(text, fontSize = 14.sp, lineHeight = 22.sp, color = TextMain)
            }
        },
        confirmButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Checkbox(checked = noRemind, onCheckedChange = onNoRemindChange)
                    Text("不再提醒", fontSize = 12.sp, color = TextSub)
                }
                TextButton(onClick = onConfirm, enabled = remainingSeconds == 0) {
                    Text(
                        if (remainingSeconds > 0) "我知道了（${remainingSeconds}秒）" else "我知道了",
                        fontSize = 13.sp,
                    )
                }
            }
        },
    )
}
