package net.mdsy.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MyCoursesScreen(
    user: User,
    courses: List<Course>,
    loading: Boolean,
    onSelect: (Course) -> Unit,
    onEdit: (Course) -> Unit,
    onSettings: () -> Unit,
    onAdmin: () -> Unit,
    onLogout: () -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    val isAdmin = user.isAdmin
    val myCourses = courses
        .filter { isAdmin || it.teacherName == user.name }
        .filter {
            val kw = keyword.trim()
            kw.isEmpty() || it.courseName.contains(kw) || it.classInfo.contains(kw) ||
                (isAdmin && it.teacherName.contains(kw))
        }
        .sortedWith(compareBy(
            { Const.WEEKDAYS.indexOf(it.weekday) },
            { Const.PERIODS.indexOf(it.period) },
            { it.courseName },
        ))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 用户信息
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceColor),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderGray),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                    Surface(color = Primary.copy(alpha = 0.1f), shape = RoundedCornerShape(50)) {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Primary, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(user.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                        Spacer(Modifier.height(2.dp))
                        val role = if (isAdmin) "管理员" else if (user.isAssistant) "课程助理" else "教师"
                        Text("$role · ${user.employeeId}", fontSize = 12.sp, color = TextFaint)
                    }
                    OutlinedButton(onClick = onLogout, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.Default.ExitToApp, contentDescription = null, tint = TextSub, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("退出", fontSize = 13.sp, color = TextSub)
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Button(
                    onClick = onAdmin,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                ) {
                    Text("进入管理中心", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text("设置 · 用户 · 禁排 · 汇总 · 备份", fontSize = 12.sp)
                }
            }
        }

        if (!isAdmin && user.canSchedule != 1) {
            item {
                Surface(color = Color(0xFFFFFBEB), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))) {
                    Text(
                        "您的排课权限已被管理员关闭，当前仅可查看课表",
                        fontSize = 13.sp, color = Color(0xFFB45309), lineHeight = 19.sp,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // 搜索
        item {
            OutlinedTextField(
                value = keyword, onValueChange = { keyword = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (isAdmin) "搜索全部课程、教师或班级" else "搜索我的课程或班级", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextFaint) },
                singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors(),
            )
        }

        item {
            Text(
                "${if (isAdmin) "全部课程" else "我的课程"} · 共${myCourses.size}条（含全部周次）",
                fontSize = 12.sp, color = TextFaint,
            )
        }

        if (loading) {
            item { LoadingHint() }
        } else if (myCourses.isEmpty()) {
            item { EmptyHint(if (keyword.isNotBlank()) "没有匹配的课程" else "暂无课程，去「排课」添加吧") }
        } else {
            items(myCourses, key = { it.id }) { c ->
                CourseCard(
                    course = c, showTeacher = isAdmin,
                    onClick = { onSelect(c) }, onEdit = { onEdit(c) },
                )
            }
        }

        item {
            Text(
                "明德实验排课\n明德书院实践教学中心 · 与电脑端数据实时同步",
                fontSize = 11.sp, color = Color(0xFFCBD5E1), textAlign = TextAlign.Center, lineHeight = 17.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            )
        }
    }
}
