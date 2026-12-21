import Foundation

struct APIError: LocalizedError {
    let message: String
    var errorDescription: String? { message }
}

@MainActor
final class APIClient {
    static let shared = APIClient()
    var token: String?
    private let baseURL = "https://sys1.mdsy.net:1234"

    private init() {}

    private func request(_ path: String, input: Any? = nil, post: Bool) async throws -> Any? {
        guard var components = URLComponents(string: baseURL + "/api/trpc/" + path) else {
            throw APIError(message: "服务器地址无效")
        }
        if !post, let input {
            let wrapper = ["json": input]
            let data = try JSONSerialization.data(withJSONObject: wrapper)
            components.queryItems = [URLQueryItem(name: "input", value: String(data: data, encoding: .utf8))]
        }
        guard let url = components.url else { throw APIError(message: "请求地址无效") }
        var urlRequest = URLRequest(url: url, timeoutInterval: path == "ai.chat" ? 120 : 25)
        urlRequest.httpMethod = post ? "POST" : "GET"
        urlRequest.setValue(token, forHTTPHeaderField: "x-auth-token")
        if post {
            urlRequest.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            urlRequest.httpBody = try JSONSerialization.data(withJSONObject: ["json": input ?? [:]])
        }
        let (data, response): (Data, URLResponse)
        do { (data, response) = try await URLSession.shared.data(for: urlRequest) }
        catch { throw APIError(message: "无法连接服务器，请检查网络后重试") }
        let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        if let error = root?["error"] as? [String: Any] {
            let json = (error["json"] as? [String: Any]) ?? error
            throw APIError(message: json["message"] as? String ?? "操作失败，请稍后重试")
        }
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            throw APIError(message: "服务器暂时不可用，请稍后重试")
        }
        let result = root?["result"] as? [String: Any]
        let wrapped = result?["data"] as? [String: Any]
        let value = wrapped?["json"]
        return value is NSNull ? nil : value
    }

    func login(employeeId: String, password: String, admin: Bool) async throws -> (String, User) {
        let input = admin ? ["username": employeeId, "password": password] : ["employeeId": employeeId, "password": password]
        let value = try await request(admin ? "auth.adminLogin" : "auth.login", input: input, post: true)
        guard let object = value as? [String: Any], let token = object["token"] as? String,
              let userObject = object["user"] as? [String: Any] else {
            throw APIError(message: "登录返回数据不完整")
        }
        return (token, Self.user(userObject))
    }

    func me() async throws -> User? {
        guard let object = try await request("auth.me", post: false) as? [String: Any] else { return nil }
        return Self.user(object)
    }

    func listCourses() async throws -> [Course] {
        let array = try await request("course.list", post: false) as? [[String: Any]] ?? []
        return array.map { object in
            Course(
                id: (object["id"] as? NSNumber)?.int64Value ?? 0,
                courseName: object["courseName"] as? String ?? "",
                teacherName: object["teacherName"] as? String ?? "",
                classInfo: object["classInfo"] as? String ?? "",
                room: object["room"] as? String ?? "",
                weekday: object["weekday"] as? String ?? "",
                period: object["period"] as? String ?? "",
                studentCount: (object["studentCount"] as? NSNumber)?.intValue ?? 0,
                weekLabels: object["weekLabels"] as? [String] ?? []
            )
        }
    }

    func getSettings() async throws -> ScheduleSettings {
        let object = try await request("settings.list", post: false) as? [String: Any] ?? [:]
        return ScheduleSettings(
            siteTitle: object["siteTitle"] as? String ?? "明德书院排课管理系统",
            subtitle: object["subtitle"] as? String ?? "实践教学中心",
            noticeText: object["noticeText"] as? String ?? "",
            firstWeekDate: object["firstWeekDate"] as? String ?? ""
        )
    }

    func createCourse(name: String, teacher: String, classInfo: String, rooms: [String], weekdays: [String], periods: [String], weeks: [String], students: Int) async throws -> Int {
        let input: [String: Any] = [
            "courseName": name, "teacherName": teacher, "classInfo": classInfo,
            "rooms": rooms, "weekdays": weekdays, "periods": periods,
            "weekLabels": weeks, "studentCount": students,
        ]
        let object = try await request("course.create", input: input, post: true) as? [String: Any]
        return (object?["count"] as? NSNumber)?.intValue ?? 0
    }

    func updateCourse(_ course: Course, teacherName: String?) async throws {
        var input: [String: Any] = [
            "id": course.id, "courseName": course.courseName, "classInfo": course.classInfo,
            "room": course.room, "weekday": course.weekday, "period": course.period,
            "weekLabels": course.weekLabels, "studentCount": course.studentCount,
        ]
        if let teacherName { input["teacherName"] = teacherName }
        _ = try await request("course.update", input: input, post: true)
    }

    func deleteCourse(id: Int64) async throws {
        _ = try await request("course.delete", input: ["id": id], post: true)
    }

    // MARK: - 管理中心

    func listUsers() async throws -> [AdminUser] {
        let array = try await request("admin.listUsers", post: false) as? [[String: Any]] ?? []
        return array.map { object in
            AdminUser(
                id: (object["id"] as? NSNumber)?.int64Value ?? 0,
                name: object["name"] as? String ?? "",
                employeeId: object["employeeId"] as? String ?? "",
                phone: object["phone"] as? String ?? "",
                role: object["role"] as? String ?? "teacher",
                canSchedule: (object["canSchedule"] as? NSNumber)?.intValue ?? 1
            )
        }
    }

    func createUser(name: String, employeeId: String, phone: String, password: String) async throws {
        let input: [String: Any] = ["name": name, "employeeId": employeeId, "phone": phone, "password": password]
        _ = try await request("admin.createUser", input: input, post: true)
    }

    func updateUser(id: Int64, name: String, employeeId: String, phone: String, password: String) async throws {
        var input: [String: Any] = ["id": id, "name": name, "employeeId": employeeId, "phone": phone]
        if !password.isEmpty { input["password"] = password }
        _ = try await request("admin.updateUser", input: input, post: true)
    }

    func deleteUser(id: Int64) async throws {
        _ = try await request("admin.deleteUser", input: ["id": id], post: true)
    }

    func setSchedulePermission(id: Int64, enabled: Bool) async throws {
        _ = try await request("admin.toggleSchedulePermission", input: ["id": id, "canSchedule": enabled ? 1 : 0], post: true)
    }

    func updateSettings(_ settings: ScheduleSettings) async throws {
        let input: [String: Any] = [
            "siteTitle": settings.siteTitle, "subtitle": settings.subtitle,
            "noticeText": settings.noticeText, "firstWeekDate": settings.firstWeekDate,
        ]
        _ = try await request("settings.batchUpdate", input: input, post: true)
    }

    func listBlocked() async throws -> [BlockedRule] {
        let array = try await request("blocked.list", post: false) as? [[String: Any]] ?? []
        return array.map { object in
            BlockedRule(
                id: (object["id"] as? NSNumber)?.int64Value ?? 0,
                room: object["room"] as? String ?? "",
                weekday: object["weekday"] as? String ?? "",
                period: object["period"] as? String ?? "",
                weekLabels: object["weekLabels"] as? [String] ?? []
            )
        }
    }

    func createBlocked(rooms: [String], weekdays: [String], periods: [String], weeks: [String]) async throws -> Int {
        let input: [String: Any] = ["rooms": rooms, "weekdays": weekdays, "periods": periods, "weekLabels": weeks]
        let object = try await request("blocked.create", input: input, post: true) as? [String: Any]
        return (object?["count"] as? NSNumber)?.intValue ?? 0
    }

    func deleteBlocked(id: Int64) async throws {
        _ = try await request("blocked.delete", input: ["id": id], post: true)
    }

    func clearBlocked() async throws {
        _ = try await request("blocked.clearAll", input: [:], post: true)
    }

    func listSummary() async throws -> [SummaryItem] {
        let array = try await request("summary.list", post: false) as? [[String: Any]] ?? []
        return array.map { object in
            SummaryItem(
                teacherName: object["teacherName"] as? String ?? "",
                courseName: object["courseName"] as? String ?? "",
                classInfo: object["classInfo"] as? String ?? "",
                weekRange: object["weekRange"] as? String ?? "",
                headCount: (object["headCount"] as? NSNumber)?.intValue ?? 0,
                studentCount: (object["studentCount"] as? NSNumber)?.intValue ?? 0,
                hours: (object["hours"] as? NSNumber)?.intValue ?? 0,
                personHours: (object["personHours"] as? NSNumber)?.intValue ?? 0,
                phone: object["phone"] as? String ?? ""
            )
        }
    }

    func downloadBackup() async throws -> [String: Any] {
        guard let object = try await request("backup.download", post: false) as? [String: Any] else {
            throw APIError(message: "备份数据为空")
        }
        return object
    }

    func restoreBackup(_ backup: [String: Any]) async throws {
        _ = try await request("backup.restore", input: backup, post: true)
    }

    func clearAllCourses() async throws {
        _ = try await request("admin.clearAllCourses", input: [:], post: true)
    }

    // MARK: - AI 排课助手

    func aiChat(message: String, history: [[String: Any]], state: [String: Any]) async throws -> [String: Any] {
        let input: [String: Any] = ["message": message, "history": history, "state": state]
        return try await request("ai.chat", input: input, post: true) as? [String: Any] ?? [:]
    }

    func confirmAiCreate(_ draft: [String: Any]) async throws -> Int {
        let object = try await request("course.create", input: draft, post: true) as? [String: Any]
        return (object?["count"] as? NSNumber)?.intValue ?? 0
    }

    func confirmAiUpdate(_ draft: [String: Any]) async throws -> Int {
        var input = draft["changes"] as? [String: Any] ?? [:]
        input["ids"] = draft["ids"] as? [Any] ?? []
        let object = try await request("course.updateMany", input: input, post: true) as? [String: Any]
        return (object?["count"] as? NSNumber)?.intValue ?? 0
    }

    func transcribeAudio(fileURL: URL) async throws -> String {
        guard let url = URL(string: baseURL + "/api/ai/transcribe") else {
            throw APIError(message: "语音识别地址无效")
        }
        let boundary = "----MingDeVoice\(UUID().uuidString)"
        var urlRequest = URLRequest(url: url, timeoutInterval: 120)
        urlRequest.httpMethod = "POST"
        urlRequest.setValue(token, forHTTPHeaderField: "x-auth-token")
        urlRequest.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        var body = Data()
        body.append(Data("--\(boundary)\r\nContent-Disposition: form-data; name=\"file\"; filename=\"voice.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n".utf8))
        body.append(try Data(contentsOf: fileURL))
        body.append(Data("\r\n--\(boundary)--\r\n".utf8))
        urlRequest.httpBody = body
        let (data, response): (Data, URLResponse)
        do { (data, response) = try await URLSession.shared.data(for: urlRequest) }
        catch { throw APIError(message: "语音识别连接失败，请检查网络后重试") }
        let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            throw APIError(message: object?["error"] as? String ?? "语音识别服务暂时不可用")
        }
        let text = (object?["text"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { throw APIError(message: "语音识别未完成，请重试或直接输入文字") }
        return text
    }

    private static func user(_ object: [String: Any]) -> User {
        User(
            id: (object["id"] as? NSNumber)?.int64Value ?? 0,
            name: object["name"] as? String ?? "",
            employeeId: object["employeeId"] as? String ?? "",
            role: object["role"] as? String ?? "teacher",
            canSchedule: (object["canSchedule"] as? NSNumber)?.intValue ?? 1
        )
    }
}
