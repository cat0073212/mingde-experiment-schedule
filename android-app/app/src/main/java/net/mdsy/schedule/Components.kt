package net.mdsy.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- 动态主题色 ----------
private val LocalDarkColors = compositionLocalOf { false }
val LocalAppFontScale = compositionLocalOf { 1f }

val Primary @Composable get() = if (LocalDarkColors.current) Color(0xFF7BBBD8) else Color(0xFF2F6F8F)
val PrimaryDark @Composable get() = if (LocalDarkColors.current) Color(0xFFB4D9EA) else Color(0xFF235A76)
val Bg @Composable get() = if (LocalDarkColors.current) Color(0xFF0F172A) else Color(0xFFF4F7F9)
val SurfaceColor @Composable get() = if (LocalDarkColors.current) Color(0xFF1E293B) else Color.White
val FieldBg @Composable get() = if (LocalDarkColors.current) Color(0xFF162235) else Color(0xFFF8FAFC)
val SubtleBg @Composable get() = if (LocalDarkColors.current) Color(0xFF263449) else Color(0xFFF1F5F9)
val TextMain @Composable get() = if (LocalDarkColors.current) Color(0xFFE2E8F0) else Color(0xFF1E293B)
val TextSub @Composable get() = if (LocalDarkColors.current) Color(0xFF94A3B8) else Color(0xFF64748B)
val TextFaint @Composable get() = if (LocalDarkColors.current) Color(0xFF64748B) else Color(0xFF94A3B8)
val BorderGray @Composable get() = if (LocalDarkColors.current) Color(0xFF334155) else Color(0xFFE2E8F0)
val ExamRed @Composable get() = if (LocalDarkColors.current) Color(0xFFF87171) else Color(0xFFDC2626)

@Composable
fun AppTheme(darkTheme: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDarkColors provides darkTheme,
        LocalAppFontScale provides fontScale,
        LocalDensity provides Density(density.density, density.fontScale * fontScale),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkColorScheme(
                primary = Primary, onPrimary = Color(0xFF0F172A), background = Bg,
                surface = SurfaceColor, onSurface = TextMain,
            ) else lightColorScheme(
                primary = Primary, onPrimary = Color.White, background = Bg,
                surface = SurfaceColor, onSurface = TextMain,
            ),
            content = content,
        )
    }
}

@Composable
fun AppChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    enabled: Boolean = true,
    subtitle: String? = null,
    height: Int = 44,
    containerColor: Color? = null,
    border: BorderStroke? = null,
) {
    val bg = containerColor ?: when {
        !enabled -> SubtleBg
        active -> Primary.copy(alpha = 0.08f)
        else -> SurfaceColor
    }
    val fg = when {
        !enabled -> TextFaint
        active -> Primary
        else -> TextSub
    }
    Surface(
        modifier = modifier.height(height.dp),
        shape = shape,
        color = bg,
        border = border ?: BorderStroke(1.dp, if (active) Primary else if (enabled) BorderGray else SubtleBg),
        onClick = onClick,
        enabled = enabled,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Text(label, color = fg, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = if (!enabled) ExamRed.copy(alpha = 0.45f) else fg.copy(alpha = 0.7f), fontSize = 10.sp, lineHeight = 11.sp)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            Text(trailing, fontSize = 12.sp, color = Primary)
        }
    }
}

@Composable
fun CourseCard(
    course: Course,
    showTeacher: Boolean = true,
    onClick: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceColor),
        border = BorderStroke(1.dp, if (course.isExam) Color(0xFFFECACA) else BorderGray),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            course.courseName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (course.isExam) ExamRed else TextMain,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (course.isExam) {
                            Spacer(Modifier.width(6.dp))
                            Surface(color = Color(0xFFFEF2F2), shape = RoundedCornerShape(4.dp)) {
                                Text("考试", color = ExamRed, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        course.classInfo + if (showTeacher) " · ${course.teacherName}" else "",
                        fontSize = 13.sp, color = TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "调整课程", tint = Primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = Primary.copy(alpha = 0.07f), shape = RoundedCornerShape(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Place, contentDescription = null, tint = Primary, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("${course.room}机房", color = Primary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Text(
                    "${Const.WEEKDAY_SHORT[course.weekday]} ${Const.PERIOD_SHORT[course.period]}",
                    fontSize = 11.sp, color = TextMain, fontWeight = FontWeight.Medium,
                )
                Text(Const.formatWeeks(course.weekLabels), fontSize = 11.sp, color = TextSub)
                if (course.studentCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = TextSub, modifier = Modifier.size(11.dp))
                        Text("${course.studentCount}人", fontSize = 11.sp, color = TextSub)
                    }
                }
            }
        }
    }
}

@Composable
fun LoadingHint(text: String = "加载中…") {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = Primary, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        Spacer(Modifier.height(12.dp))
        Text(text, fontSize = 13.sp, color = TextFaint)
    }
}

@Composable
fun EmptyHint(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(text, fontSize = 13.sp, color = TextFaint)
    }
}
