import SwiftUI
import UniformTypeIdentifiers

struct AdminView: View {
    @EnvironmentObject private var store: AppStore
    @State private var section = 0
    private let tabs = ["系统设置", "用户管理", "禁排管理", "课程汇总", "备份恢复"]

    var body: some View {
        VStack(spacing: 0) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 7) {
                    ForEach(tabs.indices, id: \.self) { index in
                        ChoiceChip(title: tabs[index], selected: section == index, compact: true) {
                            section = index
                        }
                        .frame(width: 82)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
            }
            .background(Color.mdSurface)
            Divider()
            Group {
                switch section {
                case 0: AdminSettingsPanel(initial: store.settings, onChanged: refresh)
                case 1: AdminUsersPanel()
                case 2: AdminBlockedPanel(onChanged: refresh)
                case 3: AdminSummaryPanel()
                default: AdminBackupPanel(onChanged: refresh)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Color.mdBackground.ignoresSafeArea())
        .navigationTitle("管理中心")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func refresh() {
        Task { await store.refresh() }
    }
}

private struct AdminSettingsPanel: View {
    let initial: ScheduleSettings
    let onChanged: () -> Void
    @State private var settings: ScheduleSettings
    @State private var busy = false
    @State private var message: String?
    @State private var error: String?

    init(initial: ScheduleSettings, onChanged: @escaping () -> Void) {
        self.initial = initial
        self.onChanged = onChanged
        _settings = State(initialValue: initial)
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                AdminCard(title: "界面信息") {
                    AdminField(title: "系统标题", text: $settings.siteTitle)
                    AdminField(title: "副标题", text: $settings.subtitle)
                    Text("排课须知（所有用户可见）")
                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    TextEditor(text: $settings.noticeText)
                        .frame(minHeight: 140)
                        .padding(7)
                        .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 9))
                    AdminField(title: "第一周周一日期（YYYY-MM-DD）", text: $settings.firstWeekDate)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    AdminMessage(message: message, error: error)
                    Button(action: save) {
                        HStack {
                            if busy { ProgressView().tint(.white) }
                            Text(busy ? "保存中…" : "保存设置")
                        }
                        .frame(maxWidth: .infinity).frame(height: 44)
                    }
                    .buttonStyle(.borderedProminent).tint(.mdBlue).disabled(busy)
                }
            }
            .padding(14)
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private func save() {
        message = nil
        error = nil
        let title = settings.siteTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        let firstWeek = settings.firstWeekDate.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty else { error = "系统标题不能为空"; return }
        if !firstWeek.isEmpty && !Self.validDate(firstWeek) {
            error = "第一周日期格式应为 YYYY-MM-DD"
            return
        }
        settings.siteTitle = title
        settings.subtitle = settings.subtitle.trimmingCharacters(in: .whitespacesAndNewlines)
        settings.firstWeekDate = firstWeek
        busy = true
        Task {
            do {
                try await APIClient.shared.updateSettings(settings)
                message = "设置已保存并同步到所有终端"
                onChanged()
            } catch { self.error = error.localizedDescription }
            busy = false
        }
    }

    private static func validDate(_ value: String) -> Bool {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.isLenient = false
        guard let date = formatter.date(from: value) else { return false }
        return formatter.string(from: date) == value
    }
}

private enum UserEditorTarget: Identifiable {
    case add
    case edit(AdminUser)

    var id: String {
        switch self {
        case .add: return "add"
        case .edit(let user): return "edit-\(user.id)"
        }
    }

    var user: AdminUser? {
        if case .edit(let user) = self { return user }
        return nil
    }
}

private struct AdminUsersPanel: View {
    @State private var users: [AdminUser] = []
    @State private var loading = true
    @State private var busy = false
    @State private var message: String?
    @State private var error: String?
    @State private var editor: UserEditorTarget?
    @State private var deleting: AdminUser?

    var body: some View {
        List {
            Section {
                HStack {
                    Text("共 \(users.count) 个账号").foregroundStyle(Color.secondary)
                    Spacer()
                    Button { Task { await load() } } label: { Image(systemName: "arrow.clockwise") }
                        .disabled(loading || busy)
                    Button("添加用户", systemImage: "plus") { editor = .add }
                }
                AdminMessage(message: message, error: error)
            }
            if loading {
                Section { HStack { ProgressView(); Text("正在加载用户…") } }
            } else {
                Section {
                    ForEach(users) { user in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(user.name + (user.isAdmin ? "（管理员）" : "")).mdFont(size: 17, weight: .semibold)
                                    Text("\(user.employeeId) · \(user.phone.isEmpty ? "未填手机号" : user.phone)")
                                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                                }
                                Spacer()
                                Button { editor = .edit(user) } label: { Image(systemName: "square.and.pencil") }
                                    .accessibilityLabel("编辑\(user.name)")
                                if !user.isAdmin {
                                    Button(role: .destructive) { deleting = user } label: { Image(systemName: "trash") }
                                        .accessibilityLabel("删除\(user.name)")
                                }
                            }
                            if !user.isAdmin {
                                Toggle("允许手机及电脑端排课", isOn: Binding(
                                    get: { user.canSchedule == 1 },
                                    set: { enabled in Task { await setPermission(user, enabled: enabled) } }
                                ))
                                .mdFont(size: 15)
                                .disabled(busy)
                            }
                        }
                        .padding(.vertical, 5)
                    }
                }
            }
        }
        .task { await load() }
        .sheet(item: $editor) { target in
            UserEditorView(user: target.user) { result in
                message = result
                error = nil
                Task { await load() }
            }
        }
        .alert(item: $deleting) { user in
            Alert(
                title: Text("删除用户"),
                message: Text("确定删除“\(user.name)（\(user.employeeId)）”吗？此操作不可撤销，已有课程不会被自动删除。"),
                primaryButton: .destructive(Text("确认删除")) { Task { await delete(user) } },
                secondaryButton: .cancel()
            )
        }
    }

    private func load() async {
        loading = true
        defer { loading = false }
        do {
            users = try await APIClient.shared.listUsers()
            error = nil
        } catch { self.error = error.localizedDescription }
    }

    private func setPermission(_ user: AdminUser, enabled: Bool) async {
        busy = true
        do {
            try await APIClient.shared.setSchedulePermission(id: user.id, enabled: enabled)
            message = enabled ? "已开启 \(user.name) 的排课权限" : "已关闭 \(user.name) 的排课权限"
            error = nil
            await load()
        } catch { self.error = error.localizedDescription }
        busy = false
    }

    private func delete(_ user: AdminUser) async {
        busy = true
        do {
            try await APIClient.shared.deleteUser(id: user.id)
            message = "用户已删除"
            error = nil
            await load()
        } catch { self.error = error.localizedDescription }
        busy = false
    }
}

private struct UserEditorView: View {
    @Environment(\.dismiss) private var dismiss
    let user: AdminUser?
    let onSaved: (String) -> Void
    @State private var name: String
    @State private var employeeId: String
    @State private var phone: String
    @State private var password = ""
    @State private var busy = false
    @State private var error: String?

    init(user: AdminUser?, onSaved: @escaping (String) -> Void) {
        self.user = user
        self.onSaved = onSaved
        _name = State(initialValue: user?.name ?? "")
        _employeeId = State(initialValue: user?.employeeId ?? "")
        _phone = State(initialValue: user?.phone ?? "")
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("账号资料") {
                    TextField("姓名", text: $name)
                    TextField("工号（数字）", text: $employeeId)
                        .keyboardType(.numberPad)
                        .onChange(of: employeeId) { value in employeeId = String(value.filter(\.isNumber)) }
                    TextField("手机号（11位）", text: $phone)
                        .keyboardType(.numberPad)
                        .onChange(of: phone) { value in phone = String(value.filter(\.isNumber).prefix(11)) }
                    SecureField(user == nil ? "密码（至少4位）" : "重置密码（留空则不修改）", text: $password)
                }
                if let error { Section { Text(error).foregroundStyle(Color.mdExam) } }
            }
            .navigationTitle(user == nil ? "添加用户" : "编辑用户")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() }.disabled(busy) }
                ToolbarItem(placement: .confirmationAction) { Button(busy ? "保存中…" : "保存", action: save).disabled(busy) }
            }
        }
    }

    private func save() {
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedEmployee = employeeId.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmedName.isEmpty { error = "请输入姓名"; return }
        if trimmedEmployee.isEmpty { error = "请输入工号"; return }
        if phone.count != 11 { error = "手机号必须为11位数字"; return }
        if (user == nil || !password.isEmpty) && password.count < 4 { error = "密码至少4位"; return }
        error = nil
        busy = true
        Task {
            do {
                if let user {
                    try await APIClient.shared.updateUser(id: user.id, name: trimmedName, employeeId: trimmedEmployee, phone: phone, password: password)
                } else {
                    try await APIClient.shared.createUser(name: trimmedName, employeeId: trimmedEmployee, phone: phone, password: password)
                }
                onSaved(user == nil ? "用户创建成功" : "用户信息已更新")
                dismiss()
            } catch { self.error = error.localizedDescription; busy = false }
        }
    }
}

private struct AdminBlockedPanel: View {
    let onChanged: () -> Void
    @State private var rules: [BlockedRule] = []
    @State private var rooms: Set<String> = []
    @State private var weekdays: Set<String> = []
    @State private var periods: Set<String> = []
    @State private var weeks: Set<String> = []
    @State private var loading = true
    @State private var busy = false
    @State private var message: String?
    @State private var error: String?
    @State private var confirmingClear = false

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                AdminCard(title: "添加禁止排课条件") {
                    Text("所选组合将禁止教师排课；管理员仍可排课。机房、星期、节次和周次均可多选。")
                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    BlockSelector(title: "机房", options: ScheduleConstants.rooms, labels: ScheduleConstants.rooms, selected: $rooms)
                    BlockSelector(title: "星期", options: ScheduleConstants.weekdays, labels: ScheduleConstants.weekdayShort, selected: $weekdays)
                    BlockSelector(title: "节次", options: ScheduleConstants.periods, labels: ScheduleConstants.periodShort, selected: $periods)
                    BlockSelector(title: "周次", options: ScheduleConstants.weeks.map { "第\($0)周" }, labels: ScheduleConstants.weeks.map(String.init), selected: $weeks)
                    AdminMessage(message: message, error: error)
                    Button(action: create) {
                        Text(busy ? "处理中…" : "添加禁排规则")
                            .frame(maxWidth: .infinity).frame(height: 42)
                    }
                    .buttonStyle(.borderedProminent).tint(.mdExam).disabled(busy)
                }

                AdminCard(title: "已设置 \(rules.count) 条") {
                    HStack {
                        Button("刷新") { Task { await load() } }.disabled(loading || busy)
                        Spacer()
                        if !rules.isEmpty {
                            Button("清空全部", role: .destructive) { confirmingClear = true }.disabled(busy)
                        }
                    }
                    if loading {
                        HStack { ProgressView(); Text("正在加载禁排规则…") }
                    } else if rules.isEmpty {
                        Text("暂无禁排规则").mdFont(size: 15).foregroundStyle(Color.secondary)
                    } else {
                        ForEach(rules) { rule in
                            HStack(alignment: .top) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("\(rule.room) · \(rule.weekday) · \(shortPeriod(rule.period))")
                                        .mdFont(size: 15, weight: .bold)
                                    Text(sortedWeeks(rule.weekLabels).joined(separator: "、"))
                                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                                }
                                Spacer()
                                Button(role: .destructive) { Task { await remove(rule) } } label: {
                                    Image(systemName: "trash")
                                }
                                .disabled(busy)
                                .accessibilityLabel("删除禁排规则")
                            }
                            .padding(10)
                            .background(Color.mdExam.opacity(0.045), in: RoundedRectangle(cornerRadius: 9))
                        }
                    }
                }
            }
            .padding(12)
        }
        .task { await load() }
        .confirmationDialog("确定删除全部禁排规则吗？", isPresented: $confirmingClear, titleVisibility: .visible) {
            Button("确认清空", role: .destructive) { Task { await clear() } }
            Button("取消", role: .cancel) {}
        }
    }

    private func load() async {
        loading = true
        defer { loading = false }
        do {
            rules = try await APIClient.shared.listBlocked()
            error = nil
        } catch { self.error = error.localizedDescription }
    }

    private func create() {
        message = nil
        error = nil
        guard !rooms.isEmpty, !weekdays.isEmpty, !periods.isEmpty, !weeks.isEmpty else {
            error = "机房、星期、节次和周次均需至少选择一项"
            return
        }
        busy = true
        Task {
            do {
                let count = try await APIClient.shared.createBlocked(
                    rooms: ordered(rooms, options: ScheduleConstants.rooms),
                    weekdays: ordered(weekdays, options: ScheduleConstants.weekdays),
                    periods: ordered(periods, options: ScheduleConstants.periods),
                    weeks: sortedWeeks(Array(weeks))
                )
                message = "已添加 \(count) 条禁排规则"
                rooms = []; weekdays = []; periods = []; weeks = []
                await load()
                onChanged()
            } catch { self.error = error.localizedDescription }
            busy = false
        }
    }

    private func remove(_ rule: BlockedRule) async {
        busy = true
        do {
            try await APIClient.shared.deleteBlocked(id: rule.id)
            message = "禁排规则已删除"
            await load()
            onChanged()
        } catch { self.error = error.localizedDescription }
        busy = false
    }

    private func clear() async {
        busy = true
        do {
            try await APIClient.shared.clearBlocked()
            message = "已清空禁排规则"
            await load()
            onChanged()
        } catch { self.error = error.localizedDescription }
        busy = false
    }

    private func ordered(_ values: Set<String>, options: [String]) -> [String] {
        options.filter { values.contains($0) }
    }

    private func sortedWeeks(_ values: [String]) -> [String] {
        values.sorted { ScheduleConstants.weekNumber($0) < ScheduleConstants.weekNumber($1) }
    }

    private func shortPeriod(_ value: String) -> String {
        let index = ScheduleConstants.periods.firstIndex(of: value) ?? 0
        return ScheduleConstants.periodShort[index]
    }
}

private struct BlockSelector: View {
    let title: String
    let options: [String]
    let labels: [String]
    @Binding var selected: Set<String>

    var body: some View {
        VStack(alignment: .leading, spacing: 7) {
            HStack {
                Text("\(title)（已选\(selected.count)项）").mdFont(size: 12).foregroundStyle(Color.secondary)
                Spacer()
                Button("全选") { selected = Set(options) }.mdFont(size: 12)
                Button("清空") { selected = [] }.mdFont(size: 12)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 4), spacing: 6) {
                ForEach(options.indices, id: \.self) { index in
                    let value = options[index]
                    ChoiceChip(title: labels[index], selected: selected.contains(value), compact: true) {
                        if selected.contains(value) { selected.remove(value) } else { selected.insert(value) }
                    }
                }
            }
        }
    }
}

private struct AdminSummaryPanel: View {
    @State private var rows: [SummaryItem] = []
    @State private var loading = true
    @State private var error: String?

    var body: some View {
        List {
            Section {
                Text("按教师与课程汇总 · 共 \(rows.count) 个课头组合")
                    .mdFont(size: 15).foregroundStyle(Color.secondary)
                if let error { Text(error).foregroundStyle(Color.mdExam) }
            }
            if loading {
                Section { HStack { ProgressView(); Text("正在汇总课程…") } }
            } else if rows.isEmpty {
                Section { EmptyState(title: "暂无课程汇总", detail: "添加课程后会在这里显示") }
            } else {
                Section {
                    ForEach(rows) { row in
                        VStack(alignment: .leading, spacing: 6) {
                            Text(row.courseName).mdFont(size: 17, weight: .semibold)
                            Text("\(row.teacherName) · \(row.classInfo)").mdFont(size: 15).foregroundStyle(Color.mdBlue)
                            Text("周次：\(row.weekRange)").mdFont(size: 12).foregroundStyle(Color.secondary)
                            Text("课头 \(row.headCount) · 人数 \(row.studentCount) · 学时 \(row.hours) · 人时 \(row.personHours)")
                                .mdFont(size: 12)
                            if !row.phone.isEmpty {
                                Text("联系电话：\(row.phone)").mdFont(size: 11).foregroundStyle(Color.secondary)
                            }
                        }
                        .padding(.vertical, 6)
                    }
                }
            }
        }
        .task { await load() }
        .refreshable { await load() }
    }

    private func load() async {
        loading = true
        defer { loading = false }
        do {
            rows = try await APIClient.shared.listSummary()
            error = nil
        } catch { self.error = error.localizedDescription }
    }
}

private struct AdminBackupPanel: View {
    @EnvironmentObject private var store: AppStore
    let onChanged: () -> Void
    @State private var busy = false
    @State private var message: String?
    @State private var error: String?
    @State private var exportURL: URL?
    @State private var importing = false
    @State private var backup: [String: Any]?
    @State private var confirmed = false
    @State private var restored = false
    @State private var confirmingClear = false

    var body: some View {
        ScrollView {
            if restored {
                AdminCard(title: "恢复完成") {
                    Text("课表、用户、设置和禁排规则已替换。请重新登录，以最新权限继续使用。")
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Button("重新登录") { store.logout() }
                        .buttonStyle(.borderedProminent).tint(.mdBlue)
                }
                .padding(14)
            } else {
                VStack(spacing: 14) {
                    Label("备份包含用户资料及密码哈希，请妥善保管，不要上传到公开群组或不可信平台。", systemImage: "exclamationmark.triangle.fill")
                        .mdFont(size: 12).foregroundStyle(Color.primary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .background(Color.orange.opacity(0.12), in: RoundedRectangle(cornerRadius: 11))

                    AdminCard(title: "导出完整备份") {
                        Text("包含用户、课程、周次、界面设置及禁排规则。")
                            .mdFont(size: 12).foregroundStyle(Color.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Button(action: exportBackup) {
                            Text(busy ? "处理中…" : "生成完整备份")
                                .frame(maxWidth: .infinity).frame(height: 42)
                        }
                        .buttonStyle(.borderedProminent).tint(.mdBlue).disabled(busy)
                        if let exportURL {
                            ShareLink(item: exportURL) {
                                Label("分享或保存备份 JSON", systemImage: "square.and.arrow.up")
                                    .frame(maxWidth: .infinity).frame(height: 40)
                            }
                            .buttonStyle(.bordered)
                        }
                    }

                    AdminCard(title: "从备份恢复") {
                        Button("选择完整备份 JSON 文件") { importing = true }
                            .buttonStyle(.bordered).disabled(busy)
                        if let backup {
                            let content = backup["data"] as? [String: Any]
                            Text("备份内容：用户 \(count(content?["users"]))，课程 \(count(content?["courses"]))，设置 \(count(content?["settings"]))，禁排规则 \(count(content?["blockedSlots"]))")
                                .mdFont(size: 12).foregroundStyle(Color.secondary)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            Toggle("我确认覆盖当前系统中的全部对应数据", isOn: $confirmed)
                                .mdFont(size: 12).foregroundStyle(Color.mdExam)
                            Button(action: restore) {
                                Text(busy ? "正在恢复，请勿关闭…" : "确认覆盖并恢复")
                                    .frame(maxWidth: .infinity).frame(height: 42)
                            }
                            .buttonStyle(.borderedProminent).tint(.mdExam).disabled(!confirmed || busy)
                        }
                    }

                    AdminCard(title: "危险操作") {
                        Text("清空全部课程只删除课程及课程周次，不删除用户、设置和禁排规则。")
                            .mdFont(size: 12).foregroundStyle(Color.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Button("清空全部课程", role: .destructive) { confirmingClear = true }
                            .buttonStyle(.bordered).disabled(busy)
                    }
                    AdminMessage(message: message, error: error)
                }
                .padding(14)
            }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText]) { result in
            importBackup(result)
        }
        .confirmationDialog("此操作不可撤销，将删除所有教师的全部课程。建议先导出完整备份。", isPresented: $confirmingClear, titleVisibility: .visible) {
            Button("确认清空全部课程", role: .destructive) { Task { await clearCourses() } }
            Button("取消", role: .cancel) {}
        }
    }

    private func exportBackup() {
        busy = true
        error = nil
        message = nil
        Task {
            do {
                let object = try await APIClient.shared.downloadBackup()
                guard JSONSerialization.isValidJSONObject(object) else { throw APIError(message: "备份数据格式不正确") }
                let data = try JSONSerialization.data(withJSONObject: object, options: [.prettyPrinted])
                let url = FileManager.default.temporaryDirectory.appendingPathComponent("明德实验排课完整备份-\(UUID().uuidString).json")
                try data.write(to: url, options: .atomic)
                exportURL = url
                message = "完整备份已生成，请点击分享或保存"
            } catch { self.error = error.localizedDescription }
            busy = false
        }
    }

    private func importBackup(_ result: Result<URL, Error>) {
        error = nil
        message = nil
        backup = nil
        confirmed = false
        do {
            let url = try result.get()
            let accessing = url.startAccessingSecurityScopedResource()
            defer { if accessing { url.stopAccessingSecurityScopedResource() } }
            let data = try Data(contentsOf: url, options: .mappedIfSafe)
            guard data.count <= 50 * 1024 * 1024 else { throw APIError(message: "备份文件超过 50MB") }
            guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any],
                  object["format"] != nil, object["data"] != nil else {
                throw APIError(message: "不是本系统的完整备份文件")
            }
            backup = object
        } catch { self.error = error.localizedDescription }
    }

    private func restore() {
        guard let backup, confirmed else { return }
        busy = true
        error = nil
        Task {
            do {
                try await APIClient.shared.restoreBackup(backup)
                restored = true
            } catch { self.error = error.localizedDescription }
            busy = false
        }
    }

    private func clearCourses() async {
        busy = true
        do {
            try await APIClient.shared.clearAllCourses()
            message = "全部课程已清空"
            error = nil
            onChanged()
        } catch { self.error = error.localizedDescription }
        busy = false
    }

    private func count(_ value: Any?) -> Int {
        (value as? [Any])?.count ?? 0
    }
}

private struct AdminCard<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).mdFont(size: 17, weight: .semibold)
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

private struct AdminField: View {
    let title: String
    @Binding var text: String

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).mdFont(size: 12).foregroundStyle(Color.secondary)
            TextField(title, text: $text)
                .padding(11)
                .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 9))
        }
    }
}

private struct AdminMessage: View {
    let message: String?
    let error: String?

    var body: some View {
        if let message {
            Text(message).mdFont(size: 12).foregroundStyle(Color.mdBlue)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        if let error {
            Text(error).mdFont(size: 12).foregroundStyle(Color.mdExam)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}
