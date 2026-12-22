import SwiftUI

enum ProfileDestination: Hashable {
    case settings
    case admin
    case help
    case about
}

private enum MySheet: Identifiable {
    case detail(Course)
    case edit(Course)
    var id: String {
        switch self {
        case .detail(let course): return "detail-\(course.id)"
        case .edit(let course): return "edit-\(course.id)"
        }
    }
}

struct MergedCourse: Identifiable {
    let display: Course
    let source: Course
    let records: [Course]
    var id: Int64 { source.id }
}

struct RoomEditPlan {
    let updates: [Course]
    let additions: [String]
    let deletions: [Course]
}

func planRoomEdits(originalRecords: [Course], selectedRooms: [String]) -> RoomEditPlan {
    let selected = selectedRooms.reduce(into: [String]()) { result, room in
        if !result.contains(room) { result.append(room) }
    }
    let originalRooms = Set(originalRecords.map(\.room))
    return RoomEditPlan(
        updates: originalRecords.filter { selected.contains($0.room) },
        additions: selected.filter { !originalRooms.contains($0) },
        deletions: originalRecords.filter { !selected.contains($0.room) }
    )
}

private struct CourseMergeKey: Hashable {
    let teacherName: String
    let courseName: String
    let classInfo: String
    let weekday: String
    let period: String
}

func mergeCoursesForDisplay(_ courses: [Course]) -> [MergedCourse] {
    var order: [CourseMergeKey] = []
    var groups: [CourseMergeKey: [Course]] = [:]
    courses.forEach { course in
        let key = CourseMergeKey(
            teacherName: course.teacherName, courseName: course.courseName,
            classInfo: course.classInfo, weekday: course.weekday, period: course.period
        )
        if groups[key] == nil { order.append(key) }
        groups[key, default: []].append(course)
    }
    return order.compactMap { key in
        guard let records = groups[key], let source = records.first else { return nil }
        let rooms = records.map(\.room).filter { !$0.isEmpty }.reduce(into: [String]()) { result, room in
            if !result.contains(room) { result.append(room) }
        }
        let weeks = records.flatMap(\.weekLabels).reduce(into: [String]()) { result, week in
            if !result.contains(week) { result.append(week) }
        }.sorted { ScheduleConstants.weekNumber($0) < ScheduleConstants.weekNumber($1) }
        var display = source
        display.room = rooms.joined(separator: "、")
        display.weekLabels = weeks
        return MergedCourse(display: display, source: source, records: records)
    }
}

struct MyCoursesView: View {
    @EnvironmentObject private var store: AppStore
    @Binding var profilePath: [ProfileDestination]
    @State private var query = ""
    @State private var sheet: MySheet?

    private var visibleCourses: [MergedCourse] {
        guard let user = store.user else { return [] }
        let base = mergeCoursesForDisplay(store.courses.filter { user.isAdmin || $0.teacherName == user.name })
        let keyword = query.trimmingCharacters(in: .whitespacesAndNewlines)
        return base.filter { item in
            let course = item.display
            return keyword.isEmpty || course.courseName.localizedCaseInsensitiveContains(keyword)
                || course.classInfo.localizedCaseInsensitiveContains(keyword)
                || (user.isAdmin && course.teacherName.localizedCaseInsensitiveContains(keyword))
        }.sorted { lhs, rhs in
            let leftDay = ScheduleConstants.weekdays.firstIndex(of: lhs.display.weekday) ?? 99
            let rightDay = ScheduleConstants.weekdays.firstIndex(of: rhs.display.weekday) ?? 99
            if leftDay != rightDay { return leftDay < rightDay }
            let leftPeriod = ScheduleConstants.periods.firstIndex(of: lhs.display.period) ?? 99
            let rightPeriod = ScheduleConstants.periods.firstIndex(of: rhs.display.period) ?? 99
            return leftPeriod == rightPeriod ? lhs.display.courseName < rhs.display.courseName : leftPeriod < rightPeriod
        }
    }

    var body: some View {
        NavigationStack(path: $profilePath) {
            VStack(spacing: 0) {
                AppHeader(
                    title: store.user?.isAdmin == true ? "全部课程" : "我的课程",
                    subtitle: "\(store.user?.name ?? "") · \(store.user?.employeeId ?? "")"
                ) { EmptyView() }

                List {
                    Section {
                        HStack(spacing: 13) {
                            Image(systemName: store.user?.isAdmin == true ? "person.badge.shield.checkmark.fill" : "person.circle.fill")
                                .mdFont(size: 42).foregroundStyle(Color.mdBlue)
                            VStack(alignment: .leading, spacing: 4) {
                                Text(store.user?.name ?? "").mdFont(size: 20, weight: .bold)
                                let role = store.user?.isAdmin == true ? "管理员" : (store.user?.isAssistant == true ? "课程助理" : "教师")
                                Text("\(role) · 工号 \(store.user?.employeeId ?? "")")
                                    .mdFont(size: 12).foregroundStyle(Color.secondary)
                            }
                            Spacer(minLength: 8)
                            HStack(spacing: 8) {
                                Image(systemName: "gearshape")
                                    .mdFont(size: 20, weight: .medium)
                                    .foregroundStyle(Color.primary)
                                    .frame(width: 32, height: 40)
                                Image(systemName: "chevron.right")
                                    .mdFont(size: 14, weight: .semibold)
                                    .foregroundStyle(Color.secondary)
                            }
                            .frame(height: 40)
                            .contentShape(Rectangle())
                            .onTapGesture { profilePath.append(.settings) }
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel("设置")
                            .accessibilityAddTraits(.isButton)
                        }
                        .padding(.vertical, 5)
                        if store.user?.isAdmin != true && store.user?.canSchedule != 1 {
                            Label("您的排课权限已被管理员关闭，当前仅可查看课表", systemImage: "eye")
                                .mdFont(size: 12).foregroundStyle(.orange)
                        }
                    }

                    if store.user?.isAdmin == true {
                        Section {
                            NavigationLink(value: ProfileDestination.admin) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Label("进入管理中心", systemImage: "person.badge.shield.checkmark")
                                        .mdFont(size: 17, weight: .semibold).foregroundStyle(Color.mdBlue)
                                    Text("设置 · 用户 · 禁排 · 汇总 · 备份")
                                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                                }
                                .padding(.vertical, 5)
                            }
                        }
                    }

                    Section {
                        HStack(spacing: 9) {
                            Image(systemName: "magnifyingglass").foregroundStyle(Color.secondary)
                            TextField(store.user?.isAdmin == true ? "搜索全部课程、教师或班级" : "搜索我的课程或班级", text: $query)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                            if !query.isEmpty {
                                Button { query = "" } label: {
                                    Image(systemName: "xmark.circle.fill").foregroundStyle(Color.secondary)
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("清空课程搜索")
                            }
                        }
                        .padding(.horizontal, 12)
                        .frame(minHeight: 44)
                        .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 11))
                    }
                    .listRowBackground(Color.clear)

                    Section("\(store.user?.isAdmin == true ? "全部课程" : "我的课程") · 共\(visibleCourses.count)条（含全部周次）") {
                        if visibleCourses.isEmpty {
                            EmptyState(
                                title: query.isEmpty ? "暂无课程" : "没有匹配的课程",
                                detail: query.isEmpty ? "排课成功后会在这里显示" : "请尝试其他课程或班级关键词"
                            )
                            .listRowInsets(EdgeInsets())
                        } else {
                            ForEach(visibleCourses) { item in
                                Button { sheet = .detail(item.source) } label: {
                                    CourseRow(course: item.display, showTeacher: store.user?.isAdmin == true)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    Section {
                        Text("明德实验排课\n明德书院实践教学中心 · 与电脑端数据实时同步")
                            .mdFont(size: 11)
                            .foregroundStyle(Color.secondary)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                    }
                    .listRowBackground(Color.clear)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .background(Color.mdBackground.ignoresSafeArea())
                .refreshable { await store.refresh() }
            }
            .background(Color.mdBackground.ignoresSafeArea())
            .navigationBarHidden(true)
            .navigationDestination(for: ProfileDestination.self) { destination in
                switch destination {
                case .settings: SettingsView()
                case .admin: AdminView()
                case .help: HelpView()
                case .about: AboutView()
                }
            }
            .sheet(item: $sheet) { item in
                NavigationStack {
                    switch item {
                    case .detail(let course):
                        CourseDetailView(course: course, onEdit: {
                            let display = mergeCoursesForDisplay(store.courses).first { merged in
                                merged.records.contains { $0.id == course.id }
                            }?.display ?? course
                            sheet = .edit(display)
                        })
                    case .edit(let course):
                        CourseFormView(editing: course, onSaved: { _ in sheet = nil })
                    }
                }
            }
        }
    }
}

struct SettingsView: View {
    @EnvironmentObject private var store: AppStore
    @AppStorage("appearance") private var appearance = "system"
    @AppStorage("font_scale") private var fontScale = 1.0

    var body: some View {
        List {
            Section("课程提醒") {
                Toggle("每日课程通知", isOn: Binding(
                    get: { store.notificationsEnabled },
                    set: { store.notificationsEnabled = $0 }
                ))
                Text("每天 08:00 提醒当天课程，18:30 提醒次日课程。应用打开并刷新课表后会预排未来 14 天的本地通知。")
                    .mdFont(size: 12).foregroundStyle(Color.secondary)
                Button("打开系统通知设置", systemImage: "bell.badge") {
                    guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
                    UIApplication.shared.open(url)
                }
            }
            Section("外观") {
                Picker("显示模式", selection: $appearance) {
                    Text("跟随系统").tag("system")
                    Text("浅色模式").tag("light")
                    Text("深色模式").tag("dark")
                }
                .pickerStyle(.inline)
                .labelsHidden()
            }
            Section {
                NavigationLink {
                    FontSizeSettingsView()
                } label: {
                    HStack {
                        Label("字体大小", systemImage: "textformat.size")
                        Spacer()
                        Text(MDFontLevels.title(for: fontScale)).foregroundStyle(Color.secondary)
                    }
                }
            }
            Section {
                NavigationLink(value: ProfileDestination.help) { Label("帮助与反馈", systemImage: "questionmark.circle") }
                NavigationLink(value: ProfileDestination.about) { Label("关于", systemImage: "info.circle") }
            }
            Section {
                Button("退出登录", systemImage: "rectangle.portrait.and.arrow.right", role: .destructive) {
                    store.logout()
                }
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("设置")
        .navigationBarTitleDisplayMode(.inline)
    }
}

struct FontSizeSettingsView: View {
    @AppStorage("font_scale") private var fontScale = 1.0
    @State private var level = 2.0

    var body: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 18) {
                Text("预览字体大小")
                    .mdFont(size: 17, weight: .medium)
                    .padding(14)
                    .background(Color.mdBlue.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))
                    .frame(maxWidth: .infinity, alignment: .trailing)
                Text("拖动下面的滑块，可设置字体大小")
                    .mdFont(size: 17)
                    .padding(14)
                    .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text("设置后，课表、课程名称、排课和管理页面中的文字会同步变化。")
                    .mdFont(size: 15)
                    .foregroundStyle(Color.secondary)
                    .padding(14)
                    .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(20)
            Spacer()
            VStack(spacing: 18) {
                HStack {
                    Text("A").mdFont(size: 15)
                    Spacer()
                    Text(MDFontLevels.title(for: fontScale)).foregroundStyle(Color.secondary)
                    Spacer()
                    Text("A").mdFont(size: 25, weight: .medium)
                }
                Slider(value: $level, in: 0...4, step: 1) { editing in
                    if !editing { fontScale = MDFontLevels.values[Int(level)] }
                }
                .onChange(of: level) { newLevel in
                    fontScale = MDFontLevels.values[Int(newLevel)]
                }
                HStack {
                    ForEach(0..<5, id: \.self) { index in
                        Circle()
                            .fill(index == Int(level) ? Color.mdBlue : Color.secondary.opacity(0.28))
                            .frame(width: 5, height: 5)
                        if index < 4 { Spacer() }
                    }
                }
            }
            .padding(22)
            .background(Color.mdSurface)
        }
        .background(Color.mdBackground.ignoresSafeArea())
        .navigationTitle("设置字体大小")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { level = Double(MDFontLevels.nearestIndex(to: fontScale)) }
    }
}

struct AboutView: View {
    private var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0" }
    private var build: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "1" }

    var body: some View {
        List {
            VStack(spacing: 13) {
                Image("BrandIcon").resizable().frame(width: 86, height: 86)
                    .clipShape(RoundedRectangle(cornerRadius: 20))
                Text("明德实验排课").mdFont(size: 22, weight: .bold)
                Text("iOS 版 \(version)（\(build)）").foregroundStyle(Color.secondary)
                Text("明德书院实践教学中心").mdFont(size: 15).foregroundStyle(Color.secondary)
            }
            .frame(maxWidth: .infinity).padding(.vertical, 22)
            Section("当前版本") {
                Label("登录、课表、排调课和课程提醒", systemImage: "checkmark.circle")
                Label("与现有排课系统同步课程数据", systemImage: "arrow.triangle.2.circlepath")
            }
            Section("安装与更新") {
                Text("iOS 安装包需要 Apple 签名。正式签名发布后，将通过 TestFlight 或已登记的 Ad Hoc 设备提供安装与更新。")
                    .mdFont(size: 15).foregroundStyle(Color.secondary)
            }
        }
        .navigationTitle("关于")
        .navigationBarTitleDisplayMode(.inline)
    }
}
