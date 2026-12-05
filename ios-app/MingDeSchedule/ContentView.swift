import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var store: AppStore
    @AppStorage("notice_disabled") private var noticeDisabled = false
    @State private var selection = 0
    @State private var formVersion = 0
    @State private var profilePath: [ProfileDestination] = []
    @State private var showingNotice = false

    var body: some View {
        Group {
            if store.restoring {
                VStack(spacing: 18) {
                    Image("BrandIcon").resizable().frame(width: 78, height: 78).clipShape(RoundedRectangle(cornerRadius: 18))
                    ProgressView("正在恢复登录状态…")
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color.mdBackground.ignoresSafeArea())
            } else if store.user == nil {
                LoginView()
            } else {
                AdaptiveTabBar(
                    selection: $selection,
                    profilePath: $profilePath,
                    formVersion: formVersion,
                    onSaved: { _ in
                        formVersion += 1
                        selection = 0
                    }
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .ignoresSafeArea()
                .overlay(alignment: .topTrailing) {
                    if selection == 1 {
                        Button {
                            UIApplication.shared.sendAction(
                                #selector(UIResponder.resignFirstResponder),
                                to: nil, from: nil, for: nil
                            )
                            selection = 0
                        } label: {
                            Image(systemName: "chevron.left")
                                .mdFont(size: 18, weight: .semibold)
                                .foregroundStyle(Color.primary)
                                .frame(width: 40, height: 40)
                                .background(.ultraThinMaterial, in: Circle())
                                .overlay(Circle().stroke(Color.secondary.opacity(0.24), lineWidth: 0.7))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("收起输入法并返回课表")
                        .padding(.top, 56)
                        .padding(.trailing, 3)
                        .offset(x: 52, y: 125)
                    }
                }
                .onChange(of: selection) { selectedTab in
                    if selectedTab != 2 { profilePath.removeAll() }
                    if selectedTab != 1 {
                        UIApplication.shared.sendAction(
                            #selector(UIResponder.resignFirstResponder),
                            to: nil, from: nil, for: nil
                        )
                    }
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
                .onChange(of: store.user == nil) { loggedOut in
                    if loggedOut {
                        profilePath.removeAll()
                        selection = 0
                    }
                }
            }
        }
        .animation(.easeInOut(duration: 0.2), value: store.user == nil)
    }

    private func presentNoticeIfNeeded() {
        guard !noticeDisabled, store.user != nil, !store.loading, !store.settings.noticeText.isEmpty else { return }
        showingNotice = true
    }
}
