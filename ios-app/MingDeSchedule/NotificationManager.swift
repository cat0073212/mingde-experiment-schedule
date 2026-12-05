import Foundation
import UserNotifications

@MainActor
final class NotificationManager {
    static let shared = NotificationManager()
    private let center = UNUserNotificationCenter.current()
    private let prefix = "net.mdsy.schedule.course."
    private init() {}

    func synchronize(courses: [Course], settings: ScheduleSettings, user: User, enabled: Bool) async {
        let pending = await center.pendingNotificationRequests()
        center.removePendingNotificationRequests(withIdentifiers: pending.map(\.identifier).filter { $0.hasPrefix(prefix) })
        guard enabled else { return }
        var authorization = await center.notificationSettings().authorizationStatus
        if authorization == .notDetermined {
            authorization = (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) == true ? .authorized : .denied
        }
        guard authorization == .authorized || authorization == .provisional else { return }

        let calendar = Calendar.current
        let now = Date()
        for dayOffset in 0..<14 {
            for kind in 0..<2 {
                let targetOffset = kind == 0 ? dayOffset : dayOffset + 1
                guard let targetDate = calendar.date(byAdding: .day, value: targetOffset, to: calendar.startOfDay(for: now)) else { continue }
                let daily = ScheduleConstants.courses(
                    on: targetDate, courses: courses, settings: settings,
                    teacherName: user.showAllTeacherCourses ? nil : user.name
                )
                guard !daily.isEmpty else { continue }
                let fireOffset = kind == 0 ? dayOffset : dayOffset
                guard var fireDate = calendar.date(byAdding: .day, value: fireOffset, to: calendar.startOfDay(for: now)) else { continue }
                fireDate = calendar.date(bySettingHour: kind == 0 ? 8 : 18, minute: kind == 0 ? 0 : 30, second: 0, of: fireDate) ?? fireDate
                guard fireDate > now else { continue }
                let content = UNMutableNotificationContent()
                content.title = (kind == 0 ? "今日" : "明日") + (user.showAllTeacherCourses ? "全体教师课程提醒" : "课程提醒")
                content.body = Self.body(daily, allTeachers: user.showAllTeacherCourses)
                content.sound = .default
                let components = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: fireDate)
                let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
                let id = "\(prefix)\(kind).\(dayOffset)"
                try? await center.add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
            }
        }
    }

    func cancelAll() async {
        let pending = await center.pendingNotificationRequests()
        center.removePendingNotificationRequests(withIdentifiers: pending.map(\.identifier).filter { $0.hasPrefix(prefix) })
    }

    private static func body(_ courses: [Course], allTeachers: Bool) -> String {
        let visible = courses.prefix(3).map { course in
            let periodIndex = ScheduleConstants.periods.firstIndex(of: course.period) ?? 0
            let teacher = allTeachers ? "\(course.teacherName) " : ""
            return "\(ScheduleConstants.periodShort[periodIndex]) \(teacher)\(course.courseName) · \(course.room)机房"
        }.joined(separator: "\n")
        return courses.count > 3 ? visible + "\n另有 \(courses.count - 3) 门，请打开应用查看" : visible
    }
}
