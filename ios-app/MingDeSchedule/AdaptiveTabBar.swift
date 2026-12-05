import SwiftUI
import UIKit
import TabBar
import TabBarLottie

/// 将现有 SwiftUI 页面交给原生 TabBarController 承载。
/// Duo 的纵向栏轨道、摄像头／折叠区避让与玻璃透镜由 TabBar 库处理。
struct AdaptiveTabBar: UIViewControllerRepresentable {
    @EnvironmentObject private var store: AppStore
    @Binding var selection: Int
    let formVersion: Int
    let onSaved: (String) -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(parent: self)
    }

    func makeUIViewController(context: Context) -> TabBarController {
        var style = TabBarStyle.automatic
        let backgroundColor = UIColor.systemGroupedBackground
        style.backgroundColor = backgroundColor
        style.selectedIconColor = UIColor(red: 0.12, green: 0.39, blue: 0.82, alpha: 1)
        style.selectedTextColor = style.selectedIconColor
        style.titleFont = UIFontMetrics(forTextStyle: .caption2).scaledFont(for: .systemFont(ofSize: 10, weight: .semibold))
        style.maxBarWidth = 520

        let controller = TabBarController(style: style)
        controller.view.backgroundColor = backgroundColor
        controller.delegate = context.coordinator
        context.coordinator.controller = controller

        let schedule = UIHostingController(
            rootView: DuoScheduleView().environmentObject(store)
        )
        let form = UIHostingController(
            rootView: NavigationStack {
                CourseFormView(onSaved: onSaved).id(formVersion)
            }
            .environmentObject(store)
        )
        let profile = UIHostingController(
            rootView: MyCoursesView().environmentObject(store)
        )
        for host in [schedule, form, profile] as [UIViewController] {
            host.view.backgroundColor = backgroundColor
            host.overrideUserInterfaceStyle = .unspecified
        }
        controller.setViewControllers([schedule, form, profile], items: items(), selectedIndex: selection)
        return controller
    }

    func updateUIViewController(_ controller: TabBarController, context: Context) {
        context.coordinator.parent = self
        if controller.selectedIndex != selection {
            controller.selectedIndex = selection
        }
        controller.reloadTabBarItems(items())
    }

    private func items() -> [TabBarItem] {
        let teacher = store.user?.showAllTeacherCourses == true ? nil : store.user?.name
        let today = ScheduleConstants.courses(
            on: Date(), courses: store.courses, settings: store.settings, teacherName: teacher
        ).count
        return [
            TabBarItem(
                id: "schedule", title: "课表",
                image: UIImage(systemName: "calendar"), selectedImage: UIImage(systemName: "calendar.circle.fill"),
                badgeValue: today > 0 ? "\(today)" : nil,
                animation: TabBarItemAnimation(name: "TabSchedule", bundle: .main),
                accessibilityIdentifier: "tab_schedule"
            ),
            TabBarItem(
                id: "create", title: "排课",
                image: Self.createIcon(enabled: store.user?.isAdmin == true || store.user?.canSchedule == 1),
                selectedImage: Self.createIcon(enabled: store.user?.isAdmin == true || store.user?.canSchedule == 1),
                accessibilityIdentifier: "tab_create"
            ),
            TabBarItem(
                id: "profile", title: "我的课程",
                image: UIImage(systemName: "person.crop.circle"), selectedImage: UIImage(systemName: "person.crop.circle.fill"),
                animation: TabBarItemAnimation(name: "TabProfile", bundle: .main),
                accessibilityIdentifier: "tab_profile"
            ),
        ]
    }

    private static func createIcon(enabled: Bool) -> UIImage? {
        let size = CGSize(width: 30, height: 36)
        let renderer = UIGraphicsImageRenderer(size: size)
        let image = renderer.image { _ in
            let tint = enabled
                ? UIColor(red: 0.12, green: 0.39, blue: 0.82, alpha: 1)
                : UIColor.tertiaryLabel
            tint.setFill()
            UIBezierPath(roundedRect: CGRect(x: 1, y: 6, width: 28, height: 26), cornerRadius: 8).fill()
            UIColor.white.setStroke()
            let plus = UIBezierPath()
            plus.lineWidth = 2.4
            plus.lineCapStyle = .round
            plus.move(to: CGPoint(x: 9, y: 19))
            plus.addLine(to: CGPoint(x: 21, y: 19))
            plus.move(to: CGPoint(x: 15, y: 13))
            plus.addLine(to: CGPoint(x: 15, y: 25))
            plus.stroke()
        }
        return image.withRenderingMode(.alwaysOriginal)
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
            parent.selection = index
        }
    }
}
