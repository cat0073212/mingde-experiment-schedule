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

struct MyCoursesView: View {
    @EnvironmentObject private var store: AppStore
    @Binding var profilePath: [ProfileDestination]
    @State private var query = ""
    @State private var sheet: MySheet?

    private var visibleCourses: [Course] {
        guard let user = store.user else { return [] }
        let base = store.courses.filter { user.isAdmin || $0.teacherName == user.name }
        let keyword = query.trimmingCharacters(in: .whitespacesAndNewlines)
        return base.filter { course in
            keyword.isEmpty || course.courseName.localizedCaseInsensitiveContains(keyword)
                || course.classInfo.localizedCaseInsensitiveContains(keyword)
                || (user.isAdmin && course.teacherName.localizedCaseInsensitiveContains(keyword))
        }.sorted { lhs, rhs in
            let leftDay = ScheduleConstants.weekdays.firstIndex(of: lhs.weekday) ?? 99
            let rightDay = ScheduleConstants.weekdays.firstIndex(of: rhs.weekday) ?? 99
            if leftDay != rightDay { return leftDay < rightDay }
            let leftPeriod = ScheduleConstants.periods.firstIndex(of: lhs.period) ?? 99
            let rightPeriod = ScheduleConstants.periods.firstIndex(of: rhs.period) ?? 99
            return leftPeriod == rightPeriod ? lhs.courseName < rhs.courseName : leftPeriod < rightPeriod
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
                            NavigationLink(value: ProfileDestination.settings) {
                                Image(systemName: "gearshape")
                                    .mdFont(size: 20, weight: .medium)
                                    .foregroundStyle(Color.primary)
                                    .frame(width: 40, height: 40)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("设置")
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
                            ForEach(visibleCourses) { course in
                                Button { sheet = .detail(course) } label: {
                                    CourseRow(course: course, showTeacher: store.user?.isAdmin == true)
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
                        CourseDetailView(course: course, onEdit: { sheet = .edit(course) })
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
                Picker("字体大小", selection: $fontScale) {
                    Text("较小 90%").tag(0.9)
                    Text("标准 100%").tag(1.0)
                    Text("较大 115%").tag(1.15)
                }
                .pickerStyle(.inline)
                .labelsHidden()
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
