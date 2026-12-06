import SwiftUI

extension QuickCreate: Identifiable {
    var id: String { "\(room)-\(weekday)-\(period)-\(week)" }
}

private enum ScheduleSheet: Identifiable {
    case create(QuickCreate)
    case detail(Course)
    case edit(Course)

    var id: String {
        switch self {
        case .create(let value): return "create-\(value.id)"
        case .detail(let course): return "detail-\(course.id)"
        case .edit(let course): return "edit-\(course.id)"
        }
    }
}

struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @AppStorage("font_scale") private var fontScale = 1.0
    @State private var selectedWeek = 1
    @State private var selectedRoom = "313"
    @State private var activeSheet: ScheduleSheet?
    @State private var noticeOpen = false
    @State private var listMode = false
    @State private var courseQuery = ""

    private var weekLabel: String { "第\(selectedWeek)周" }
    private var currentWeek: Int? { ScheduleConstants.week(on: Date(), firstWeekDate: store.settings.firstWeekDate) }
    private var canSchedule: Bool { store.user?.isAdmin == true || store.user?.canSchedule == 1 }
    private var canQuickCreate: Bool { canSchedule && (selectedRoom != "406" || store.user?.isAdmin == true) }
    private var gridRowHeight: CGFloat { 58 * max(1.0, fontScale) }
    private var todayCourses: [Course] {
        guard let user = store.user else { return [] }
        return ScheduleConstants.courses(
            on: Date(), courses: store.courses, settings: store.settings,
            teacherName: user.showAllTeacherCourses ? nil : user.name
        )
    }
    private var roomCourses: [Course] {
        store.courses.filter { $0.room == selectedRoom && $0.weekLabels.contains(weekLabel) }
    }
    private var listCourses: [Course] {
        let keyword = courseQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        return store.courses.filter { course in
            course.weekLabels.contains(weekLabel) && (keyword.isEmpty || [course.courseName, course.teacherName, course.classInfo, course.room]
                .contains { $0.localizedCaseInsensitiveContains(keyword) })
        }.sorted { lhs, rhs in
            let leftDay = ScheduleConstants.weekdays.firstIndex(of: lhs.weekday) ?? 99
            let rightDay = ScheduleConstants.weekdays.firstIndex(of: rhs.weekday) ?? 99
            if leftDay != rightDay { return leftDay < rightDay }
            let leftPeriod = ScheduleConstants.periods.firstIndex(of: lhs.period) ?? 99
            let rightPeriod = ScheduleConstants.periods.firstIndex(of: rhs.period) ?? 99
            if leftPeriod != rightPeriod { return leftPeriod < rightPeriod }
            return lhs.room < rhs.room
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 6) {
                AppHeader(title: store.settings.siteTitle, subtitle: store.settings.subtitle) {
                    Button { Task { await store.refresh() } } label: {
                        HStack(spacing: 4) {
                            if store.loading { ProgressView() } else { Image(systemName: "arrow.clockwise") }
                            Text("刷新")
                        }
                    }
                    .buttonStyle(.bordered)
                    .controlSize(.small)
                    .disabled(store.loading)
                    .accessibilityLabel("刷新课表")
                }

                noticeSection
                todaySection
                weekSelector
                viewModeSelector

                if listMode {
                    courseList
                } else {
                    roomSelector
                    grid
                    Text("\(selectedRoom)机房 · 第\(selectedWeek)周 · 共\(roomCourses.count)门课" + (canQuickCreate ? "，点空白格可快速排课" : ""))
                        .mdFont(size: 10)
                        .foregroundStyle(Color.secondary)
                        .frame(maxWidth: .infinity, alignment: .center)
                        .padding(.horizontal, 12)
                }
            }
            .padding(.bottom, 4)
            .background(Color.mdBackground.ignoresSafeArea())
            .navigationBarHidden(true)
            .sheet(item: $activeSheet) { item in
                switch item {
                case .create(let prefill):
                    NavigationStack {
                        CourseFormView(prefill: prefill, onSaved: { _ in activeSheet = nil })
                    }
                case .detail(let course):
                    NavigationStack {
                        CourseDetailView(course: course, onEdit: { activeSheet = .edit(course) })
                    }
                case .edit(let course):
                    NavigationStack {
                        CourseFormView(editing: course, onSaved: { _ in activeSheet = nil })
                    }
                }
            }
        }
    }

    private var noticeSection: some View {
        let notice = store.settings.noticeText.trimmingCharacters(in: .whitespacesAndNewlines)
        return Group {
            if !notice.isEmpty {
                VStack(spacing: 0) {
                    Button {
                        withAnimation(.easeInOut(duration: 0.18)) { noticeOpen.toggle() }
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "megaphone.fill")
                            Text("排课须知").fontWeight(.medium)
                            Spacer()
                            Image(systemName: noticeOpen ? "chevron.up" : "chevron.down")
                        }
                        .mdFont(size: 15)
                        .foregroundStyle(Color(red: 0.70, green: 0.33, blue: 0.02))
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .frame(maxWidth: .infinity)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityHint(noticeOpen ? "点击收起排课须知" : "点击展开排课须知")
                    if noticeOpen {
                        Text(notice)
                            .mdFont(size: 12)
                            .lineSpacing(5)
                            .foregroundStyle(Color(red: 0.57, green: 0.25, blue: 0.02))
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.horizontal, 14)
                            .padding(.bottom, 10)
                    }
                }
                .background(Color(red: 1.0, green: 0.984, blue: 0.922), in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.orange.opacity(0.22), lineWidth: 1))
                .padding(.horizontal, 12)
                .layoutPriority(2)
            }
        }
    }

    private var todaySection: some View {
        VStack(spacing: 5) {
            HStack {
                Text(store.user?.showAllTeacherCourses == true ? "今日全体课程" : "今日课程")
                    .mdFont(size: 15, weight: .bold).foregroundStyle(Color.mdBlueDark)
                Text(Date(), format: .dateTime.month().day().weekday())
                    .mdFont(size: 11).foregroundStyle(Color.secondary)
                Spacer()
                Text("共\(todayCourses.count)门").mdFont(size: 11).foregroundStyle(Color.mdBlue)
            }
            if store.loading && store.courses.isEmpty {
                Text("今日课程加载中…").mdFont(size: 12).foregroundStyle(Color.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else if todayCourses.isEmpty {
                Text("今天没有课程安排").mdFont(size: 12).foregroundStyle(Color.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                ScrollView {
                    VStack(spacing: 4) {
                        ForEach(todayCourses) { course in
                            Button { activeSheet = .detail(course) } label: {
                                TodayCourseRow(course: course, showAll: store.user?.showAllTeacherCourses == true)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                .frame(maxHeight: 120)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 7)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.mdBlue.opacity(0.06), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.mdBlue.opacity(0.16), lineWidth: 1))
        .padding(.horizontal, 12)
    }

    private var weekSelector: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(ScheduleConstants.weeks, id: \.self) { week in
                        let label = "第\(week)周"
                        let exam = store.courses.contains { $0.isExam && $0.weekLabels.contains(label) }
                        ScheduleWeekChip(week: week, selected: selectedWeek == week, current: currentWeek == week, exam: exam) {
                            selectedWeek = week
                        }
                        .id(week)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 2)
            }
            .frame(maxWidth: .infinity)
            .frame(height: 36)
            .clipped()
            .task(id: store.settings.firstWeekDate) {
                guard let week = currentWeek else { return }
                selectedWeek = week
                try? await Task.sleep(nanoseconds: 80_000_000)
                guard !Task.isCancelled else { return }
                withAnimation(.easeInOut(duration: 0.25)) {
                    proxy.scrollTo(week, anchor: .leading)
                }
            }
        }
    }

    private var viewModeSelector: some View {
        Picker("课表视图", selection: $listMode) {
            Text("机房课表").tag(false)
            Text("课程列表").tag(true)
        }
        .pickerStyle(.segmented)
        .frame(height: 32)
        .padding(.horizontal, 12)
    }

    private var roomSelector: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 6) {
                ForEach(ScheduleConstants.rooms, id: \.self) { room in
                    let exam = store.courses.contains { $0.isExam && $0.room == room && $0.weekLabels.contains(weekLabel) }
                    ChoiceChip(
                        title: room,
                        subtitle: "\(ScheduleConstants.roomSeats[room] ?? 0)座",
                        selected: selectedRoom == room,
                        exam: exam,
                        compact: true
                    ) { selectedRoom = room }
                    .frame(width: 56, height: 42)
                    .accessibilityLabel("\(room)机房，\(ScheduleConstants.roomSeats[room] ?? 0)座\(exam ? "，考试机房" : "")")
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 2)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 46)
        .clipped()
    }

    private var grid: some View {
        GeometryReader { geometry in
            let dayWidth = max(28, (geometry.size.width - 38) / 7)
            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    Color.clear.frame(width: 38, height: 30)
                    ForEach(ScheduleConstants.weekdayShort.indices, id: \.self) { index in
                        Text(ScheduleConstants.weekdayShort[index])
                            .mdFont(size: 11, weight: .medium)
                            .foregroundStyle(index == ScheduleConstants.weekdayIndex(Date()) ? Color.mdBlue : Color.secondary)
                            .frame(width: dayWidth, height: 30)
                            .background(index == ScheduleConstants.weekdayIndex(Date()) ? Color.mdBlue.opacity(0.08) : Color.mdBackground.opacity(0.45))
                    }
                }
                Divider()
                ScrollView(.vertical, showsIndicators: true) {
                    VStack(spacing: 0) {
                        ForEach(ScheduleConstants.periods.indices, id: \.self) { periodIndex in
                            HStack(spacing: 0) {
                                Text(ScheduleConstants.periodShort[periodIndex])
                                    .mdFont(size: 10)
                                    .multilineTextAlignment(.center)
                                    .foregroundStyle(Color.secondary)
                                    .frame(width: 38, height: gridRowHeight)
                                    .background(Color.mdBackground.opacity(0.45))
                                ForEach(ScheduleConstants.weekdays.indices, id: \.self) { dayIndex in
                                    gridCell(dayIndex: dayIndex, periodIndex: periodIndex, width: dayWidth)
                                }
                            }
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.secondary.opacity(0.16), lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 12))
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, 12)
    }

    private func gridCell(dayIndex: Int, periodIndex: Int, width: CGFloat) -> some View {
        let weekday = ScheduleConstants.weekdays[dayIndex]
        let period = ScheduleConstants.periods[periodIndex]
        let matches = roomCourses.filter { $0.weekday == weekday && $0.period == period }
        let course = matches.first
        let background = course == nil ? Color.mdSurface : (course?.isExam == true ? Color.mdExam.opacity(0.07) : Color.mdBlue.opacity(0.10))
        return Button {
            if let course {
                activeSheet = .detail(course)
            } else if canQuickCreate {
                activeSheet = .create(QuickCreate(room: selectedRoom, weekday: weekday, period: period, week: selectedWeek))
            }
        } label: {
            ZStack {
                background
                if let course {
                    VStack(spacing: 2) {
                        Text(course.courseName)
                            .mdFont(size: 10, weight: .semibold)
                            .lineLimit(3)
                            .minimumScaleFactor(0.85)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(matches.count > 1 ? "\(matches.count)门课程" : course.teacherName)
                            .mdFont(size: 8)
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)
                    }
                    .foregroundStyle(course.isExam ? Color.mdExam : Color.mdBlueDark)
                    .padding(1)
                } else if canQuickCreate {
                    Image(systemName: "plus")
                        .mdFont(size: 12)
                        .foregroundStyle(Color.secondary.opacity(0.28))
                }
            }
            .frame(width: width, height: gridRowHeight)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(course == nil && !canQuickCreate)
        .overlay(Rectangle().stroke(Color.secondary.opacity(0.12), lineWidth: 0.5))
        .accessibilityLabel(course?.courseName ?? (canQuickCreate ? "在\(selectedRoom)机房，\(weekday)，\(ScheduleConstants.periodShort[periodIndex])排课" : "空课位"))
    }

    private var courseList: some View {
        VStack(spacing: 8) {
            HStack(spacing: 9) {
                Image(systemName: "magnifyingglass").foregroundStyle(Color.secondary)
                TextField("搜索课程、教师、班级或机房", text: $courseQuery)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                if !courseQuery.isEmpty {
                    Button { courseQuery = "" } label: { Image(systemName: "xmark.circle.fill") }
                        .foregroundStyle(Color.secondary)
                        .buttonStyle(.plain)
                        .accessibilityLabel("清空课程搜索")
                }
            }
            .padding(.horizontal, 12)
            .frame(height: 42)
            .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 11))
            .padding(.horizontal, 12)

            Text("第\(selectedWeek)周共\(listCourses.count)门课程")
                .mdFont(size: 12).foregroundStyle(Color.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 14)

            List {
                if listCourses.isEmpty {
                    EmptyState(title: "第\(selectedWeek)周暂无课程", detail: "可切换周次或修改搜索关键词")
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                } else {
                    ForEach(listCourses) { course in
                        Button { activeSheet = .detail(course) } label: {
                            CourseRow(course: course, showTeacher: true)
                                .padding(10)
                                .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets(top: 4, leading: 12, bottom: 4, trailing: 12))
                    }
                }
            }
            .listStyle(.plain)
            .scrollContentBackground(.hidden)
            .background(Color.mdBackground)
            .refreshable { await store.refresh() }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }
}

private struct ScheduleWeekChip: View {
    @AppStorage("font_scale") private var fontScale = 1.0
    let week: Int
    let selected: Bool
    let current: Bool
    let exam: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                Text("\(week)周").mdFont(size: 13, weight: .medium).lineLimit(1)
                if current && selected {
                    Text("本周").mdFont(size: 10).lineLimit(1).opacity(0.85)
                } else if current {
                    Circle().fill(Color.red.opacity(0.65)).frame(width: 6, height: 6)
                }
            }
            .foregroundStyle(selected ? Color.white : Color.primary)
            .padding(.horizontal, 12)
            .frame(width: CGFloat(current ? 80 : 56) * CGFloat(max(1.0, fontScale)), height: 30)
            .background(
                Capsule().fill(selected ? Color.mdBlue : (exam ? Color.mdExam.opacity(0.045) : Color.mdSurface))
            )
            .overlay(
                Capsule().stroke(exam ? Color.mdExam.opacity(0.72) : (selected ? Color.mdBlue : Color.secondary.opacity(0.18)), lineWidth: exam ? 0.8 : 1)
                    .shadow(color: exam ? Color.mdExam.opacity(0.24) : .clear, radius: 3)
            )
        }
        .buttonStyle(.plain)
        .accessibilityLabel("第\(week)周\(current ? "，本周" : "")\(exam ? "，考试周" : "")")
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

private struct TodayCourseRow: View {
    let course: Course
    let showAll: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 7) {
                Text("\(shortPeriod)｜\(course.courseName)")
                    .mdFont(size: 13, weight: .medium)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text("\(course.room)机房")
                    .mdFont(size: 18, weight: .bold)
                    .foregroundStyle(Color.mdBlueDark)
                    .lineLimit(1)
                    .fixedSize(horizontal: true, vertical: false)
                    .layoutPriority(1)
            }
            Text(detail)
                .mdFont(size: 11)
                .foregroundStyle(Color.secondary)
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(Color.primary)
        .contentShape(Rectangle())
    }

    private var shortPeriod: String {
        let index = ScheduleConstants.periods.firstIndex(of: course.period) ?? 0
        return ScheduleConstants.periodShort[index]
    }

    private var detail: String {
        let prefix = showAll ? "\(course.teacherName) · " : ""
        let students = course.studentCount > 0 ? " · \(course.studentCount)人" : ""
        return prefix + "\(course.classInfo) · \(ScheduleConstants.formatWeeks(course.weekLabels))" + students
    }
}

struct CourseDetailView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    let course: Course
    let onEdit: () -> Void
    @State private var confirmingDelete = false
    @State private var deleting = false
    @State private var error: String?

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    Text(course.courseName).mdFont(size: 22, weight: .bold).foregroundStyle(course.isExam ? Color.mdExam : Color.primary)
                    Text(course.classInfo).foregroundStyle(Color.secondary)
                }
                .padding(.vertical, 6)
                DetailLine(title: "授课教师", value: course.teacherName)
                DetailLine(title: "机房", value: "\(course.room)（\(ScheduleConstants.roomSeats[course.room] ?? 0)座）")
                DetailLine(title: "上课时间", value: "\(course.weekday) · \(course.period)")
                DetailLine(title: "上课周次", value: ScheduleConstants.formatWeeks(course.weekLabels))
                DetailLine(title: "授课人数", value: "\(course.studentCount)人")
            }
            if store.canManage(course) {
                Section {
                    Button("调整课程", systemImage: "square.and.pencil", action: onEdit)
                    Button("删除课程", systemImage: "trash", role: .destructive) { confirmingDelete = true }
                        .disabled(deleting)
                }
            }
            if let error {
                Section { Text(error).foregroundStyle(Color.mdExam) }
            }
        }
        .navigationTitle("课程详情")
        .navigationBarTitleDisplayMode(.inline)
        .confirmationDialog("确定删除这门课程吗？", isPresented: $confirmingDelete, titleVisibility: .visible) {
            Button("删除课程", role: .destructive) {
                Task {
                    deleting = true
                    do { try await store.deleteCourse(course); dismiss() }
                    catch { self.error = error.localizedDescription; deleting = false }
                }
            }
            Button("取消", role: .cancel) {}
        }
    }
}

private struct DetailLine: View {
    let title: String
    let value: String
    var body: some View {
        HStack(alignment: .top) {
            Text(title).foregroundStyle(Color.secondary)
            Spacer()
            Text(value).multilineTextAlignment(.trailing)
        }
        .mdFont(size: 15)
    }
}
