package net.mdsy.schedule

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class User(
    val id: Long,
    val name: String,
    val employeeId: String,
    val role: String,
    val canSchedule: Int = 1,
) {
    val isAdmin get() = role == "admin"
    val isAssistant get() = employeeId == "112233"
    val showAllTeacherCourses get() = isAssistant || (!isAdmin && canSchedule != 1)
}

data class Course(
    val id: Long,
    val courseName: String,
    val teacherName: String,
    val classInfo: String,
    val room: String,
    val weekday: String,
    val period: String,
    val studentCount: Int,
    val weekLabels: List<String>,
) {
    val isExam get() = courseName.contains("考试")
}

internal data class MergedCourse(
    val display: Course,
    val source: Course,
    val records: List<Course>,
)

internal data class RoomEditPlan(
    val updates: List<Course>,
    val additions: List<String>,
    val deletions: List<Course>,
)

/** 保留仍选中的原记录，新增机房最后创建，取消的机房最后删除。 */
internal fun planRoomEdits(originalRecords: List<Course>, selectedRooms: List<String>): RoomEditPlan {
    val selected = selectedRooms.distinct()
    val originalRooms = originalRecords.map { it.room }.toSet()
    return RoomEditPlan(
        updates = originalRecords.filter { it.room in selected },
        additions = selected.filter { it !in originalRooms },
        deletions = originalRecords.filter { it.room !in selected },
    )
}

private data class CourseMergeKey(
    val teacherName: String,
    val courseName: String,
    val classInfo: String,
    val weekday: String,
    val period: String,
)

internal fun mergeCoursesForDisplay(courses: List<Course>): List<MergedCourse> {
    val groups = linkedMapOf<CourseMergeKey, MutableList<Course>>()
    courses.forEach { course ->
        val key = CourseMergeKey(course.teacherName, course.courseName, course.classInfo, course.weekday, course.period)
        groups.getOrPut(key) { mutableListOf() }.add(course)
    }
    return groups.values.map { records ->
        val source = records.first()
        val rooms = records.map { it.room }.filter { it.isNotBlank() }.distinct()
        val weeks = Const.sortWeeks(records.flatMap { it.weekLabels }.distinct())
        MergedCourse(source.copy(room = rooms.joinToString("、"), weekLabels = weeks), source, records)
    }
}

data class Settings(
    val siteTitle: String = "明德书院排课管理系统",
    val subtitle: String = "实践教学中心",
    val noticeText: String = "",
    val firstWeekDate: String = "",
)

object Const {
    val ROOM_SEATS = linkedMapOf(
        "406" to 50, "319" to 60, "320" to 70, "407" to 70, "408" to 70,
        "511" to 70, "520" to 70, "517" to 70, "518" to 70, "519" to 70, "313" to 90,
    )
    val ALL_ROOMS = listOf("406", "313", "517", "518", "511", "519", "520", "319", "320", "407", "408")
    val WEEKDAYS = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
    val PERIODS = listOf(
        "第一大节（1.2节）", "第二大节（3.4节）", "中午",
        "第三大节（5.6节）", "第四大节（7.8节）", "晚上",
    )
    val PERIOD_SHORT = mapOf(
        "第一大节（1.2节）" to "1-2节", "第二大节（3.4节）" to "3-4节", "中午" to "中午",
        "第三大节（5.6节）" to "5-6节", "第四大节（7.8节）" to "7-8节", "晚上" to "晚上",
    )
    val WEEK_OPTIONS = (1..20).map { "第${it}周" }
    val WEEKDAY_SHORT = WEEKDAYS.mapIndexed { i, d -> d to "周${listOf("一","二","三","四","五","六","日")[i]}" }.toMap()

    fun weekNum(label: String): Int = label.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0

    fun sortWeeks(weeks: List<String>): List<String> = weeks.sortedBy { weekNum(it) }

    fun formatWeeks(weeks: List<String>): String {
        val nums = sortWeeks(weeks).map { weekNum(it) }
        if (nums.isEmpty()) return "-"
        val ranges = mutableListOf<String>()
        var start = nums[0]
        var prev = nums[0]
        for (i in 1..nums.size) {
            val cur = nums.getOrElse(i) { Int.MIN_VALUE }
            if (cur == prev + 1) { prev = cur; continue }
            ranges.add(if (start == prev) "$start" else "$start-$prev")
            start = cur; prev = cur
        }
        return ranges.joinToString("、") + "周"
    }

    fun weekOn(firstWeekDate: String, date: LocalDate): Int? {
        if (firstWeekDate.isBlank()) return null
        return try {
            val first = LocalDate.parse(firstWeekDate)
            val week = ChronoUnit.DAYS.between(first, date) / 7 + 1
            if (week in 1..20) week.toInt() else null
        } catch (e: Exception) { null }
    }

    fun currentWeek(firstWeekDate: String): Int? = weekOn(firstWeekDate, LocalDate.now())

    fun todayWeekday(): String = WEEKDAYS[LocalDate.now().dayOfWeek.value - 1]

    fun coursesOn(
        courses: List<Course>, settings: Settings, teacherName: String?, date: LocalDate,
    ): List<Course> {
        val week = weekOn(settings.firstWeekDate, date)
        val weekday = WEEKDAYS[date.dayOfWeek.value - 1]
        val weekLabel = week?.let { "第${it}周" }
        return courses.filter {
            (teacherName == null || it.teacherName == teacherName) && it.weekday == weekday &&
                (weekLabel == null || weekLabel in it.weekLabels)
        }.sortedWith(compareBy(
            { PERIODS.indexOf(it.period) },
            { if (teacherName == null) it.teacherName else "" },
            { it.room },
            { it.courseName },
        ))
    }
}

data class AdminUser(
    val id: Long, val name: String, val employeeId: String, val phone: String,
    val role: String, val canSchedule: Int,
)

data class BlockedRule(
    val id: Long, val room: String, val weekday: String, val period: String,
    val weekLabels: List<String>,
)

data class SummaryItem(
    val teacherName: String, val courseName: String, val classInfo: String,
    val weekRange: String, val headCount: Int, val studentCount: Int,
    val hours: Int, val personHours: Int, val phone: String,
)

fun jsonToUser(obj: JSONObject): User = User(
    id = obj.optLong("id"),
    name = obj.optString("name"),
    employeeId = obj.optString("employeeId"),
    role = obj.optString("role"),
    canSchedule = obj.optInt("canSchedule", 1),
)

fun jsonToCourse(obj: JSONObject): Course {
    val weeks = mutableListOf<String>()
    val arr: JSONArray? = obj.optJSONArray("weekLabels")
    if (arr != null) for (i in 0 until arr.length()) weeks.add(arr.optString(i))
    return Course(
        id = obj.optLong("id"),
        courseName = obj.optString("courseName"),
        teacherName = obj.optString("teacherName"),
        classInfo = obj.optString("classInfo"),
        room = obj.optString("room"),
        weekday = obj.optString("weekday"),
        period = obj.optString("period"),
        studentCount = obj.optInt("studentCount", 0),
        weekLabels = weeks,
    )
}

fun jsonToSettings(obj: JSONObject): Settings = Settings(
    siteTitle = obj.optString("siteTitle", "明德书院排课管理系统"),
    subtitle = obj.optString("subtitle", "实践教学中心"),
    noticeText = obj.optString("noticeText", ""),
    firstWeekDate = obj.optString("firstWeekDate", ""),
)
