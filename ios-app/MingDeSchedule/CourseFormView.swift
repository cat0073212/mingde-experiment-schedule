import SwiftUI

struct ConflictItem: Identifiable {
    let room: String
    let weekday: String
    let period: String
    let weekLabel: String
    let teacher: String
    let course: String
    let classInfo: String
    var id: String { "\(room)-\(weekday)-\(period)-\(weekLabel)" }

    var forbidden: Bool { teacher.contains("禁止排课") || course.contains("禁止排课") }
}

struct CourseFormView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss
    private let editing: Course?
    private let onSaved: (String) -> Void
    private let onBack: (() -> Void)?

    @State private var name: String
    @State private var teacher: String
    @State private var classInfo: String
    @State private var students: String
    @State private var rooms: Set<String>
    @State private var weekdays: Set<String>
    @State private var periods: Set<String>
    @State private var weeks: Set<String>
    @State private var submitting = false
    @State private var error: String?
    @State private var conflicts: [ConflictItem] = []

    init(
        editing: Course? = nil,
        prefill: QuickCreate? = nil,
        onSaved: @escaping (String) -> Void = { _ in },
        onBack: (() -> Void)? = nil
    ) {
        self.editing = editing
        self.onSaved = onSaved
        self.onBack = onBack
        _name = State(initialValue: editing?.courseName ?? "")
        _teacher = State(initialValue: editing?.teacherName ?? "")
        _classInfo = State(initialValue: editing?.classInfo ?? "")
        _students = State(initialValue: editing.flatMap { $0.studentCount > 0 ? String($0.studentCount) : nil } ?? "")
        let initialRooms = editing?.room.split(separator: "、").map(String.init) ?? [prefill?.room].compactMap { $0 }
        _rooms = State(initialValue: Set(initialRooms))
        _weekdays = State(initialValue: Set([editing?.weekday, prefill?.weekday].compactMap { $0 }))
        _periods = State(initialValue: Set([editing?.period, prefill?.period].compactMap { $0 }))
        let initialWeeks = editing?.weekLabels ?? prefill.map { ["第\($0.week)周"] } ?? []
        _weeks = State(initialValue: Set(initialWeeks))
    }

    private var isAdmin: Bool { store.user?.isAdmin == true }
    private var availableRooms: [String] { ScheduleConstants.rooms.filter { isAdmin || $0 != "406" } }
    private var editingRecords: [Course] {
        guard let editing else { return [] }
        // 与课程合并显示使用相同的分组键，只筛选当前组，避免为一次编辑合并全部课程。
        let records = store.courses.filter { course in
            course.teacherName == editing.teacherName && course.courseName == editing.courseName &&
                course.classInfo == editing.classInfo && course.weekday == editing.weekday && course.period == editing.period
        }
        return records.isEmpty ? [editing] : records
    }
    private var editingIDs: Set<Int64> { Set(editingRecords.map(\.id)) }
    private var conflictRooms: Set<String> {
        guard !weekdays.isEmpty, !periods.isEmpty, !weeks.isEmpty else { return [] }
        // 原课程 ID 在每次冲突检测中只解析一次，避免在机房 × 课程循环内重复筛选。
        let originalIDs = editingIDs
        return Set(availableRooms.filter { room in
            store.courses.contains { course in
                !originalIDs.contains(course.id) && course.room == room && weekdays.contains(course.weekday) &&
                    periods.contains(course.period) && !weeks.isDisjoint(with: course.weekLabels)
            }
        })
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                if let error {
                    Label(error, systemImage: "exclamationmark.triangle.fill")
                        .mdFont(size: 15).foregroundStyle(Color.mdExam)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .background(Color.mdExam.opacity(0.08), in: RoundedRectangle(cornerRadius: 10))
                }
                if !conflicts.isEmpty { conflictPanel }

                SectionCard {
                    Text("课程信息").mdFont(size: 17, weight: .semibold)
                    LabeledField(title: "课程名称") {
                        TextField("如：Python编程与实践", text: $name)
                    }
                    LabeledField(title: "教师姓名") {
                        TextField("请输入授课教师姓名", text: $teacher)
                            .disabled(!isAdmin)
                    }
                    if !isAdmin {
                        Text("只能为自己排课")
                            .mdFont(size: 12).foregroundStyle(Color.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.top, -8)
                    }
                    LabeledField(title: "班级信息") { TextField("如：计科2501", text: $classInfo) }
                    LabeledField(title: "授课人数") {
                        TextField("如：60", text: $students).keyboardType(.numberPad)
                    }
                    if name.contains("考试") && !isAdmin {
                        Text("考试课程不受禁排时段限制，机房占用冲突仍会校验")
                            .mdFont(size: 12).foregroundStyle(.orange)
                    }
                }

                selectionSection(title: "星期\(editing == nil ? "" : "（单选）")", items: ScheduleConstants.weekdays, labels: ScheduleConstants.weekdayShort, selected: $weekdays, single: editing != nil, columns: 4)
                selectionSection(title: "节次\(editing == nil ? "" : "（单选）")", items: ScheduleConstants.periods, labels: ScheduleConstants.periodShort, selected: $periods, single: editing != nil, columns: 3)

                SectionCard {
                    HStack {
                        Text("上课周次").mdFont(size: 17, weight: .semibold)
                        Spacer()
                        Text("已选\(weeks.count)周").mdFont(size: 12).foregroundStyle(Color.secondary)
                    }
                    HStack(spacing: 8) {
                        quickWeekButton("全选") { weeks = Set(ScheduleConstants.weeks.map { "第\($0)周" }) }
                        quickWeekButton("单周") { weeks = Set(ScheduleConstants.weeks.filter { $0 % 2 == 1 }.map { "第\($0)周" }) }
                        quickWeekButton("双周") { weeks = Set(ScheduleConstants.weeks.filter { $0 % 2 == 0 }.map { "第\($0)周" }) }
                        quickWeekButton("清空") { weeks = [] }
                    }
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 7), count: 5), spacing: 7) {
                        ForEach(ScheduleConstants.weeks, id: \.self) { week in
                            let label = "第\(week)周"
                            ChoiceChip(title: "\(week)", selected: weeks.contains(label), compact: true) {
                                toggle(&weeks, label, single: false)
                            }
                        }
                    }
                }

                SectionCard {
                    HStack {
                        Text("机房").mdFont(size: 17, weight: .semibold)
                        Spacer()
                        Text("已选\(rooms.count)项").mdFont(size: 12).foregroundStyle(Color.secondary)
                    }
                    if editing != nil {
                        Text("可多选机房；新增机房会添加，取消选择的原机房会移除")
                            .mdFont(size: 12).foregroundStyle(Color.secondary)
                    }
                    if !conflictRooms.isEmpty {
                        Label("冲突机房已自动取消选择并置灰，请重新选择", systemImage: "exclamationmark.circle")
                            .mdFont(size: 12).foregroundStyle(.orange)
                    }
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                        ForEach(availableRooms, id: \.self) { room in
                            ChoiceChip(
                                title: room,
                                subtitle: conflictRooms.contains(room) ? "时间冲突" : "\(ScheduleConstants.roomSeats[room] ?? 0)座",
                                selected: rooms.contains(room),
                                disabled: conflictRooms.contains(room)
                            ) { toggle(&rooms, room, single: false) }
                        }
                    }
                    if !isAdmin { Text("406语音实验室仅管理员可排课").mdFont(size: 12).foregroundStyle(Color.secondary) }
                }

                Button(action: save) {
                    HStack {
                        if submitting { ProgressView().tint(.white) }
                        Text(submitting ? "正在保存…" : (editing == nil ? "保存排课" : "保存调整"))
                    }
                    .mdFont(size: 17, weight: .semibold).frame(maxWidth: .infinity).frame(height: 48)
                }
                .buttonStyle(.borderedProminent).tint(.mdBlue).disabled(submitting)
                .padding(.bottom, 24)
            }
            .padding(14)
        }
        .background(Color.mdBackground.ignoresSafeArea())
        .navigationTitle(editing == nil ? "手机排课" : "调整课程")
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(onBack != nil || editing != nil)
        .toolbar {
            if let onBack {
                ToolbarItem(placement: .topBarLeading) {
                    Button(action: onBack) {
                        Image(systemName: "chevron.left")
                    }
                    .accessibilityLabel("返回课表")
                }
            } else if editing != nil {
                ToolbarItem(placement: .topBarLeading) {
                    Button { dismiss() } label: {
                        Image(systemName: "chevron.left")
                    }
                    .accessibilityLabel("返回")
                }
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .onAppear {
            if teacher.isEmpty { teacher = store.user?.name ?? "" }
            rooms.subtract(conflictRooms)
        }
        .onChange(of: conflictRooms) { conflicts in
            rooms.subtract(conflicts)
        }
        .onChange(of: weekdays) { _ in serverErrorCleared() }
        .onChange(of: periods) { _ in serverErrorCleared() }
        .onChange(of: weeks) { _ in serverErrorCleared() }
    }

    private var conflictPanel: some View {
        SectionCard {
            Label(conflicts.contains(where: \.forbidden) ? "管理员禁止所选时段排课" : "排课冲突（\(conflicts.count)处）", systemImage: "exclamationmark.triangle.fill")
                .mdFont(size: 15, weight: .bold).foregroundStyle(Color.mdExam)
            ForEach(conflicts) { conflict in
                VStack(alignment: .leading, spacing: 3) {
                    Text("\(conflict.room) · \(conflict.weekday) · \(conflict.period) · \(conflict.weekLabel)")
                        .mdFont(size: 12, weight: .bold)
                    Text("已被 \(conflict.teacher) 的《\(conflict.course)》（\(conflict.classInfo)）占用")
                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                }
            }
            Text("请调整机房、时间或周次后重新保存").mdFont(size: 12).foregroundStyle(Color.mdExam)
        }
        .background(Color.mdExam.opacity(0.035), in: RoundedRectangle(cornerRadius: 14))
    }

    private func selectionSection(title: String, items: [String], labels: [String], selected: Binding<Set<String>>, single: Bool, columns: Int) -> some View {
        SectionCard {
            Text(title).mdFont(size: 17, weight: .semibold)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 7), count: columns), spacing: 7) {
                ForEach(Array(items.enumerated()), id: \.offset) { index, item in
                    ChoiceChip(title: labels[index], selected: selected.wrappedValue.contains(item)) {
                        var values = selected.wrappedValue
                        toggle(&values, item, single: single)
                        selected.wrappedValue = values
                    }
                }
            }
        }
    }

    private func quickWeekButton(_ title: String, action: @escaping () -> Void) -> some View {
        Button(title, action: action).mdFont(size: 12).buttonStyle(.bordered).tint(.mdBlue)
    }

    private func toggle(_ set: inout Set<String>, _ value: String, single: Bool) {
        if single {
            set = set.contains(value) && set.count == 1 ? set : [value]
        } else if set.contains(value) {
            set.remove(value)
        } else {
            set.insert(value)
        }
    }

    private func serverErrorCleared() {
        error = nil
        conflicts = []
    }

    private func validate() -> String? {
        if name.trimmingCharacters(in: .whitespaces).isEmpty { return "请填写课程名称" }
        if teacher.trimmingCharacters(in: .whitespaces).isEmpty { return "请填写教师姓名" }
        if classInfo.trimmingCharacters(in: .whitespaces).isEmpty { return "请填写班级信息" }
        if (Int(students) ?? 0) <= 0 { return "请填写大于0的授课人数" }
        if rooms.isEmpty { return "请至少选择一个无冲突的机房" }
        if weekdays.isEmpty { return "请至少选择一个星期" }
        if periods.isEmpty { return "请至少选择一个节次" }
        if weeks.isEmpty { return "请至少选择一个周次" }
        return nil
    }

    private func save() {
        serverErrorCleared()
        if let validation = validate() { error = validation; return }
        submitting = true
        Task {
            do {
                if let editing {
                    let plan = planRoomEdits(originalRecords: editingRecords, selectedRooms: rooms.sorted())
                    let newTeacher = isAdmin ? teacher.trimmingCharacters(in: .whitespaces) : nil
                    for original in plan.updates {
                        var course = original
                        course.courseName = name.trimmingCharacters(in: .whitespaces)
                        course.classInfo = classInfo.trimmingCharacters(in: .whitespaces)
                        course.weekday = weekdays.sorted()[0]
                        course.period = periods.sorted(by: periodOrder)[0]
                        course.weekLabels = weeks.sorted(by: weekOrder)
                        course.studentCount = Int(students) ?? 0
                        try await APIClient.shared.updateCourse(course, teacherName: newTeacher == editing.teacherName ? nil : newTeacher)
                    }
                    if !plan.additions.isEmpty {
                        _ = try await APIClient.shared.createCourse(
                            name: name.trimmingCharacters(in: .whitespaces),
                            teacher: teacher.trimmingCharacters(in: .whitespaces),
                            classInfo: classInfo.trimmingCharacters(in: .whitespaces),
                            rooms: plan.additions, weekdays: [weekdays.sorted()[0]], periods: [periods.sorted(by: periodOrder)[0]],
                            weeks: weeks.sorted(by: weekOrder), students: Int(students) ?? 0
                        )
                    }
                    for removed in plan.deletions {
                        try await APIClient.shared.deleteCourse(id: removed.id)
                    }
                    await store.refresh()
                    onSaved("课程已调整")
                } else {
                    _ = try await store.createCourse(
                        name: name.trimmingCharacters(in: .whitespaces),
                        teacher: teacher.trimmingCharacters(in: .whitespaces),
                        classInfo: classInfo.trimmingCharacters(in: .whitespaces),
                        rooms: rooms.sorted(), weekdays: weekdays.sorted(), periods: periods.sorted(by: periodOrder),
                        weeks: weeks.sorted(by: weekOrder), students: Int(students) ?? 0
                    )
                    onSaved("排课成功")
                }
            } catch {
                let parsed = Self.parseConflicts(error.localizedDescription)
                let multiRoomEdit = editing != nil && (editingRecords.count > 1 || rooms.count > 1)
                conflicts = parsed.items
                self.error = parsed.message + (multiRoomEdit ? "\n多机房修改由多次请求完成，部分请求可能已保存，请刷新后核对。" : "")
                rooms.subtract(conflicts.map(\.room))
                submitting = false
            }
        }
    }

    private func periodOrder(_ lhs: String, _ rhs: String) -> Bool {
        (ScheduleConstants.periods.firstIndex(of: lhs) ?? 99) < (ScheduleConstants.periods.firstIndex(of: rhs) ?? 99)
    }
    private func weekOrder(_ lhs: String, _ rhs: String) -> Bool {
        ScheduleConstants.weekNumber(lhs) < ScheduleConstants.weekNumber(rhs)
    }

    private static func parseConflicts(_ message: String) -> (items: [ConflictItem], message: String) {
        guard message.hasPrefix("__CONFLICTS__"), let end = message.range(of: "__END__") else {
            return ([], message)
        }
        let jsonStart = message.index(message.startIndex, offsetBy: "__CONFLICTS__".count)
        let json = String(message[jsonStart..<end.lowerBound])
        let rest = String(message[end.upperBound...]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard let data = json.data(using: .utf8), let array = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return ([], rest.isEmpty ? message : rest)
        }
        let items = array.map {
            ConflictItem(
                room: $0["room"] as? String ?? "", weekday: $0["weekday"] as? String ?? "",
                period: $0["period"] as? String ?? "", weekLabel: $0["weekLabel"] as? String ?? "",
                teacher: $0["existingTeacher"] as? String ?? "", course: $0["existingCourse"] as? String ?? "",
                classInfo: $0["existingClass"] as? String ?? ""
            )
        }
        return (items, rest.isEmpty ? "所选时段存在冲突，请调整后重试" : rest)
    }
}

private struct LabeledField<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).mdFont(size: 12).foregroundStyle(Color.secondary)
            content.mdFont(size: 17).foregroundStyle(Color.primary)
                .padding(11).background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 9))
        }
    }
}
