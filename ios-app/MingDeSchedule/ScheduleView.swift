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
    @State private var selectedWeek = 1
    @State private var selectedRoom = "406"
    @State private var activeSheet: ScheduleSheet?
    @State private var showAllRooms = false

    private var weekLabel: String { "第\(selectedWeek)周" }
    private var canSchedule: Bool { store.user?.isAdmin == true || store.user?.canSchedule == 1 }
    private var todayCourses: [Course] {
        guard let user = store.user else { return [] }
        return ScheduleConstants.courses(
            on: Date(), courses: store.courses, settings: store.settings,
            teacherName: user.showAllTeacherCourses ? nil : user.name
        )
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 9) {
                if !store.settings.noticeText.isEmpty {
                    Label(store.settings.noticeText, systemImage: "megaphone.fill")
                        .font(.caption)
                        .foregroundStyle(Color.secondary)
                        .lineLimit(2)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 12)
                }

                todaySection
                weekSelector
                roomSelector
                grid
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
                    .padding(.horizontal, 8)
            }
            .padding(.bottom, 6)
            .background(Color.mdBackground.ignoresSafeArea())
            .navigationTitle("机房课表")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { Task { await store.refresh() } } label: {
                        if store.loading { ProgressView() } else { Image(systemName: "arrow.clockwise") }
                    }
                    .disabled(store.loading)
                    .accessibilityLabel("刷新课表")
                }
            }
            .task(id: store.settings.firstWeekDate) {
                if let week = ScheduleConstants.week(on: Date(), firstWeekDate: store.settings.firstWeekDate) {
                    selectedWeek = week
                }
            }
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

    private var todaySection: some View {
        SectionCard {
            HStack {
                Label(store.user?.showAllTeacherCourses == true ? "今日全体课程" : "今日课程", systemImage: "sun.max.fill")
                    .font(.subheadline.bold()).foregroundStyle(Color.mdBlue)
                Spacer()
                Text(Date(), format: .dateTime.month().day().weekday())
                    .font(.caption).foregroundStyle(Color.secondary)
            }
            if todayCourses.isEmpty {
                Text("今天没有课程安排").font(.caption).foregroundStyle(Color.secondary)
            } else {
                ScrollView {
                    VStack(spacing: 0) {
                        ForEach(todayCourses) { course in
                            Button { activeSheet = .detail(course) } label: {
                                CourseRow(course: course, showTeacher: store.user?.showAllTeacherCourses == true)
                            }
                            .buttonStyle(.plain)
                            if course.id != todayCourses.last?.id { Divider() }
                        }
                    }
                }
                .frame(maxHeight: 180)
            }
        }
        .padding(.horizontal, 12)
    }

    private var weekSelector: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 5) {
                ForEach(ScheduleConstants.weeks, id: \.self) { week in
                    let label = "第\(week)周"
                    let exam = store.courses.contains { $0.isExam && $0.weekLabels.contains(label) }
                    ChoiceChip(title: "\(week)", selected: selectedWeek == week, exam: exam, compact: true) {
                        selectedWeek = week
                    }
                    .frame(width: 38)
                    .accessibilityLabel("第\(week)周\(exam ? "，考试周" : "")")
                }
            }
            .padding(.horizontal, 12)
        }
        .frame(height: 34)
    }

    private var roomSelector: some View {
        VStack(spacing: 5) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 5) {
                    ForEach(ScheduleConstants.rooms, id: \.self) { room in
                        let exam = store.courses.contains { $0.isExam && $0.room == room && $0.weekLabels.contains(weekLabel) }
                        ChoiceChip(title: room, selected: selectedRoom == room, exam: exam, compact: true) {
                            selectedRoom = room
                        }
                        .frame(width: 48)
                        .accessibilityLabel("\(room)机房，\(ScheduleConstants.roomSeats[room] ?? 0)座\(exam ? "，考试机房" : "")")
                    }
                }
                .padding(.horizontal, 12)
            }
            Text("\(selectedRoom) · \(ScheduleConstants.roomSeats[selectedRoom] ?? 0)座")
                .font(.caption2).foregroundStyle(Color.secondary)
        }
    }

    private var grid: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    Text("节次").font(.caption2.bold()).frame(width: 52, height: 35)
                    ForEach(ScheduleConstants.weekdayShort, id: \.self) { day in
                        Text(day).font(.caption.bold()).frame(width: 104, height: 35)
                    }
                }
                Divider()
                ScrollView(.vertical, showsIndicators: true) {
                    VStack(spacing: 0) {
                        ForEach(Array(ScheduleConstants.periods.enumerated()), id: \.offset) { periodIndex, period in
                            HStack(spacing: 0) {
                                Text(ScheduleConstants.periodShort[periodIndex])
                                    .font(.caption2)
                                    .multilineTextAlignment(.center)
                                    .frame(width: 52, height: 90)
                                ForEach(Array(ScheduleConstants.weekdays.enumerated()), id: \.offset) { dayIndex, day in
                                    gridCell(weekday: day, period: period, dayIndex: dayIndex, periodIndex: periodIndex)
                                }
                            }
                            Divider()
                        }
                    }
                }
            }
        }
    }

    private func gridCell(weekday: String, period: String, dayIndex: Int, periodIndex: Int) -> some View {
        let matches = store.courses.filter {
            $0.room == selectedRoom && $0.weekday == weekday && $0.period == period && $0.weekLabels.contains(weekLabel)
        }
        let canAdd = canSchedule && (selectedRoom != "406" || store.user?.isAdmin == true)
        return Group {
            if matches.isEmpty {
                Button {
                    activeSheet = .create(QuickCreate(room: selectedRoom, weekday: weekday, period: period, week: selectedWeek))
                } label: {
                    ZStack {
                        Color.mdBackground.opacity(dayIndex % 2 == 0 ? 0.2 : 0.45)
                        if canAdd {
                            VStack(spacing: 5) {
                                Image(systemName: "plus.circle").font(.body)
                                Text("排课").font(.system(size: 9))
                            }
                            .foregroundStyle(Color.mdBlue.opacity(0.62))
                        }
                    }
                    .frame(width: 104, height: 90)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .disabled(!canAdd)
                .frame(width: 104, height: 90)
                .accessibilityLabel(canAdd ? "在\(selectedRoom)机房，\(weekday)，\(ScheduleConstants.periodShort[periodIndex])排课" : "\(weekday)，\(ScheduleConstants.periodShort[periodIndex])，空课位")
            } else {
                ZStack {
                    Color.mdBackground.opacity(dayIndex % 2 == 0 ? 0.2 : 0.45)
                    VStack(spacing: 3) {
                        ForEach(matches.prefix(2)) { course in
                            Button { activeSheet = .detail(course) } label: {
                                VStack(spacing: 3) {
                                    Text(course.courseName).font(.caption2.bold()).lineLimit(2)
                                    Text(course.teacherName).font(.system(size: 9)).lineLimit(1)
                                    Text(course.classInfo).font(.system(size: 8)).foregroundStyle(Color.secondary).lineLimit(1)
                                }
                                .foregroundStyle(course.isExam ? Color.mdExam : Color.mdBlueDark)
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                                .padding(3)
                                .background((course.isExam ? Color.mdExam : Color.mdBlue).opacity(0.075), in: RoundedRectangle(cornerRadius: 5))
                            }
                            .buttonStyle(.plain)
                        }
                        if matches.count > 2 { Text("另\(matches.count - 2)项").font(.system(size: 8)) }
                    }
                    .padding(2)
                }
                .frame(width: 104, height: 90)
            }
        }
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
                    Text(course.courseName).font(.title2.bold()).foregroundStyle(course.isExam ? Color.mdExam : Color.primary)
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
        .font(.subheadline)
    }
}
