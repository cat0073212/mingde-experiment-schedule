import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var store: AppStore
    @AppStorage("notice_disabled") private var noticeDisabled = false
    @State private var selection = 0
    @State private var formVersion = 0
    @State private var showingNotice = false

    var body: some View {
        Group {
            if store.restoring {
                VStack(spacing: 18) {
                    Image("AppIcon").resizable().frame(width: 78, height: 78).clipShape(RoundedRectangle(cornerRadius: 18))
                    ProgressView("正在恢复登录状态…")
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color.mdBackground)
            } else if store.user == nil {
                LoginView()
            } else {
                TabView(selection: $selection) {
                    ScheduleView()
                        .tabItem { Label("课表", systemImage: "calendar") }.tag(0)
                    NavigationStack {
                        CourseFormView(onSaved: { _ in
                            formVersion += 1
                            selection = 0
                        })
                        .id(formVersion)
                    }
                    .tabItem { Label("排课", systemImage: "plus.square.on.square") }.tag(1)
                    .disabled(store.user?.canSchedule != 1 && store.user?.isAdmin != true)
                    MyCoursesView()
                        .tabItem { Label("我的", systemImage: "person.crop.circle") }.tag(2)
                }
                .sheet(isPresented: $showingNotice) {
                    NoticeSheet(text: store.settings.noticeText)
                }
                .overlay { if store.loading && store.courses.isEmpty { LoadingOverlay() } }
                .onAppear { presentNoticeIfNeeded() }
                .onChange(of: store.loading) { loading in
                    if !loading { presentNoticeIfNeeded() }
                }
                .onChange(of: store.settings.noticeText) { _ in presentNoticeIfNeeded() }
            }
        }
        .animation(.easeInOut(duration: 0.2), value: store.user == nil)
    }

    private func presentNoticeIfNeeded() {
        guard !noticeDisabled, store.user != nil, !store.loading, !store.settings.noticeText.isEmpty else { return }
        showingNotice = true
    }
}
