package net.mdsy.schedule

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    onBack: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE) }
    var notificationsEnabled by remember { mutableStateOf(ReminderScheduler.isEnabled(context)) }
    var showAbout by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showFontSize by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    if (showHelp) {
        HelpScreen(onBack = { showHelp = false })
        return
    }

    if (showAbout) {
        AboutScreen(onBack = { showAbout = false })
        return
    }

    if (showFontSize) {
        FontSizeScreen(
            fontScale = fontScale,
            onFontScaleChange = onFontScaleChange,
            onBack = { showFontSize = false },
        )
        return
    }

    Column(Modifier.fillMaxSize()) {
        SettingsTopBar("设置", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        SettingsGroup("通知") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = Primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("课程提醒", color = TextMain, fontSize = 15.sp)
                    Text("08:00 当天课程，18:30 次日课程", color = TextFaint, fontSize = 11.sp)
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = { enabled ->
                        notificationsEnabled = enabled
                        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
                        if (enabled) {
                            ReminderScheduler.scheduleDaily(context)
                            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            ReminderScheduler.cancel(context)
                        }
                    },
                )
            }
            TextButton(onClick = {
                val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(intent)
            }, contentPadding = PaddingValues(0.dp)) {
                Text("系统通知权限设置", color = Primary, fontSize = 12.sp)
            }
        }

        SettingsGroup("外观") {
            listOf(
                "dark" to "深色模式",
                "light" to "浅色模式",
                "system" to "跟随系统",
            ).forEach { (mode, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onThemeModeChange(mode) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = themeMode == mode, onClick = { onThemeModeChange(mode) })
                    Text(label, color = TextMain, fontSize = 15.sp)
                }
            }
        }

        SettingsGroup("字体大小") {
            val fontLevels = remember { listOf(0.85f, 0.925f, 1f, 1.1f, 1.2f) }
            val fontTitles = remember { listOf("较小", "偏小", "标准", "偏大", "特大") }
            val current = fontLevels.indices.minByOrNull { kotlin.math.abs(fontLevels[it] - fontScale) } ?: 2
            Row(
                Modifier.fillMaxWidth().clickable { showFontSize = true }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("A", color = Primary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(12.dp))
                Text("字体大小", color = TextMain, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(fontTitles[current], color = TextFaint, fontSize = 12.sp)
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextFaint)
            }
        }

        SettingsGroup("支持") {
            SettingsRow(
                Icons.Default.Info, "帮助与反馈", "三类身份教程、常见问题搜索与微信反馈",
                onClick = { showHelp = true },
            )
            val info = remember {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            SettingsRow(
                Icons.Default.Settings, "关于", "明德实验排课 v${info.versionName}",
                onClick = { showAbout = true },
            )
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 13.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExamRed),
        ) {
            Text("退出登录", fontWeight = FontWeight.SemiBold)
        }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FontSizeScreen(
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    onBack: () -> Unit,
) {
    val levels = remember { listOf(0.85f, 0.925f, 1f, 1.1f, 1.2f) }
    val titles = remember { listOf("较小", "偏小", "标准", "偏大", "特大") }
    val initial = levels.indices.minByOrNull { kotlin.math.abs(levels[it] - fontScale) } ?: 2
    var position by remember { mutableStateOf(initial.toFloat()) }
    androidx.activity.compose.BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize()) {
        SettingsTopBar("设置字体大小", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "预览字体大小", color = PrimaryDark, fontSize = 17.sp,
                modifier = Modifier.fillMaxWidth().background(Primary.copy(alpha = 0.10f), RoundedCornerShape(12.dp)).padding(16.dp),
            )
            Text(
                "拖动下面的滑块，可设置字体大小", color = TextMain, fontSize = 17.sp,
                modifier = Modifier.fillMaxWidth().background(SurfaceColor, RoundedCornerShape(12.dp)).padding(16.dp),
            )
            Text(
                "设置后，课表、长课程名称、排课和管理页面中的文字会同步变化。",
                color = TextSub, fontSize = 15.sp, lineHeight = 23.sp,
                modifier = Modifier.fillMaxWidth().background(SurfaceColor, RoundedCornerShape(12.dp)).padding(16.dp),
            )
        }
        Surface(color = SurfaceColor, shadowElevation = 2.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("A", color = TextMain, fontSize = 15.sp)
                    Text(
                        titles[position.toInt()], color = TextSub, fontSize = 13.sp,
                        modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Text("A", color = TextMain, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                }
                Slider(
                    value = position,
                    onValueChange = {
                        position = it
                        onFontScaleChange(levels[it.toInt()])
                    },
                    valueRange = 0f..4f,
                    steps = 3,
                )
                Row(Modifier.fillMaxWidth()) {
                    titles.forEachIndexed { index, title ->
                        Text(
                            title, color = if (index == position.toInt()) Primary else TextFaint,
                            fontSize = 10.sp, modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packageInfo = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val versionCode = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode
    else @Suppress("DEPRECATION") packageInfo.versionCode.toLong()
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("点击检查更新获取最新版本") }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    fun checkUpdate() {
        scope.launch {
            checking = true
            status = "正在通过大陆加速线路检查更新…"
            try {
                val result = withContext(Dispatchers.IO) { UpdateChecker.check() }
                update = result
                status = if (result.versionCode > versionCode) {
                    "发现新版本 v${result.versionName}"
                } else {
                    "当前已是最新版本"
                }
            } catch (e: Exception) {
                update = null
                status = "暂时无法连接更新服务器，请稍后重试或打开发布页"
            } finally {
                checking = false
            }
        }
    }

    fun openUrl(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    Column(Modifier.fillMaxSize()) {
        SettingsTopBar("关于", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            Surface(shape = RoundedCornerShape(20.dp), shadowElevation = 4.dp) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher), contentDescription = "应用图标",
                    modifier = Modifier.size(88.dp), contentScale = ContentScale.Crop,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("明德实验排课", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Text("明德书院实践教学中心", fontSize = 13.sp, color = TextFaint)
            Spacer(Modifier.height(20.dp))
            SettingsGroup("版本信息") {
                InfoRow("版本名称", "v${packageInfo.versionName}")
                InfoRow("版本号", versionCode.toString())
                InfoRow("应用包名", context.packageName)
                InfoRow("更新渠道", "GitHub 公有仓库 · 大陆加速下载")
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { checkUpdate() }, enabled = !checking,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            ) {
                if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (checking) "正在检查" else "检查更新")
            }
            Spacer(Modifier.height(10.dp))
            Text(status, color = TextSub, fontSize = 13.sp)
            update?.let { info ->
                if (info.versionCode > versionCode) {
                    Spacer(Modifier.height(12.dp))
                    Text(info.notes, color = TextMain, fontSize = 13.sp, lineHeight = 20.sp)
                    info.apkUrls.forEachIndexed { index, url ->
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { openUrl(url) }, modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(updateSourceLabel(url) + if (index == 0) "（推荐）" else "")
                        }
                    }
                    Text("若下载缓慢或中断，请换用另一条线路。", color = TextFaint, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                    if (info.sha256.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("APK SHA-256\n${info.sha256}", color = TextFaint, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { openUrl(UpdateChecker.releasePageUrl) }) {
                Text("打开 GitHub 发布页", color = Primary)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Surface(color = SurfaceColor, shadowElevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = TextMain)
            }
            Text(title, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = SurfaceColor, shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderGray),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(title, color = Primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 15.sp)
            Text(subtitle, color = TextFaint, fontSize = 11.sp)
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextFaint)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, color = TextFaint, fontSize = 12.sp, modifier = Modifier.width(76.dp))
        Text(value, color = TextMain, fontSize = 12.sp)
    }
}
