import SwiftUI

enum MDFontLevels {
    static let values: [Double] = [0.85, 0.925, 1.0, 1.1, 1.2]
    static let titles = ["较小", "偏小", "标准", "偏大", "特大"]

    static func nearestIndex(to scale: Double) -> Int {
        values.indices.min { abs(values[$0] - scale) < abs(values[$1] - scale) } ?? 2
    }

    static func title(for scale: Double) -> String {
        titles[nearestIndex(to: scale)]
    }
}

private struct MDScaledFont: ViewModifier {
    @AppStorage("font_scale") private var fontScale = 1.0
    let size: CGFloat
    let weight: Font.Weight
    let design: Font.Design

    func body(content: Content) -> some View {
        content.font(.system(size: size * fontScale, weight: weight, design: design))
    }
}

private struct MDAppFont: ViewModifier {
    @AppStorage("font_scale") private var fontScale = 1.0

    func body(content: Content) -> some View {
        content.environment(\.font, .system(size: 17 * fontScale))
    }
}

extension View {
    func mdFont(size: CGFloat, weight: Font.Weight = .regular, design: Font.Design = .default) -> some View {
        modifier(MDScaledFont(size: size, weight: weight, design: design))
    }

    func mdAppFont() -> some View {
        modifier(MDAppFont())
    }
}

extension Color {
    static let mdBlue = Color(red: 0.12, green: 0.39, blue: 0.82)
    static let mdBlueDark = Color(red: 0.08, green: 0.25, blue: 0.58)
    static let mdBackground = Color(uiColor: .systemGroupedBackground)
    static let mdSurface = Color(uiColor: .secondarySystemGroupedBackground)
    static let mdExam = Color(red: 0.86, green: 0.16, blue: 0.20)
}

struct SectionCard<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10, content: { content })
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

struct AppHeader<Trailing: View>: View {
    let title: String
    let subtitle: String
    @ViewBuilder var trailing: Trailing

    var body: some View {
        HStack(spacing: 10) {
            Image("BrandIcon")
                .resizable()
                .scaledToFill()
                .frame(width: 34, height: 34)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                .accessibilityLabel("实践教学中心图标")
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .mdFont(size: 15, weight: .bold)
                    .lineLimit(1)
                Text(subtitle)
                    .mdFont(size: 11)
                    .foregroundStyle(Color.secondary)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity)
        .background(Color.mdSurface)
        .shadow(color: .black.opacity(0.06), radius: 2, y: 1)
    }
}

struct ChoiceChip: View {
    let title: String
    var subtitle: String?
    var selected = false
    var disabled = false
    var exam = false
    var compact = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 1) {
                Text(title)
                    .mdFont(size: compact ? 11 : 15)
                    .fontWeight(selected ? .semibold : .regular)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                if let subtitle {
                    Text(subtitle)
                        .mdFont(size: 11)
                        .foregroundStyle(disabled ? Color.mdExam : Color.secondary)
                        .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity)
            .frame(minHeight: compact ? 30 : (subtitle == nil ? 38 : 50))
            .padding(.horizontal, compact ? 4 : 7)
            .foregroundStyle(disabled ? Color.secondary : (selected ? Color.mdBlue : Color.primary))
            .background(
                RoundedRectangle(cornerRadius: compact ? 6 : 8, style: .continuous)
                    .fill(selected ? Color.mdBlue.opacity(0.12) : (exam ? Color.mdExam.opacity(0.045) : Color.mdSurface))
            )
            .overlay(
                RoundedRectangle(cornerRadius: compact ? 6 : 8, style: .continuous)
                    .stroke(exam ? Color.mdExam.opacity(0.68) : (selected ? Color.mdBlue : Color.secondary.opacity(0.18)), lineWidth: exam ? 0.8 : 1)
                    .shadow(color: exam ? Color.mdExam.opacity(0.24) : .clear, radius: 3)
            )
        }
        .buttonStyle(.plain)
        .disabled(disabled)
        .opacity(disabled ? 0.62 : 1)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct CourseRow: View {
    let course: Course
    var showTeacher = false

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 5) {
                Text(course.courseName)
                    .mdFont(size: 17, weight: .semibold)
                    .foregroundStyle(course.isExam ? Color.mdExam : Color.primary)
                Text("\(course.weekday) · \(shortPeriod(course.period))")
                    .mdFont(size: 15)
                    .foregroundStyle(Color.secondary)
                if showTeacher {
                    Text("\(course.teacherName) · \(course.classInfo)")
                        .mdFont(size: 12)
                        .foregroundStyle(Color.secondary)
                } else {
                    Text(course.classInfo)
                        .mdFont(size: 12)
                        .foregroundStyle(Color.secondary)
                }
                Text("\(ScheduleConstants.formatWeeks(course.weekLabels)) · \(course.studentCount)人")
                    .mdFont(size: 11)
                    .foregroundStyle(Color.secondary)
            }
            Spacer(minLength: 4)
            Text(course.room)
                .mdFont(size: 25, weight: .bold, design: .rounded)
                .foregroundStyle(Color.mdBlue)
        }
        .padding(.vertical, 5)
        .accessibilityElement(children: .combine)
    }

    private func shortPeriod(_ period: String) -> String {
        let index = ScheduleConstants.periods.firstIndex(of: period) ?? 0
        return ScheduleConstants.periodShort[index]
    }
}

struct EmptyState: View {
    let title: String
    var detail: String = "暂时没有需要显示的内容"
    var systemImage = "calendar"

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: systemImage)
                .mdFont(size: 36)
                .foregroundStyle(Color.mdBlue.opacity(0.7))
            Text(title).mdFont(size: 17, weight: .semibold)
            Text(detail).mdFont(size: 15).foregroundStyle(Color.secondary).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 38)
    }
}

struct LoadingOverlay: View {
    var body: some View {
        ZStack {
            Color.black.opacity(0.12).ignoresSafeArea()
            ProgressView("正在刷新课表…")
                .padding(22)
                .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 14))
        }
    }
}

struct NoticeSheet: View {
    let text: String
    @AppStorage("notice_disabled") private var neverShow = false
    @State private var countdown = 5
    @State private var dontRemind = false
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 18) {
                HStack(spacing: 12) {
                    Image(systemName: "megaphone.fill").mdFont(size: 28).foregroundStyle(Color.mdBlue)
                    Text("排课须知").mdFont(size: 22, weight: .bold)
                }
                ScrollView {
                    Text(text.isEmpty ? "请按课程安排准时到相应机房上课。如需调课，请在应用内操作并留意冲突提示。" : text)
                        .mdFont(size: 17)
                        .lineSpacing(6)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                HStack {
                    Toggle("不再提醒", isOn: $dontRemind).toggleStyle(.checkbox)
                    Spacer()
                    Button(countdown > 0 ? "我知道了（\(countdown)）" : "我知道了") {
                        if dontRemind { neverShow = true }
                        dismiss()
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(.mdBlue)
                    .disabled(countdown > 0)
                }
            }
            .padding(22)
        }
        .presentationDetents([.medium, .large])
        .interactiveDismissDisabled(countdown > 0)
        .task {
            while countdown > 0 && !Task.isCancelled {
                try? await Task.sleep(for: .seconds(1))
                if !Task.isCancelled { countdown -= 1 }
            }
        }
    }
}

private struct CheckboxStyle: ToggleStyle {
    func makeBody(configuration: Configuration) -> some View {
        Button {
            configuration.isOn.toggle()
        } label: {
            HStack(spacing: 7) {
                Image(systemName: configuration.isOn ? "checkmark.square.fill" : "square")
                    .foregroundStyle(configuration.isOn ? Color.mdBlue : Color.secondary)
                configuration.label.mdFont(size: 15)
            }
        }
        .buttonStyle(.plain)
    }
}

extension ToggleStyle where Self == CheckboxStyle {
    static var checkbox: CheckboxStyle { CheckboxStyle() }
}
