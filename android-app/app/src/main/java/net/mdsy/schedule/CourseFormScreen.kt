package net.mdsy.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun CourseFormScreen(
    user: User,
    courses: List<Course>,
    course: Course?, // 非空 = 编辑模式
    prefill: QuickCreatePrefill?,
    onDone: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val isEdit = course != null
    val isAdmin = user.isAdmin
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    var courseName by remember { mutableStateOf(course?.courseName ?: "") }
    var teacherName by remember { mutableStateOf(course?.teacherName ?: user.name) }
    var classInfo by remember { mutableStateOf(course?.classInfo ?: "") }
    var studentCount by remember { mutableStateOf(course?.studentCount?.takeIf { it > 0 }?.toString() ?: "") }
    var rooms by remember {
        mutableStateOf(
            course?.room?.split("、")?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct().orEmpty()
                .ifEmpty { listOfNotNull(prefill?.room) }
        )
    }
    var weekdays by remember { mutableStateOf(listOfNotNull(course?.weekday ?: prefill?.weekday)) }
    var periods by remember { mutableStateOf(listOfNotNull(course?.period ?: prefill?.period)) }
    var weeks by remember { mutableStateOf(course?.weekLabels ?: listOfNotNull(prefill?.weekLabel)) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var conflicts by remember { mutableStateOf(listOf<ConflictItem>()) }
    var formError by remember { mutableStateOf<String?>(null) }
    var rejectedConflictRooms by remember { mutableStateOf(setOf<String>()) }
    var submitting by remember { mutableStateOf(false) }

    val availableRooms = Const.ALL_ROOMS.filter { isAdmin || it != "406" }
    val editingRecords = remember(course, courses) {
        course?.let { current ->
            mergeCoursesForDisplay(courses).firstOrNull { merged ->
                merged.records.any { it.id == current.id }
            }?.records ?: listOf(current)
        } ?: emptyList()
    }
    val editingIds = editingRecords.map { it.id }.toSet()

    // 实时冲突检测：已选时间 + 周次组合下哪些机房被占用（排除整组原记录）
    val courseConflictRooms = if (weekdays.isEmpty() || periods.isEmpty() || weeks.isEmpty()) {
        emptySet()
    } else {
        availableRooms.filter { r ->
            weekdays.any { wd -> periods.any { p -> weeks.any { w ->
                courses.any { c -> c.id !in editingIds && c.room == r && c.weekday == wd && c.period == p && w in c.weekLabels }
            } } }
        }.toSet()
    }
    val conflictRooms = courseConflictRooms + rejectedConflictRooms

    // 改变时间后清除上一次服务器冲突；已选机房一旦冲突便自动取消。
    LaunchedEffect(weekdays, periods, weeks) {
        rejectedConflictRooms = emptySet()
        conflicts = emptyList()
        formError = null
    }
    LaunchedEffect(conflictRooms) {
        if (rooms.any { it in conflictRooms }) {
            rooms = rooms.filterNot { it in conflictRooms }
        }
    }

    fun toggle(list: List<String>, v: String, single: Boolean): List<String> =
        if (single) listOf(v) else if (v in list) list - v else list + v

    fun validate(): Boolean {
        val next = mutableMapOf<String, String>()
        if (courseName.isBlank()) next["courseName"] = "请填写课程名称"
        if (teacherName.isBlank()) next["teacherName"] = "请填写教师姓名"
        if (classInfo.isBlank()) next["classInfo"] = "请填写班级信息"
        if ((studentCount.toIntOrNull() ?: 0) <= 0) next["studentCount"] = "请填写大于0的授课人数"
        if (rooms.isEmpty()) next["rooms"] = "请至少选择一个机房"
        if (weekdays.isEmpty()) next["weekdays"] = "请至少选择一个星期"
        if (periods.isEmpty()) next["periods"] = "请至少选择一个节次"
        if (weeks.isEmpty()) next["weeks"] = "请至少选择一个周次"
        errors = next
        return next.isEmpty()
    }

    Column(Modifier.fillMaxSize()) {
        // 顶部导航
        Surface(color = Bg.copy(alpha = 0.95f), shadowElevation = 1.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = TextSub)
                }
                Text(if (isEdit) "调整课程" else "手机排课", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            }
        }

        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(16.dp))

            // 所有提交错误都直接显示在表单顶部，避免保存后看不到提示。
            formError?.let { message ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = ExamRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(message, fontSize = 13.sp, color = ExamRed, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // 冲突提示
            if (conflicts.isNotEmpty()) {
                val hasForbiddenTime = conflicts.any {
                    "禁止排课" in it.existingCourse || "禁止排课" in it.existingTeacher
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ExamRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (hasForbiddenTime) "管理员禁止所选时段排课，请重新选择机房或时间"
                                else "排课冲突（${conflicts.size}处），请调整时间或机房",
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ExamRed,
                                lineHeight = 18.sp, modifier = Modifier.weight(1f),
                            )
                        }
                        conflicts.forEach { c ->
                            Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp)) {
                                Text(
                                    "${c.room} ${c.weekday} ${Const.PERIOD_SHORT[c.period]} ${c.weekLabel}",
                                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB91C1C),
                                )
                                Text(
                                    "已被 ${c.existingTeacher} 的《${c.existingCourse}》（${c.existingClass}）占用",
                                    fontSize = 12.sp, color = Color(0xFFB91C1C), lineHeight = 17.sp,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // 课程信息
            SectionTitle("课程信息")
            FormField("课程名称", errors["courseName"], true) {
                OutlinedTextField(
                    value = courseName, onValueChange = { courseName = it },
                    modifier = Modifier.fillMaxWidth(), placeholder = { Text("如：Python编程与实践", fontSize = 14.sp) },
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors(),
                    isError = errors.containsKey("courseName"),
                )
                if (!isAdmin && courseName.contains("考试")) {
                    Text("考试课程不受禁止排课时间限制，机房占用冲突仍会校验", fontSize = 11.sp, color = Color(0xFFD97706), modifier = Modifier.padding(top = 4.dp))
                }
            }
            FormField("教师姓名", errors["teacherName"], true) {
                OutlinedTextField(
                    value = teacherName, onValueChange = { if (isAdmin) teacherName = it },
                    modifier = Modifier.fillMaxWidth(), enabled = isAdmin,
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors(),
                )
                if (!isAdmin) Text("只能为自己排课", fontSize = 11.sp, color = TextFaint, modifier = Modifier.padding(top = 4.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    FormField("班级信息", errors["classInfo"], true) {
                        OutlinedTextField(
                            value = classInfo, onValueChange = { classInfo = it },
                            modifier = Modifier.fillMaxWidth(), placeholder = { Text("如：计科2501", fontSize = 14.sp) },
                            singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors(),
                            isError = errors.containsKey("classInfo"),
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    FormField("授课人数", errors["studentCount"], true) {
                        OutlinedTextField(
                            value = studentCount, onValueChange = { studentCount = it.filter { ch -> ch.isDigit() } },
                            modifier = Modifier.fillMaxWidth(), placeholder = { Text("如：60", fontSize = 14.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors(),
                            isError = errors.containsKey("studentCount"),
                        )
                    }
                }
            }

            // 星期
            SectionTitle("星期" + if (isEdit) "（单选）" else "", if (weekdays.isNotEmpty()) "已选${weekdays.size}项" else null)
            errors["weekdays"]?.let { Text(it, color = ExamRed, fontSize = 12.sp) }
            ChipGrid(items = Const.WEEKDAYS.map { it to (Const.WEEKDAY_SHORT[it] ?: it) }, columns = 4,
                isActive = { it in weekdays }, onClick = { weekdays = toggle(weekdays, it, isEdit) })
            Spacer(Modifier.height(20.dp))

            // 节次
            SectionTitle("节次" + if (isEdit) "（单选）" else "", if (periods.isNotEmpty()) "已选${periods.size}项" else null)
            errors["periods"]?.let { Text(it, color = ExamRed, fontSize = 12.sp) }
            ChipGrid(items = Const.PERIODS.map { it to (Const.PERIOD_SHORT[it] ?: it) }, columns = 3,
                isActive = { it in periods }, onClick = { periods = toggle(periods, it, isEdit) })
            Spacer(Modifier.height(20.dp))

            // 周次
            SectionTitle("上课周次", if (weeks.isNotEmpty()) "已选${weeks.size}周" else null)
            errors["weeks"]?.let { Text(it, color = ExamRed, fontSize = 12.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                listOf(
                    "全选" to { weeks = Const.WEEK_OPTIONS },
                    "单周" to { weeks = Const.WEEK_OPTIONS.filterIndexed { i, _ -> i % 2 == 0 } },
                    "双周" to { weeks = Const.WEEK_OPTIONS.filterIndexed { i, _ -> i % 2 == 1 } },
                    "清空" to { weeks = emptyList() },
                ).forEach { (label, fn) ->
                    OutlinedButton(
                        onClick = fn, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp), shape = RoundedCornerShape(8.dp),
                    ) { Text(label, fontSize = 12.sp, color = TextSub) }
                }
            }
            ChipGrid(items = Const.WEEK_OPTIONS.mapIndexed { i, w -> w to "${i + 1}" }, columns = 5,
                isActive = { it in weeks }, onClick = { weeks = toggle(weeks, it, false) }, height = 40)
            Spacer(Modifier.height(20.dp))

            // 机房：编辑合并课程时同样支持多选，保存时同步增删整组记录。
            SectionTitle("机房", if (rooms.isNotEmpty()) "已选${rooms.size}项" else null)
            errors["rooms"]?.let { Text(it, color = ExamRed, fontSize = 12.sp) }
            if (isEdit) {
                Text(
                    "可多选机房；新增机房会添加，取消选择的原机房会移除",
                    fontSize = 11.sp, color = TextFaint, modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            if (conflictRooms.isNotEmpty()) {
                Surface(color = Color(0xFFFFFBEB), shape = RoundedCornerShape(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        "冲突机房已自动取消选择并置灰，请重新选择",
                        fontSize = 12.sp, color = Color(0xFFD97706),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            ChipGrid(
                items = availableRooms.map { it to it }, columns = 3,
                isActive = { it in rooms },
                isEnabled = { it !in conflictRooms },
                subtitle = { r -> if (r in conflictRooms) "时间冲突" else "${Const.ROOM_SEATS[r]}座" },
                onClick = { rooms = toggle(rooms, it, false) }, height = 56,
            )
            if (!isAdmin) {
                Text("406语音实验室仅管理员可排课", fontSize = 11.sp, color = TextFaint, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(24.dp))

            // 提交
            Button(
                onClick = {
                    conflicts = emptyList()
                    formError = null
                    if (!validate()) return@Button
                    submitting = true
                    scope.launch {
                        try {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                if (isEdit && course != null) {
                                    val plan = planRoomEdits(editingRecords, rooms)
                                    plan.updates.forEach { original ->
                                        Api.updateCourse(
                                            id = original.id, courseName = courseName.trim(), classInfo = classInfo.trim(),
                                            room = original.room, weekday = weekdays[0], period = periods[0],
                                            weekLabels = weeks, studentCount = studentCount.toInt(),
                                            teacherName = if (isAdmin && teacherName.trim() != course.teacherName) teacherName.trim() else null,
                                        )
                                    }
                                    if (plan.additions.isNotEmpty()) {
                                        Api.createCourse(
                                            courseName = courseName.trim(), teacherName = teacherName.trim(),
                                            classInfo = classInfo.trim(), rooms = plan.additions,
                                            weekdays = listOf(weekdays[0]), periods = listOf(periods[0]),
                                            weekLabels = weeks, studentCount = studentCount.toInt(),
                                        )
                                    }
                                    plan.deletions.forEach { Api.deleteCourse(it.id) }
                                } else {
                                    Api.createCourse(
                                        courseName = courseName.trim(), teacherName = teacherName.trim(),
                                        classInfo = classInfo.trim(), rooms = rooms, weekdays = weekdays,
                                        periods = periods, weekLabels = weeks, studentCount = studentCount.toInt(),
                                    )
                                }
                            }
                            onDone(if (isEdit) "课程已调整" else "排课成功")
                        } catch (e: Exception) {
                            val (list, text) = parseConflicts(e.message ?: "")
                            val multiRoomEdit = isEdit && (editingRecords.size > 1 || rooms.size > 1)
                            if (list.isNotEmpty()) {
                                conflicts = list
                                rejectedConflictRooms = list.map { it.room }.toSet()
                                if (multiRoomEdit) formError = "多机房修改由多次请求完成，部分请求可能已保存，请刷新后核对。"
                            } else {
                                val message = text.ifBlank { "操作失败，请稍后重试" }
                                formError = if (multiRoomEdit) "$message\n多机房修改由多次请求完成，部分请求可能已保存，请刷新后核对。" else message
                                // 调课接口的禁排错误为纯文本，同样取消并置灰当前冲突机房。
                                if ("禁止排课" in text) {
                                    rejectedConflictRooms = rooms.toSet()
                                }
                            }
                            scroll.animateScrollTo(0)
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
            ) {
                if (submitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (submitting) "提交中…" else if (isEdit) "保存调整" else "确认排课", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "提交后数据实时同步到电脑端排课系统", fontSize = 12.sp, color = TextFaint,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun FormField(label: String, error: String?, required: Boolean, content: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Row {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextSub)
            if (required) Text("*", color = Color(0xFFF87171), fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        content()
        if (error != null) Text(error, color = ExamRed, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun ChipGrid(
    items: List<Pair<String, String>>,
    columns: Int,
    isActive: (String) -> Boolean,
    onClick: (String) -> Unit,
    isEnabled: (String) -> Boolean = { true },
    subtitle: ((String) -> String?)? = null,
    height: Int = 44,
) {
    items.chunked(columns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { (value, label) ->
                AppChip(
                    label = label, active = isActive(value), onClick = { onClick(value) },
                    enabled = isEnabled(value), subtitle = subtitle?.invoke(value),
                    height = height, modifier = Modifier.weight(1f),
                )
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
