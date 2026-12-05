package net.mdsy.schedule

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

@Composable
fun AdminScreen(
    initialSettings: Settings,
    onBack: () -> Unit,
    onChanged: () -> Unit,
    onRestored: () -> Unit,
) {
    var section by remember { mutableStateOf(0) }
    val tabs = listOf("系统设置", "用户管理", "禁排管理", "课程汇总", "备份恢复")
    Column(Modifier.fillMaxSize()) {
        Surface(color = SurfaceColor, shadowElevation = 1.dp) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = TextMain)
                }
                Text("管理员中心", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            items(tabs.size) { index ->
                AppChip(
                    label = tabs[index], active = section == index,
                    onClick = { section = index }, height = 36,
                    modifier = Modifier.width(if (tabs[index].length == 4) 88.dp else 76.dp),
                )
            }
        }
        when (section) {
            0 -> AdminSettingsPanel(initialSettings, onChanged)
            1 -> AdminUsersPanel()
            2 -> AdminBlockedPanel(onChanged)
            3 -> AdminSummaryPanel()
            else -> AdminBackupPanel(onChanged, onRestored)
        }
    }
}

@Composable
private fun AdminSettingsPanel(initial: Settings, onChanged: () -> Unit) {
    var title by remember { mutableStateOf(initial.siteTitle) }
    var subtitle by remember { mutableStateOf(initial.subtitle) }
    var notice by remember { mutableStateOf(initial.noticeText) }
    var firstWeek by remember { mutableStateOf(initial.firstWeekDate) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        AdminCard("界面信息") {
            AdminTextField("系统标题", title, { title = it })
            AdminTextField("副标题", subtitle, { subtitle = it })
            Text("排课须知（所有用户可见）", color = TextSub, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = notice, onValueChange = { notice = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp),
                colors = fieldColors(), shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(12.dp))
            AdminTextField("第一周周一日期（YYYY-MM-DD）", firstWeek, { firstWeek = it })
            AdminMessage(message, error)
            Button(
                onClick = {
                    if (title.isBlank()) { error = "系统标题不能为空"; return@Button }
                    if (firstWeek.isNotBlank() && runCatching { LocalDate.parse(firstWeek) }.isFailure) {
                        error = "第一周日期格式应为 YYYY-MM-DD"; return@Button
                    }
                    scope.launch {
                        busy = true; error = null; message = null
                        try {
                            withContext(Dispatchers.IO) {
                                Api.updateSettings(Settings(title.trim(), subtitle.trim(), notice, firstWeek.trim()))
                            }
                            message = "设置已保存并同步到所有终端"
                            onChanged()
                        } catch (e: Exception) { error = e.message ?: "保存失败" }
                        busy = false
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "保存中…" else "保存设置") }
        }
    }
}

@Composable
private fun AdminTextField(label: String, value: String, onChange: (String) -> Unit) {
    Text(label, color = TextSub, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(),
        singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp),
    )
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun AdminUsersPanel() {
    var users by remember { mutableStateOf(listOf<AdminUser>()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var editor by remember { mutableStateOf<AdminUser?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<AdminUser?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true
            try { users = withContext(Dispatchers.IO) { Api.listUsers() }; error = null }
            catch (e: Exception) { error = e.message }
            loading = false
        }
    }
    LaunchedEffect(Unit) { load() }

    fun saveUser(id: Long?, name: String, employeeId: String, phone: String, password: String) {
        scope.launch {
            busy = true; error = null
            try {
                withContext(Dispatchers.IO) {
                    if (id == null) Api.createUser(name, employeeId, phone, password)
                    else Api.updateUser(id, name, employeeId, phone, password)
                }
                editor = null; adding = false
                message = if (id == null) "用户创建成功" else "用户信息已更新"
                load()
            } catch (e: Exception) { error = e.message }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            Text("共 ${users.size} 个账号", color = TextSub, modifier = Modifier.weight(1f))
            IconButton(onClick = { load() }) { Icon(Icons.Default.Refresh, "刷新", tint = Primary) }
            Button(onClick = { adding = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp)); Text("添加用户")
            }
        }
        AdminMessage(message, error)
        if (loading) LoadingHint("正在加载用户…") else LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            items(users, key = { it.id }) { user ->
                Surface(color = SurfaceColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderGray)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(user.name + if (user.role == "admin") "（管理员）" else "", color = TextMain, fontWeight = FontWeight.SemiBold)
                                Text("${user.employeeId} · ${user.phone.ifBlank { "未填手机号" }}", color = TextFaint, fontSize = 12.sp)
                            }
                            IconButton(onClick = { editor = user }) { Icon(Icons.Default.Edit, "编辑用户", tint = Primary) }
                            if (user.role != "admin") IconButton(onClick = { deleting = user }) {
                                Icon(Icons.Default.Delete, "删除用户", tint = ExamRed)
                            }
                        }
                        if (user.role != "admin") Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("允许手机及电脑端排课", color = TextSub, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = user.canSchedule == 1, enabled = !busy,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        busy = true; error = null
                                        try {
                                            withContext(Dispatchers.IO) { Api.setSchedulePermission(user.id, enabled) }
                                            message = if (enabled) "已开启 ${user.name} 的排课权限" else "已关闭 ${user.name} 的排课权限"
                                            load()
                                        } catch (e: Exception) { error = e.message }
                                        busy = false
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (adding || editor != null) UserEditorDialog(editor, busy, onDismiss = { adding = false; editor = null }, onSave = ::saveUser)
    deleting?.let { user ->
        AlertDialog(
            onDismissRequest = { deleting = null }, containerColor = SurfaceColor,
            title = { Text("删除用户") },
            text = { Text("确定删除“${user.name}（${user.employeeId}）”吗？此操作不可撤销，已有课程不会被自动删除。") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        busy = true
                        try {
                            withContext(Dispatchers.IO) { Api.deleteUser(user.id) }
                            deleting = null; message = "用户已删除"; load()
                        } catch (e: Exception) { error = e.message; deleting = null }
                        busy = false
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = ExamRed)) { Text("确认删除") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun UserEditorDialog(
    user: AdminUser?, busy: Boolean, onDismiss: () -> Unit,
    onSave: (Long?, String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(user?.name ?: "") }
    var employeeId by remember { mutableStateOf(user?.employeeId ?: "") }
    var phone by remember { mutableStateOf(user?.phone ?: "") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SurfaceColor,
        title = { Text(if (user == null) "添加用户" else "编辑 ${user.name}") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                AdminTextField("姓名", name, { name = it })
                AdminTextField("工号（数字）", employeeId, { employeeId = it.filter(Char::isDigit) })
                AdminTextField("手机号（11位）", phone, { phone = it.filter(Char::isDigit).take(11) })
                Text(if (user == null) "密码（至少4位）" else "重置密码（留空则不修改）", color = TextSub, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(), singleLine = true,
                    colors = fieldColors(), shape = RoundedCornerShape(12.dp),
                )
                error?.let { Text(it, color = ExamRed, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            Button(enabled = !busy, onClick = {
                error = when {
                    name.isBlank() -> "请输入姓名"
                    employeeId.isBlank() -> "请输入工号"
                    !phone.matches(Regex("\\d{11}")) -> "手机号必须为11位数字"
                    (user == null || password.isNotBlank()) && password.length < 4 -> "密码至少4位"
                    else -> null
                }
                if (error == null) onSave(user?.id, name.trim(), employeeId.trim(), phone.trim(), password)
            }) { Text(if (busy) "保存中…" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun AdminBlockedPanel(onChanged: () -> Unit) {
    var rules by remember { mutableStateOf(listOf<BlockedRule>()) }
    var rooms by remember { mutableStateOf(setOf<String>()) }
    var weekdays by remember { mutableStateOf(setOf<String>()) }
    var periods by remember { mutableStateOf(setOf<String>()) }
    var weeks by remember { mutableStateOf(setOf<String>()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true
            try { rules = withContext(Dispatchers.IO) { Api.listBlocked() }; error = null }
            catch (e: Exception) { error = e.message }
            loading = false
        }
    }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        AdminCard("添加禁止排课条件") {
            Text("所选组合将禁止教师排课；管理员仍可排课。机房、星期、节次和周次均可多选。", color = TextSub, fontSize = 12.sp, lineHeight = 18.sp)
            BlockSelector("机房", Const.ALL_ROOMS, rooms) { rooms = it }
            BlockSelector("星期", Const.WEEKDAYS, weekdays, Const.WEEKDAY_SHORT) { weekdays = it }
            BlockSelector("节次", Const.PERIODS, periods, Const.PERIOD_SHORT) { periods = it }
            BlockSelector("周次", Const.WEEK_OPTIONS, weeks) { weeks = it }
            AdminMessage(message, error)
            Button(
                onClick = {
                    if (rooms.isEmpty() || weekdays.isEmpty() || periods.isEmpty() || weeks.isEmpty()) {
                        error = "机房、星期、节次和周次均需至少选择一项"; return@Button
                    }
                    scope.launch {
                        busy = true; error = null
                        try {
                            val count = withContext(Dispatchers.IO) {
                                Api.createBlocked(rooms.toList(), weekdays.toList(), periods.toList(), Const.sortWeeks(weeks.toList()))
                            }
                            message = "已添加 $count 条禁排规则"
                            rooms = emptySet(); weekdays = emptySet(); periods = emptySet(); weeks = emptySet()
                            load(); onChanged()
                        } catch (e: Exception) { error = e.message }
                        busy = false
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ExamRed),
            ) { Text(if (busy) "处理中…" else "添加禁排规则") }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("已设置 ${rules.size} 条", color = TextMain, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { load() }) { Text("刷新") }
            if (rules.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("清空全部", color = ExamRed) }
        }
        if (loading) LoadingHint() else rules.forEach { rule ->
            Surface(
                color = ExamRed.copy(alpha = 0.05f), shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ExamRed.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${rule.room} · ${rule.weekday} · ${Const.PERIOD_SHORT[rule.period]}", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(Const.sortWeeks(rule.weekLabels).joinToString("、"), color = TextSub, fontSize = 11.sp)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            busy = true
                            try { withContext(Dispatchers.IO) { Api.deleteBlocked(rule.id) }; message = "禁排规则已删除"; load(); onChanged() }
                            catch (e: Exception) { error = e.message }
                            busy = false
                        }
                    }, enabled = !busy) { Icon(Icons.Default.Delete, "删除禁排规则", tint = ExamRed) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, containerColor = SurfaceColor,
        title = { Text("清空全部禁排规则") }, text = { Text("确定删除全部 ${rules.size} 条禁排规则吗？") },
        confirmButton = { Button(onClick = {
            scope.launch {
                busy = true
                try { withContext(Dispatchers.IO) { Api.clearBlocked() }; confirmClear = false; message = "已清空禁排规则"; load(); onChanged() }
                catch (e: Exception) { error = e.message; confirmClear = false }
                busy = false
            }
        }, colors = ButtonDefaults.buttonColors(containerColor = ExamRed)) { Text("确认清空") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
    )
}

@Composable
private fun BlockSelector(
    title: String, options: List<String>, selected: Set<String>,
    labels: Map<String, String> = emptyMap(), onChange: (Set<String>) -> Unit,
) {
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$title（已选${selected.size}项）", color = TextSub, fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = { onChange(options.toSet()) }, contentPadding = PaddingValues(0.dp)) { Text("全选", fontSize = 12.sp) }
        TextButton(onClick = { onChange(emptySet()) }, contentPadding = PaddingValues(0.dp)) { Text("清空", fontSize = 12.sp) }
    }
    ChipGrid(
        items = options.map { it to (labels[it] ?: it) }, columns = 4,
        isActive = { it in selected },
        onClick = { value -> onChange(if (value in selected) selected - value else selected + value) },
        height = 36,
    )
}

@Composable
private fun AdminSummaryPanel() {
    var rows by remember { mutableStateOf(listOf<SummaryItem>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try { rows = withContext(Dispatchers.IO) { Api.listSummary() } }
        catch (e: Exception) { error = e.message }
        loading = false
    }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("按教师与课程汇总 · 共 ${rows.size} 个课头组合", color = TextSub, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
        AdminMessage(null, error)
        if (loading) LoadingHint() else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(rows) { row ->
                Surface(color = SurfaceColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderGray)) {
                    Column(Modifier.padding(13.dp)) {
                        Text(row.courseName, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("${row.teacherName} · ${row.classInfo}", color = Primary, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        Text("周次：${row.weekRange}", color = TextSub, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                        Text("课头 ${row.headCount} · 人数 ${row.studentCount} · 学时 ${row.hours} · 人时 ${row.personHours}", color = TextMain, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        if (row.phone.isNotBlank()) Text("联系电话：${row.phone}", color = TextFaint, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminBackupPanel(onChanged: () -> Unit, onRestored: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var exportText by remember { mutableStateOf<String?>(null) }
    var backup by remember { mutableStateOf<JSONObject?>(null) }
    var confirmed by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val text = exportText
        if (uri != null && text != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } }
                .onSuccess { message = "完整备份已保存" }.onFailure { error = "备份文件保存失败" }
        }
        exportText = null
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = null
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.also {
                        if (it.size > 50 * 1024 * 1024) throw Exception("备份文件超过 50MB")
                    }?.toString(Charsets.UTF_8) ?: throw Exception("无法读取备份文件")
                }
                val parsed = JSONObject(text)
                if (!parsed.has("format") || !parsed.has("data")) throw Exception("不是本系统的完整备份文件")
                backup = parsed; confirmed = false
            } catch (e: Exception) { error = e.message ?: "备份文件格式不正确"; backup = null }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        if (restored) {
            AdminCard("恢复完成") {
                Text("课表、用户、设置和禁排规则已替换。请重新登录，以最新权限继续使用。", color = TextMain)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRestored, modifier = Modifier.fillMaxWidth()) { Text("重新登录") }
            }
            return
        }
        Surface(color = ColorWarningBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp)) {
                Icon(Icons.Default.Warning, null, tint = ColorWarning)
                Spacer(Modifier.width(8.dp))
                Text("备份包含用户资料及密码哈希，请妥善保管，不要上传到公开群组或不可信平台。", color = TextMain, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        AdminCard("导出完整备份") {
            Text("包含用户、课程、周次、界面设置及禁排规则。", color = TextSub, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                scope.launch {
                    busy = true; error = null
                    try {
                        val data = withContext(Dispatchers.IO) { Api.downloadBackup() }
                        exportText = data.toString(2)
                        exportLauncher.launch("明德实验排课完整备份.json")
                    } catch (e: Exception) { error = e.message }
                    busy = false
                }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "处理中…" else "导出并保存备份") }
        }
        Spacer(Modifier.height(12.dp))
        AdminCard("从备份恢复") {
            OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("选择完整备份 JSON 文件")
            }
            backup?.let { data ->
                val content = data.optJSONObject("data")
                if (content != null) {
                    Text("备份内容：用户 ${content.optJSONArray("users")?.length() ?: 0}，课程 ${content.optJSONArray("courses")?.length() ?: 0}，设置 ${content.optJSONArray("settings")?.length() ?: 0}，禁排规则 ${content.optJSONArray("blockedSlots")?.length() ?: 0}", color = TextMain, fontSize = 12.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { confirmed = !confirmed }) {
                        Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                        Text("我确认覆盖当前系统中的全部对应数据", color = ExamRed, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true; error = null
                                try { withContext(Dispatchers.IO) { Api.restoreBackup(data) }; restored = true }
                                catch (e: Exception) { error = e.message }
                                busy = false
                            }
                        }, enabled = confirmed && !busy, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ExamRed),
                    ) { Text(if (busy) "正在恢复，请勿关闭…" else "确认覆盖并恢复") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        AdminCard("危险操作") {
            Text("清空全部课程只删除课程及课程周次，不删除用户、设置和禁排规则。", color = TextSub, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) { Text("清空全部课程", color = ExamRed) }
        }
        AdminMessage(message, error)
        Spacer(Modifier.height(24.dp))
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, containerColor = SurfaceColor,
        title = { Text("确认清空全部课程？") },
        text = { Text("此操作不可撤销，将删除所有教师的全部课程。建议先导出完整备份。") },
        confirmButton = { Button(onClick = {
            scope.launch {
                busy = true
                try { withContext(Dispatchers.IO) { Api.clearAllCourses() }; confirmClear = false; message = "全部课程已清空"; onChanged() }
                catch (e: Exception) { error = e.message; confirmClear = false }
                busy = false
            }
        }, colors = ButtonDefaults.buttonColors(containerColor = ExamRed)) { Text("确认清空") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
    )
}

private val ColorWarning = androidx.compose.ui.graphics.Color(0xFFD97706)
private val ColorWarningBg = androidx.compose.ui.graphics.Color(0xFFFFFBEB)

@Composable
private fun AdminCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = SurfaceColor, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, BorderGray)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(title, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun AdminMessage(message: String?, error: String?) {
    message?.let { Text(it, color = Primary, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp)) }
    error?.let { Text(it, color = ExamRed, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 6.dp)) }
}
