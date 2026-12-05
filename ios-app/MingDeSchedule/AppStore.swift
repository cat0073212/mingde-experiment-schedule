import Foundation
import SwiftUI

@MainActor
final class AppStore: ObservableObject {
    @Published var user: User?
    @Published var courses: [Course] = []
    @Published var settings = ScheduleSettings()
    @Published var restoring = true
    @Published var loading = false
    @Published var loginBusy = false
    @Published var errorMessage: String?
    @Published var notificationsEnabled = UserDefaults.standard.bool(forKey: "notifications_enabled") {
        didSet {
            UserDefaults.standard.set(notificationsEnabled, forKey: "notifications_enabled")
            Task { await rescheduleNotifications() }
        }
    }

    private let defaults = UserDefaults.standard
    private let api = APIClient.shared

    init() {
        if defaults.object(forKey: "notifications_enabled") == nil { notificationsEnabled = true }
        api.token = defaults.string(forKey: "auth_token")
        Task { await restoreSession() }
    }

    func restoreSession() async {
        restoring = true
        if api.token != nil {
            do {
                user = try await api.me()
                if user != nil { await refresh() }
            } catch { logout() }
        }
        restoring = false
    }

    func login(employeeId: String, password: String, admin: Bool) async -> Bool {
        loginBusy = true
        errorMessage = nil
        defer { loginBusy = false }
        do {
            let (token, user) = try await api.login(employeeId: employeeId, password: password, admin: admin)
            api.token = token
            defaults.set(token, forKey: "auth_token")
            self.user = user
            await refresh()
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func logout() {
        Task { await NotificationManager.shared.cancelAll() }
        api.token = nil
        defaults.removeObject(forKey: "auth_token")
        user = nil
        courses = []
        settings = ScheduleSettings()
    }

    func refresh() async {
        guard user != nil else { return }
        loading = true
        errorMessage = nil
        defer { loading = false }
        do {
            courses = try await api.listCourses()
            settings = (try? await api.getSettings()) ?? ScheduleSettings()
            await rescheduleNotifications()
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func createCourse(name: String, teacher: String, classInfo: String, rooms: [String], weekdays: [String], periods: [String], weeks: [String], students: Int) async throws -> Int {
        let count = try await api.createCourse(name: name, teacher: teacher, classInfo: classInfo, rooms: rooms, weekdays: weekdays, periods: periods, weeks: weeks, students: students)
        await refresh()
        return count
    }

    func updateCourse(_ course: Course, teacherName: String?) async throws {
        try await api.updateCourse(course, teacherName: teacherName)
        await refresh()
    }

    func deleteCourse(_ course: Course) async throws {
        try await api.deleteCourse(id: course.id)
        await refresh()
    }

    func canManage(_ course: Course) -> Bool {
        guard let user else { return false }
        return user.isAdmin || (user.canSchedule == 1 && course.teacherName == user.name)
    }

    private func rescheduleNotifications() async {
        guard let user else { return }
        await NotificationManager.shared.synchronize(courses: courses, settings: settings, user: user, enabled: notificationsEnabled)
    }
}
