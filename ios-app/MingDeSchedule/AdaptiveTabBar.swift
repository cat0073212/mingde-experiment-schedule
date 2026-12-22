import SwiftUI
import UIKit
import TabBar

/// 将现有 SwiftUI 页面交给原生 TabBarController 承载。
/// Duo 的纵向栏轨道、摄像头／折叠区避让与玻璃透镜由 TabBar 库处理。
struct AdaptiveTabBar: UIViewControllerRepresentable {
    @EnvironmentObject private var store: AppStore
    @AppStorage("font_scale") private var fontScale = 1.0
    @StateObject private var assistantModel = AiAssistantViewModel()
    @Binding var selection: Int
    @Binding var profilePath: [ProfileDestination]
    let formVersion: Int
    let onSaved: (String) -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(parent: self)
    }

    func makeUIViewController(context: Context) -> TabBarController {
        var style = TabBarStyle.automatic
        let backgroundColor = UIColor.systemGroupedBackground
        style.backgroundColor = backgroundColor
        style.iconColor = .secondaryLabel
        style.textColor = .secondaryLabel
        style.selectedIconColor = UIColor(red: 0.12, green: 0.39, blue: 0.82, alpha: 1)
        style.selectedTextColor = style.selectedIconColor
        style.titleFont = .systemFont(ofSize: 10 * fontScale, weight: .semibold)
        style.maxBarWidth = 520

        let controller = TabBarController(style: style)
        controller.view.backgroundColor = backgroundColor
        controller.delegate = context.coordinator
        context.coordinator.controller = controller

        let schedule = UIHostingController(
            rootView: DuoScheduleView().mdAppFont().environmentObject(store)
        )
        let form = UIHostingController(
            rootView: NavigationStack {
                CourseFormView(onSaved: onSaved, onBack: {
                    UIApplication.shared.sendAction(
                        #selector(UIResponder.resignFirstResponder),
                        to: nil, from: nil, for: nil
                    )
                    selection = 0
                }).id(formVersion)
            }
            .mdAppFont()
            .environmentObject(store)
        )
        let assistant = UIHostingController(
            rootView: AiAssistantView(model: assistantModel).mdAppFont().environmentObject(store)
        )
        let profile = UIHostingController(
            rootView: MyCoursesView(profilePath: $profilePath).mdAppFont().environmentObject(store)
        )
        for host in [schedule, form, assistant, profile] as [UIViewController] {
            host.view.backgroundColor = backgroundColor
            host.overrideUserInterfaceStyle = .unspecified
        }
        controller.setViewControllers([schedule, form, assistant, profile], items: items(), selectedIndex: selection)
        return controller
    }

    func updateUIViewController(_ controller: TabBarController, context: Context) {
        context.coordinator.parent = self
        if controller.selectedIndex != selection {
            controller.selectedIndex = selection
        }
        let titleFont = UIFont.systemFont(ofSize: 10 * fontScale, weight: .semibold)
        if controller.style.titleFont != titleFont {
            var style = controller.style
            style.titleFont = titleFont
            controller.style = style
        }
        let updatedItems = items()
        if itemSignatures(controller.tabBar.items) != itemSignatures(updatedItems) {
            controller.reloadTabBarItems(updatedItems)
        }
    }

    private func itemSignatures(_ items: [TabBarItem]) -> [String] {
        items.map { "\($0.id)|\($0.title)|\($0.badgeValue ?? "")" }
    }

    private func items() -> [TabBarItem] {
        let teacher = store.user?.showAllTeacherCourses == true ? nil : store.user?.name
        let today = ScheduleConstants.courses(
            on: Date(), courses: store.courses, settings: store.settings, teacherName: teacher
        ).count
        return [
            TabBarItem(
                id: "schedule", title: "课表",
                image: UIImage(systemName: "tablecells"), selectedImage: UIImage(systemName: "tablecells.fill"),
                badgeValue: today > 0 ? "\(today)" : nil,
                accessibilityIdentifier: "tab_schedule"
            ),
            TabBarItem(
                id: "create", title: "排课",
                image: UIImage(systemName: "plus"), selectedImage: UIImage(systemName: "plus"),
                accessibilityIdentifier: "tab_create"
            ),
            TabBarItem(
                id: "assistant", title: "AI 助手",
                image: UIImage(systemName: "sparkles"), selectedImage: UIImage(systemName: "sparkles"),
                accessibilityIdentifier: "tab_assistant"
            ),
            TabBarItem(
                id: "profile", title: "我的课程",
                image: UIImage(systemName: "person.crop.circle"), selectedImage: UIImage(systemName: "person.crop.circle.fill"),
                accessibilityIdentifier: "tab_profile"
            ),
        ]
    }


    @MainActor
    final class Coordinator: NSObject, TabBarControllerDelegate {
        var parent: AdaptiveTabBar
        weak var controller: TabBarController?

        init(parent: AdaptiveTabBar) {
            self.parent = parent
        }

        func tabBarController(_ controller: TabBarController, shouldSelect viewController: UIViewController, at index: Int) -> Bool {
            guard index == 1 else { return true }
            return parent.store.user?.isAdmin == true || parent.store.user?.canSchedule == 1
        }

        func tabBarController(_ controller: TabBarController, didSelect viewController: UIViewController, at index: Int) {
            if index != 3 { parent.profilePath.removeAll() }
            parent.selection = index
        }

        func tabBarController(_ controller: TabBarController, didReselect viewController: UIViewController, at index: Int) {
            if index == 3 { parent.profilePath.removeAll() }
        }
    }
}
