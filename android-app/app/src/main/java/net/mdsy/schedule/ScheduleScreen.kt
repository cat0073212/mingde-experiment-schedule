package net.mdsy.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class QuickCreatePrefill(
    val room: String, val weekday: String, val period: String, val weekLabel: String,
)

@Composable
fun ScheduleScreen(
    courses: List<Course>,
    settings: Settings,
    teacherName: String,
    loading: Boolean,
    canSchedule: Boolean,
    isAdmin: Boolean,
    showAllTeachers: Boolean = false,
    onSelect: (Course) -> Unit,
    onQuickCreate: (QuickCreatePrefill) -> Unit,
) {
    val thisWeek = Const.currentWeek(settings.firstWeekDate)
    var week by remember { mutableStateOf(thisWeek ?: 1) }
    var room by remember { mutableStateOf("313") }
    var listMode by remember { mutableStateOf(false) }
    var keyword by remember { mutableStateOf("") }
    var noticeOpen by remember { mutableStateOf(false) }
    val weekLabel = "第${week}周"
    val today = Const.todayWeekday()
    val todayDate = java.time.LocalDate.now()
    val todayCourses = Const.coursesOn(courses, settings, if (showAllTeachers) null else teacherName, todayDate)
    val canQuickCreate = canSchedule && (isAdmin || room != "406")
    val weekListState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(thisWeek) {
        if (thisWeek != null) {
            week = thisWeek
            weekListState.animateScrollToItem((thisWeek - 1).coerceAtLeast(0))
        }
    }

    val roomCourses = courses.filter { it.room == room && weekLabel in it.weekLabels }
    val listCourses = courses
        .filter { weekLabel in it.weekLabels }
        .filter {
            val kw = keyword.trim()
            kw.isEmpty() || it.courseName.contains(kw) || it.teacherName.contains(kw) ||
                it.classInfo.contains(kw) || it.room.contains(kw)
        }
        .sortedWith(compareBy(
            { Const.WEEKDAYS.indexOf(it.weekday) },
            { Const.PERIODS.indexOf(it.period) },
            { it.room },
        ))

    Column(Modifier.fillMaxSize()) {
        // 公告：压缩上下留白，为课表网格留出更多空间
        if (settings.noticeText.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFFFBEB),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.7f)),
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { noticeOpen = !noticeOpen }.padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("排课须知", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB45309), modifier = Modifier.weight(1f))
                        Icon(
                            if (noticeOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (noticeOpen) "收起" else "展开", tint = Color(0xFFFBBF24),
                        )
                    }
                    if (noticeOpen) {
                        Text(
                            settings.noticeText.trim(), fontSize = 12.sp, lineHeight = 19.sp,
                            color = Color(0xFF92400E), modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp),
                        )
                    }
                }
            }
        }

        // 今日课程：保留完整信息，多课时内部滚动
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp),
            shape = RoundedCornerShape(12.dp),
            color = Primary.copy(alpha = 0.06f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Primary.copy(alpha = 0.16f)),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showAllTeachers) "今日全体课程" else "今日课程", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryDark)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${todayDate.monthValue}月${todayDate.dayOfMonth}日 $today",
                        fontSize = 11.sp, color = TextSub, modifier = Modifier.weight(1f),
                    )
                    Text("共${todayCourses.size}门", fontSize = 11.sp, color = Primary)
                }
                Spacer(Modifier.height(3.dp))
                when {
                    loading -> Text("今日课程加载中…", fontSize = 12.sp, color = TextFaint)
                    todayCourses.isEmpty() -> Text("今天没有课程安排", fontSize = 12.sp, color = TextFaint)
                    else -> Column(
                        Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())
                    ) {
                        todayCourses.forEach { course ->
                            Column(Modifier.padding(vertical = 3.dp)) {
                                if (showAllTeachers) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${Const.PERIOD_SHORT[course.period]}｜${course.courseName}",
                                            fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextMain,
                                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "${course.room}机房", fontSize = 18.sp, lineHeight = 21.sp,
                                            fontWeight = FontWeight.Bold, color = PrimaryDark,
                                        )
                                    }
                                } else {
                                    Text(
                                        "${Const.PERIOD_SHORT[course.period]}｜${course.courseName}",
                                        fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextMain,
                                    )
                                }
                                Text(
                                    (if (showAllTeachers) "${course.teacherName} · " else "${course.room}机房 · ") +
                                        "${course.classInfo} · ${Const.formatWeeks(course.weekLabels)}" +
                                        if (course.studentCount > 0) " · ${course.studentCount}人" else "",
                                    fontSize = 11.sp, color = TextSub, lineHeight = 15.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 周次选择：进一步压缩纵向间距，不再占用说明文字行
        LazyRow(
            state = weekListState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            items(Const.WEEK_OPTIONS.size) { i ->
                val active = week == i + 1
                val label = "第${i + 1}周"
                val examWeek = courses.any { it.isExam && label in it.weekLabels }
                val chipShape = RoundedCornerShape(50)
                Surface(
                    modifier = if (examWeek) Modifier.shadow(
                        elevation = 3.dp,
                        shape = chipShape,
                        clip = false,
                        ambientColor = ExamRed.copy(alpha = 0.28f),
                        spotColor = ExamRed.copy(alpha = 0.22f),
                    ) else Modifier,
                    shape = chipShape,
                    color = if (active) Primary else SurfaceColor,
                    border = when {
                        examWeek -> androidx.compose.foundation.BorderStroke(0.8.dp, ExamRed.copy(alpha = 0.72f))
                        active -> null
                        else -> androidx.compose.foundation.BorderStroke(1.dp, BorderGray)
                    },
                    onClick = { week = i + 1 },
                ) {
                    Box(
                        Modifier.background(
                            if (examWeek && !active) ExamRed.copy(alpha = 0.04f) else Color.Transparent
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            Text(
                                "${i + 1}周", fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                color = if (active) Color.White else TextSub,
                            )
                            if (thisWeek == i + 1 && active) {
                                Spacer(Modifier.width(3.dp))
                                Text("本周", fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                            } else if (thisWeek == i + 1) {
                                Spacer(Modifier.width(4.dp))
                                Box(Modifier.size(6.dp).background(Color(0xFFF87171), RoundedCornerShape(50)))
                            }
                        }
                    }
                }
            }
        }

        // 视图切换
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp),
            color = BorderGray.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp),
        ) {
            Row(Modifier.padding(2.dp)) {
                listOf(false to "机房课表", true to "课程列表").forEach { (list, label) ->
                    val active = listMode == list
                    Surface(
                        modifier = Modifier.weight(1f).height(30.dp),
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) SurfaceColor else Color.Transparent,
                        shadowElevation = if (active) 1.dp else 0.dp,
                        onClick = { listMode = list },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (active) Primary else TextSub)
                        }
                    }
                }
            }
        }

        if (!listMode) {
            // 机房选择：紧凑方形标签，完整显示机房与座位数
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                items(Const.ALL_ROOMS.size) { i ->
                    val r = Const.ALL_ROOMS[i]
                    val active = room == r
                    val examRoom = courses.any { it.isExam && it.room == r && weekLabel in it.weekLabels }
                    val chipShape = RoundedCornerShape(6.dp)
                    AppChip(
                        label = r, active = active, onClick = { room = r },
                        modifier = Modifier.width(32.dp).then(
                            if (examRoom) Modifier.shadow(
                                elevation = 3.dp,
                                shape = chipShape,
                                clip = false,
                                ambientColor = ExamRed.copy(alpha = 0.28f),
                                spotColor = ExamRed.copy(alpha = 0.22f),
                            ) else Modifier
                        ),
                        shape = chipShape,
                        subtitle = "${Const.ROOM_SEATS[r]}座", height = 38,
                        containerColor = if (examRoom && !active) ExamRed.copy(alpha = 0.04f) else null,
                        border = if (examRoom) androidx.compose.foundation.BorderStroke(
                            0.8.dp, ExamRed.copy(alpha = 0.72f)
                        ) else null,
                    )
                }
            }

            // 课表网格（可滚动）：压缩表头和行高，单屏显示更多课程
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceColor,
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderGray),
                ) {
                    Column {
                        // 表头
                        Row {
                            Box(Modifier.width(38.dp).height(30.dp).background(FieldBg))
                            Const.WEEKDAYS.forEach { wd ->
                                Box(
                                    modifier = Modifier.weight(1f).height(30.dp)
                                        .background(if (wd == today) Primary.copy(alpha = 0.08f) else FieldBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(Const.WEEKDAY_SHORT[wd] ?: wd, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (wd == today) Primary else TextSub)
                                }
                            }
                        }
                        // 节次行：大字体时同步增加行高，长课程名不再被压缩回固定字号
                        val gridRowHeight = 58.dp * LocalAppFontScale.current.coerceAtLeast(1f)
                        Const.PERIODS.forEach { period ->
                            Row(Modifier.height(gridRowHeight)) {
                                Box(
                                    modifier = Modifier.width(38.dp).fillMaxHeight().background(FieldBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(Const.PERIOD_SHORT[period] ?: period, fontSize = 10.sp, color = TextSub, textAlign = TextAlign.Center, lineHeight = 13.sp)
                                }
                                Const.WEEKDAYS.forEach { wd ->
                                    val cell = roomCourses.filter { it.weekday == wd && it.period == period }
                                    val course = cell.firstOrNull()
                                    val bg = when {
                                        course == null -> SurfaceColor
                                        course.isExam -> ExamRed.copy(alpha = 0.07f)
                                        else -> Primary.copy(alpha = 0.10f)
                                    }
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                            .border(0.5.dp, BorderGray.copy(alpha = 0.55f))
                                            .background(bg)
                                            .clickable(enabled = course != null || canQuickCreate) {
                                                if (course != null) onSelect(course)
                                                else onQuickCreate(QuickCreatePrefill(room, wd, period, weekLabel))
                                            }
                                            .padding(1.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (course != null) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    course.courseName, fontSize = 10.sp, lineHeight = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (course.isExam) ExamRed else PrimaryDark,
                                                    maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                                )
                                                Text(
                                                    if (cell.size > 1) "${cell.size}门课程" else course.teacherName,
                                                    fontSize = 9.sp,
                                                    color = if (course.isExam) Color(0xFFF87171) else Primary.copy(alpha = 0.7f),
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        } else if (canQuickCreate) {
                                            Icon(Icons.Default.Add, contentDescription = "空闲，点击排课", tint = Color(0xFFE2E8F0), modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    "${room}机房 · 第${week}周 · 共${roomCourses.size}门课" + if (canQuickCreate) "，点空白格可快速排课" else "",
                    fontSize = 11.sp, color = TextFaint, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                )
                Spacer(Modifier.height(82.dp))
            }
        } else {
            // 搜索
            OutlinedTextField(
                value = keyword, onValueChange = { keyword = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 12.dp),
                placeholder = { Text("搜索课程、教师、班级或机房", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextFaint) },
                singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors(),
            )
            Text(
                "第${week}周共${listCourses.size}门课程", fontSize = 12.sp, color = TextFaint,
                modifier = Modifier.padding(horizontal = 14.dp).padding(top = 10.dp),
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 82.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (loading) {
                    item { LoadingHint("课表加载中…") }
                } else if (listCourses.isEmpty()) {
                    item { EmptyHint("第${week}周暂无课程") }
                } else {
                    items(listCourses, key = { it.id }) { c ->
                        CourseCard(course = c, onClick = { onSelect(c) })
                    }
                }
            }
        }
    }
}
