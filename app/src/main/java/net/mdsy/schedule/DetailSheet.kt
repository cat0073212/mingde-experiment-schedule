package net.mdsy.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailSheet(
    course: Course,
    canManage: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    onError: (String) -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceColor,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
        ) {
            Text("课程详情", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextSub)
            Spacer(Modifier.height(12.dp))
            Text(
                course.courseName, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                color = if (course.isExam) ExamRed else TextMain,
            )
            Spacer(Modifier.height(4.dp))
            Text(Const.formatWeeks(course.weekLabels), fontSize = 12.sp, color = TextFaint)
            Spacer(Modifier.height(16.dp))

            val rows = listOf(
                "授课教师" to course.teacherName,
                "班级信息" to course.classInfo,
                "机房" to "${course.room}（${Const.ROOM_SEATS[course.room] ?: "?"}座）",
                "上课时间" to "${course.weekday} ${Const.PERIOD_SHORT[course.period]}",
                "上课周次" to Const.sortWeeks(course.weekLabels).joinToString("、"),
                "授课人数" to if (course.studentCount > 0) "${course.studentCount}人" else "未填写",
            )
            rows.forEach { (label, value) ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Text(label, fontSize = 14.sp, color = TextFaint, modifier = Modifier.width(72.dp))
                    Text(value, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextMain, lineHeight = 21.sp)
                }
            }

            if (canManage) {
                Spacer(Modifier.height(20.dp))
                if (confirming) {
                    Surface(
                        color = Color(0xFFFEF2F2), shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("确定删除这门课程吗？此操作不可恢复。", fontSize = 14.sp, color = Color(0xFFB91C1C), fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { confirming = false }, modifier = Modifier.weight(1f).height(44.dp)) {
                                    Text("取消", color = TextSub)
                                }
                                Button(
                                    onClick = {
                                        deleting = true
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { Api.deleteCourse(course.id) }
                                                onDeleted()
                                            } catch (e: Exception) {
                                                onError(e.message ?: "删除失败")
                                            } finally {
                                                deleting = false
                                            }
                                        }
                                    },
                                    enabled = !deleting,
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ExamRed),
                                ) {
                                    if (deleting) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Text("确认删除")
                                }
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onEdit, modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("调整课程", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { confirming = true }, modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = ExamRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("删除课程", color = ExamRed, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
