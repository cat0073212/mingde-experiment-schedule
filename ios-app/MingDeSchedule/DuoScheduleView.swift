import SwiftUI

/// 普通 iPhone 与 Duo 外屏保持单栏；展开内屏使用系统分栏。
/// iOS 27.1 的 ArrangementView 会在半折叠时跟随有效折叠区域放置两个窗格。
struct DuoScheduleView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    var body: some View {
        if horizontalSizeClass == .regular && verticalSizeClass == .regular {
            expandedLayout
        } else {
            ScheduleView()
        }
    }

    @ViewBuilder
    private var expandedLayout: some View {
        #if compiler(>=6.4)
        if #available(iOS 27.1, *) {
            ArrangementView {
                ScheduleView()
            } secondary: {
                CourseCatalogView()
            }
            .arrangementViewStyle(.split)
        } else {
            legacySplitLayout
        }
        #else
        legacySplitLayout
        #endif
    }

    private var legacySplitLayout: some View {
        NavigationSplitView {
            ScheduleView()
        } detail: {
            CourseCatalogView()
        }
        .navigationSplitViewStyle(.balanced)
    }
}

private enum CatalogSheet: Identifiable {
    case detail(Course)
    case edit(Course)
    var id: String {
        switch self {
        case .detail(let course): return "detail-\(course.id)"
        case .edit(let course): return "edit-\(course.id)"
        }
    }
}

/// 展开内屏的第二栏：可搜索全部课程，并直接查看、调整课程。
struct CourseCatalogView: View {
    @EnvironmentObject private var store: AppStore
    @State private var query = ""
    @State private var sheet: CatalogSheet?

    private var courses: [Course] {
        let keyword = query.trimmingCharacters(in: .whitespaces)
        return store.courses.filter { course in
            keyword.isEmpty || [course.courseName, course.teacherName, course.classInfo, course.room]
                .contains { $0.localizedCaseInsensitiveContains(keyword) }
        }.sorted {
            $0.courseName == $1.courseName ? $0.teacherName < $1.teacherName : $0.courseName < $1.courseName
        }
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Label("展开内屏课程总览", systemImage: "rectangle.split.2x1")
                        .mdFont(size: 15, weight: .bold).foregroundStyle(Color.mdBlue)
                    Text("左侧按机房与时间定位，右侧集中检索课程。半折叠时系统会将两栏放在折叠区两侧。")
                        .mdFont(size: 12).foregroundStyle(Color.secondary)
                    HStack(spacing: 9) {
                        Image(systemName: "magnifyingglass").foregroundStyle(Color.secondary)
                        TextField("搜索课程、教师、班级或机房", text: $query)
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
                Section("全部课程（\(courses.count)）") {
                    if courses.isEmpty {
                        EmptyState(title: "未找到课程", detail: "请更换关键词或刷新课表", systemImage: "magnifyingglass")
                    } else {
                        ForEach(courses) { course in
                            Button { sheet = .detail(course) } label: {
                                CourseRow(course: course, showTeacher: true)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Color.mdBackground.ignoresSafeArea())
            .navigationTitle("课程总览")
            .refreshable { await store.refresh() }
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
