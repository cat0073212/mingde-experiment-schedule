import Foundation

struct User: Identifiable, Equatable {
    let id: Int64
    var name: String
    var employeeId: String
    var role: String
    var canSchedule: Int

    var isAdmin: Bool { role == "admin" }
    var isAssistant: Bool { employeeId == "112233" }
    var showAllTeacherCourses: Bool { isAssistant || (!isAdmin && canSchedule != 1) }
}

struct Course: Identifiable, Equatable, Hashable {
    let id: Int64
    var courseName: String
    var teacherName: String
    var classInfo: String
    var room: String
    var weekday: String
    var period: String
    var studentCount: Int
    var weekLabels: [String]

    var isExam: Bool { courseName.contains("考试") }
}

struct ScheduleSettings: Equatable {
    var siteTitle = "明德书院排课管理系统"
    var subtitle = "实践教学中心"
    var noticeText = ""
    var firstWeekDate = ""
}

struct QuickCreate: Equatable {
    var room: String
    var weekday: String
    var period: String
    var week: Int
}

struct AdminUser: Identifiable, Equatable {
    let id: Int64
    var name: String
    var employeeId: String
    var phone: String
    var role: String
    var canSchedule: Int

    var isAdmin: Bool { role == "admin" }
}

struct BlockedRule: Identifiable, Equatable {
    let id: Int64
    var room: String
    var weekday: String
    var period: String
    var weekLabels: [String]
}

struct SummaryItem: Identifiable, Equatable {
    var id: String { "\(teacherName)-\(courseName)-\(classInfo)-\(weekRange)" }
    var teacherName: String
    var courseName: String
    var classInfo: String
    var weekRange: String
    var headCount: Int
    var studentCount: Int
    var hours: Int
    var personHours: Int
    var phone: String
}

enum ScheduleConstants {
    static let roomSeats: [String: Int] = [
        "406": 50, "319": 60, "320": 70, "407": 70, "408": 70,
        "511": 70, "520": 70, "517": 70, "518": 70, "519": 70, "313": 90,
    ]
    static let rooms = ["406", "313", "517", "518", "511", "519", "520", "319", "320", "407", "408"]
    static let weekdays = ["星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"]
    static let weekdayShort = ["周一", "周二", "周三", "周四", "周五", "周六", "周日"]
    static let periods = ["第一大节（1.2节）", "第二大节（3.4节）", "中午", "第三大节（5.6节）", "第四大节（7.8节）", "晚上"]
    static let periodShort = ["1-2节", "3-4节", "中午", "5-6节", "7-8节", "晚上"]
    static let weeks = Array(1...20)

    static func weekNumber(_ label: String) -> Int {
        Int(label.filter(\.isNumber)) ?? 0
    }

    static func formatWeeks(_ labels: [String]) -> String {
        let values = labels.map(weekNumber).sorted()
        guard var start = values.first else { return "-" }
        var previous = start
        var ranges: [String] = []
        for value in values.dropFirst() + [Int.min] {
            if value == previous + 1 { previous = value; continue }
            ranges.append(start == previous ? "\(start)" : "\(start)-\(previous)")
            start = value
            previous = value
        }
        return ranges.joined(separator: "、") + "周"
    }

    static func week(on date: Date, firstWeekDate: String) -> Int? {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        guard let first = formatter.date(from: firstWeekDate) else { return nil }
        let calendar = Calendar.current
        let days = calendar.dateComponents([.day], from: calendar.startOfDay(for: first), to: calendar.startOfDay(for: date)).day ?? 0
        let result = days / 7 + 1
        return (1...20).contains(result) ? result : nil
    }

    static func weekdayIndex(_ date: Date) -> Int {
        (Calendar.current.component(.weekday, from: date) + 5) % 7
    }

    static func courses(on date: Date, courses: [Course], settings: ScheduleSettings, teacherName: String?) -> [Course] {
        let weekday = weekdays[weekdayIndex(date)]
        let week = week(on: date, firstWeekDate: settings.firstWeekDate)
        return courses.filter { course in
            (teacherName == nil || course.teacherName == teacherName) && course.weekday == weekday &&
                (week == nil || course.weekLabels.contains("第\(week!)周"))
        }.sorted {
            let left = periods.firstIndex(of: $0.period) ?? 99
            let right = periods.firstIndex(of: $1.period) ?? 99
            if left != right { return left < right }
            if teacherName == nil && $0.teacherName != $1.teacherName { return $0.teacherName < $1.teacherName }
            if $0.room != $1.room { return $0.room < $1.room }
            return $0.courseName < $1.courseName
        }
    }
}
