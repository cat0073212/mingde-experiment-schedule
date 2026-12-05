package net.mdsy.schedule

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 每日课程提醒：08:00 当天课程，18:30 次日课程。 */
object ReminderScheduler {
    const val KIND_TODAY = "today"
    const val KIND_TOMORROW = "tomorrow"
    const val ACTION_REMIND = "net.mdsy.schedule.action.COURSE_REMINDER"
    private const val EXTRA_KIND = "kind"
    private const val EXTRA_DATE = "target_date"

    fun isEnabled(context: Context): Boolean = context
        .getSharedPreferences("ui_settings", Context.MODE_PRIVATE)
        .getBoolean("notifications_enabled", true)

    fun scheduleDaily(context: Context) {
        if (!isEnabled(context)) {
            cancel(context)
            return
        }
        scheduleOne(context, KIND_TODAY)
        scheduleOne(context, KIND_TOMORROW)
    }

    fun scheduleOne(context: Context, kind: String) {
        if (!isEnabled(context)) return
        val hour = if (kind == KIND_TODAY) 8 else 18
        val minute = if (kind == KIND_TODAY) 0 else 30
        val now = LocalDateTime.now()
        var trigger = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!trigger.isAfter(now)) trigger = trigger.plusDays(1)
        val targetDate = if (kind == KIND_TODAY) trigger.toLocalDate() else trigger.toLocalDate().plusDays(1)
        val alarm = context.getSystemService(AlarmManager::class.java)
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            reminderIntent(context, kind, targetDate),
        )
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        listOf(KIND_TODAY, KIND_TOMORROW).forEach { kind ->
            val pending = reminderIntent(context, kind, null)
            alarm.cancel(pending)
            pending.cancel()
        }
        context.getSystemService(NotificationManager::class.java).apply {
            cancel(4201)
            cancel(4202)
        }
    }

    private fun reminderIntent(context: Context, kind: String, date: LocalDate?): PendingIntent {
        val requestCode = if (kind == KIND_TODAY) 4101 else 4102
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_KIND, kind)
            date?.let { putExtra(EXTRA_DATE, it.toString()) }
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun kindFrom(intent: Intent): String? = intent.getStringExtra(EXTRA_KIND)
    fun dateFrom(intent: Intent, kind: String): LocalDate =
        runCatching { LocalDate.parse(intent.getStringExtra(EXTRA_DATE)) }.getOrElse {
            if (kind == KIND_TODAY) LocalDate.now() else LocalDate.now().plusDays(1)
        }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ReminderScheduler.isEnabled(context)) {
            ReminderScheduler.cancel(context)
            return
        }
        if (intent.action != ReminderScheduler.ACTION_REMIND) {
            ReminderScheduler.scheduleDaily(context)
            return
        }
        val kind = ReminderScheduler.kindFrom(intent) ?: return
        val targetDate = ReminderScheduler.dateFrom(intent, kind)
        ReminderScheduler.scheduleOne(context, kind)
        val pending = goAsync()
        Thread {
            try {
                val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
                val token = prefs.getString("token", null)
                val storedTeacherName = prefs.getString("user_name", null)
                val storedAllTeachers = prefs.getString("user_employee_id", null) == "112233" ||
                    (prefs.getString("user_role", "teacher") != "admin" && prefs.getInt("user_can_schedule", 1) != 1)
                if (!token.isNullOrBlank() && !storedTeacherName.isNullOrBlank()) {
                    Api.token = token
                    // 每次提醒前重新读取账号权限，管理员关闭排课后无需教师重新登录即可生效。
                    val currentUser = runCatching { Api.me() }.getOrNull()
                    val teacherName = currentUser?.name ?: storedTeacherName
                    val allTeachers = currentUser?.showAllTeacherCourses ?: storedAllTeachers
                    currentUser?.let { current ->
                        prefs.edit().putString("user_name", current.name)
                            .putString("user_employee_id", current.employeeId)
                            .putString("user_role", current.role)
                            .putInt("user_can_schedule", current.canSchedule).apply()
                    }
                    val courses = Api.listCourses()
                    val settings = runCatching { Api.getSettings() }.getOrElse { Settings() }
                    val daily = Const.coursesOn(courses, settings, if (allTeachers) null else teacherName, targetDate)
                    showCourseNotification(context, kind, targetDate, daily, allTeachers)
                }
            } catch (e: Exception) {
                showFailureNotification(context, kind)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun showCourseNotification(
        context: Context, kind: String, date: LocalDate, courses: List<Course>, allTeachers: Boolean,
    ) {
        val today = kind == ReminderScheduler.KIND_TODAY
        val weekday = Const.WEEKDAYS[date.dayOfWeek.value - 1]
        val dateLabel = "${date.monthValue}月${date.dayOfMonth}日 ${Const.WEEKDAY_SHORT[weekday]}"
        val title = (if (today) "今日" else "明日") +
            (if (allTeachers) "全体教师课程提醒 · " else "课程提醒 · ") + dateLabel
        val body: CharSequence = if (courses.isEmpty()) {
            (if (today) "今天" else "明天") + "没有课程安排"
        } else {
            val builder = android.text.SpannableStringBuilder()
            courses.forEachIndexed { index, course ->
                if (index > 0) builder.append("\n\n")
                val count = if (course.studentCount > 0) " · ${course.studentCount}人" else ""
                val teacher = if (allTeachers) "${course.teacherName}｜" else ""
                builder.append("${Const.PERIOD_SHORT[course.period]}｜$teacher${course.courseName}")
                if (allTeachers) {
                    builder.append(" · ")
                    val roomStart = builder.length
                    builder.append("${course.room}机房")
                    builder.setSpan(
                        android.text.style.RelativeSizeSpan(1.35f), roomStart, builder.length,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                    builder.setSpan(
                        android.text.style.StyleSpan(android.graphics.Typeface.BOLD), roomStart, builder.length,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                    builder.append("\n${course.classInfo}$count\n${Const.formatWeeks(course.weekLabels)}")
                } else {
                    builder.append("\n${course.room}机房 · ${course.classInfo}$count\n${Const.formatWeeks(course.weekLabels)}")
                }
            }
            builder
        }
        val teacherCount = courses.map { it.teacherName }.distinct().size
        val summary = if (courses.isEmpty()) body.toString() else if (allTeachers)
            "共${courses.size}门课程、${teacherCount}位教师，展开查看全部安排"
        else "共${courses.size}门课程，展开查看全部安排"
        notify(context, if (today) 4201 else 4202, title, summary, body)
    }

    private fun showFailureNotification(context: Context, kind: String) {
        val title = if (kind == ReminderScheduler.KIND_TODAY) "今日课程提醒" else "明日课程提醒"
        val body = "课程信息获取失败，请打开排课软件检查网络或登录状态"
        notify(context, if (kind == ReminderScheduler.KIND_TODAY) 4201 else 4202, title, body, body)
    }

    private fun notify(context: Context, id: Int, title: String, summary: String, body: CharSequence) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            "course_reminders", "课程提醒", NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "每天提醒当天及次日课程安排" }
        manager.createNotificationChannel(channel)
        val openApp = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, "course_reminders")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .build()
        manager.notify(id, notification)
    }
}
