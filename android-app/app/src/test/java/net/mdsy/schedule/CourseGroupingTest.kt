package net.mdsy.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class CourseGroupingTest {
    private fun course(
        id: Long,
        teacherName: String = "张老师",
        courseName: String = "Python编程与实践",
        classInfo: String = "计科2501",
        room: String = "517",
        weekday: String = "星期一",
        period: String = "第一大节（1.2节）",
        weekLabels: List<String> = listOf("第1周"),
    ) = Course(id, courseName, teacherName, classInfo, room, weekday, period, 60, weekLabels)

    @Test
    fun mergesSameCourseTimeAndCombinesRoomsAndWeeks() {
        val result = mergeCoursesForDisplay(listOf(
            course(1, room = "517", weekLabels = listOf("第1周")),
            course(2, room = "518", weekLabels = listOf("第2周")),
            course(3, room = "517", weekLabels = listOf("第1周")),
        ))

        assertEquals(1, result.size)
        assertEquals("517、518", result.single().display.room)
        assertEquals(listOf("第1周", "第2周"), result.single().display.weekLabels)
        assertEquals(1, result.single().source.id)
        assertEquals(listOf(1L, 2L, 3L), result.single().records.map { it.id })
    }

    @Test
    fun keepsEveryOriginalRoomWhenSelectionIsUnchanged() {
        val plan = planRoomEdits(
            listOf(course(1, room = "517"), course(2, room = "518")),
            listOf("517", "518"),
        )

        assertEquals(listOf(1L, 2L), plan.updates.map { it.id })
        assertEquals(emptyList<String>(), plan.additions)
        assertEquals(emptyList<Course>(), plan.deletions)
    }

    @Test
    fun plansRoomAdditionAndRemovalWithoutMovingRetainedRecord() {
        val plan = planRoomEdits(
            listOf(course(1, room = "517"), course(2, room = "518")),
            listOf("518", "519"),
        )

        assertEquals(listOf(2L), plan.updates.map { it.id })
        assertEquals(listOf("519"), plan.additions)
        assertEquals(listOf(1L), plan.deletions.map { it.id })
    }

    @Test
    fun keepsDifferentTeacherClassOrTimeSeparate() {
        val original = course(1)
        val result = mergeCoursesForDisplay(listOf(
            original,
            course(2, teacherName = "李老师"),
            course(3, classInfo = "计科2502"),
            course(4, period = "第二大节（3.4节）"),
            course(5, weekday = "星期二"),
        ))

        assertEquals(5, result.size)
    }
}
