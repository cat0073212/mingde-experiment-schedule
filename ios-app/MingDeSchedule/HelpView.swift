import SwiftUI

private struct HelpFAQ: Identifiable {
    let category: Int
    let question: String
    let answer: String
    let steps: [String]
    let tip: String
    let icon: String
    var diagram: String {
        switch icon {
        case "person.crop.circle.badge.checkmark": return "login"
        case "plus.square.on.square": return "create"
        case "exclamationmark.triangle": return "conflict"
        case "square.and.pencil": return "adjust"
        case "bell.badge": return "reminders"
        case "eye": return "readonly"
        case "person.3": return "all_courses"
        case "magnifyingglass": return "search"
        case "person.badge.shield.checkmark": return "admin"
        case "calendar.badge.clock": return "admin_settings"
        case "person.2.badge.gearshape": return "admin_users"
        case "externaldrive.badge.timemachine": return "admin_backup"
        case "arrow.down.app": return "update"
        default: return "login"
        }
    }
    var id: String { question }
}

private let helpRoles = ["可排课教师", "查看课程教师", "管理员"]
private let helpFAQs = [
    HelpFAQ(category: 0, question: "如何登录并查看自己的课表？", answer: "使用教师工号和密码登录，课表页可按周次和机房查看课程。", steps: ["打开明德实验排课，选择“教师登录”。", "输入管理员分配的工号和密码，点击“登录”。", "进入“课表”，切换周次、机房，点击课程卡片查看详情。"], tip: "忘记密码或无法登录时，请联系管理员核对账号。", icon: "person.crop.circle.badge.checkmark"),
    HelpFAQ(category: 0, question: "如何新增一门课程？", answer: "在“排课”页填写课程，选择机房、时间和周次。", steps: ["点击导航栏“排课”，也可点击课表空白格的“＋”。", "填写课程名称、班级信息和授课人数。", "选择机房、星期、节次和周次，支持一次选择多个组合。", "点击“保存排课”，成功后课表立即刷新。"], tip: "406 机房仅管理员可以排课。", icon: "plus.square.on.square"),
    HelpFAQ(category: 0, question: "提示机房或时间冲突怎么办？", answer: "冲突机房会自动取消选择，保存失败时会显示具体原因。", steps: ["先查看页面顶部的冲突课程、教师、班级和具体时段。", "更换置灰的冲突机房，或调整星期、节次和周次。", "确认选择后重新保存。"], tip: "管理员禁止的时段也会显示明确提示，请勿反复提交相同组合。", icon: "exclamationmark.triangle"),
    HelpFAQ(category: 0, question: "如何调整或删除已有课程？", answer: "在“我的课程”或课程详情中进入调课，删除前需要二次确认。", steps: ["打开“我的课程”，找到自己的课程，也可在课表中点击课程。", "点击“调整课程”，修改信息后保存。", "需要删除时，在课程详情中选择“删除课程”并确认。"], tip: "教师只能调整自己的课程，管理员可管理全部课程。", icon: "square.and.pencil"),
    HelpFAQ(category: 0, question: "今日课程和每日提醒在哪里？", answer: "课表顶部显示今日课程，应用可预排当天和次日课程通知。", steps: ["打开“课表”，在周次上方查看“今日课程”。", "每天 08:00 提醒当天课程，18:30 提醒次日课程。", "进入“我的课程 → 设置”，开启每日课程通知并允许系统权限。"], tip: "本地通知按最近一次刷新的课表预排 14 天；课表变化后请打开应用刷新。", icon: "bell.badge"),
    HelpFAQ(category: 1, question: "为什么我的账号只能查看课程？", answer: "管理员已关闭该账号的排课权限，因此不能新增、调整或删除课程。", steps: ["打开“我的课程”，查看账号下方的权限提示。", "此时导航栏“排课”不可用，课程详情也不会提供调课和删除。", "需要恢复排课时，请联系管理员开启权限。"], tip: "权限变化不影响查看课表，重新登录可读取最新权限。", icon: "eye"),
    HelpFAQ(category: 1, question: "如何查看全体教师当天课程？", answer: "无排课权限的教师和助理账号会看到“今日全体课程”。", steps: ["进入“课表”，查看排课须知下方的“今日全体课程”。", "课程第一行显示课程名称，右侧显示放大的机房号。", "每日通知也会汇总全体教师课程并标注教师姓名。"], tip: "恢复排课权限后，将重新显示自己的今日课程。", icon: "person.3"),
    HelpFAQ(category: 1, question: "如何按周次、机房或关键字查课？", answer: "机房课表适合查看占用情况，课程列表适合搜索。", steps: ["在“课表”中选择周次和机房，查看七天、各节次安排。", "切换到“课程列表”，输入课程名、教师、班级或机房号。", "点击课程卡片查看完整信息。"], tip: "课程列表的搜索范围是当前选择的周次。", icon: "magnifyingglass"),
    HelpFAQ(category: 2, question: "管理员如何排课和调课？", answer: "管理员可以排全部机房，并可调整或删除所有教师的课程。", steps: ["选择“管理员登录”，输入管理员账号和密码。", "在排课表单中填写授课教师姓名，可选择包括 406 在内的全部机房。", "从课表或“我的课程”打开任一课程，执行调课或删除。"], tip: "进入“我的课程 → 管理中心”，还可管理用户、禁排规则、课程汇总与备份。", icon: "person.badge.shield.checkmark"),
    HelpFAQ(category: 2, question: "如何设置排课须知和开学日期？", answer: "这些系统设置与所有终端共享，修改后会影响周次和提醒。", steps: ["进入“我的课程 → 管理中心 → 系统设置”。", "修改标题、排课须知，并按 YYYY-MM-DD 设置第一周周一日期。", "保存后刷新手机课表，同步最新设置。"], tip: "正确的第一周日期是自动定位当前教学周和每日提醒的基础。", icon: "calendar.badge.clock"),
    HelpFAQ(category: 2, question: "如何管理用户和禁排时段？", answer: "管理中心可新增、编辑、删除用户，控制排课权限，并批量添加禁排组合。", steps: ["进入“我的课程 → 管理中心 → 用户管理”，添加或编辑教师账号。", "关闭“允许排课”后，该账号只能查看课程并接收全体课程提醒。", "进入“禁排管理”，多选机房、星期、节次和周次后添加规则。"], tip: "删除用户不会自动删除其已有课程；清空禁排规则前请仔细确认。", icon: "person.2.badge.gearshape"),
    HelpFAQ(category: 2, question: "如何汇总课程和备份数据？", answer: "管理中心提供按教师与课程汇总，以及完整 JSON 备份导出和恢复。", steps: ["进入“管理中心 → 课程汇总”，查看课头、人数、学时和人时。", "进入“备份恢复”，先导出并妥善保存完整备份。", "恢复时选择备份 JSON，确认覆盖提示后执行。"], tip: "备份包含用户资料及密码哈希，请勿上传到公开群组或不可信平台。", icon: "externaldrive.badge.timemachine"),
    HelpFAQ(category: 2, question: "iOS 版如何安装和更新？", answer: "iPhone 安装包必须经过 Apple 签名，不能用安卓 APK 的更新方式替代。", steps: ["云端构建生成的未签名 IPA 用于验证源码与后续签名。", "签名后推荐通过 TestFlight 邀请教师安装测试。", "Ad Hoc IPA 仅可安装到 provisioning profile 已登记 UDID 的设备。"], tip: "请勿向他人提供 Apple ID 密码、证书私钥或完整证书内容。", icon: "arrow.down.app"),
]

struct HelpView: View {
    @State private var category = 0
    @State private var query = ""
    private var filtered: [HelpFAQ] {
        let keyword = query.trimmingCharacters(in: .whitespacesAndNewlines)
        return helpFAQs.filter { faq in
            let matches = keyword.isEmpty || [faq.question, faq.answer, faq.tip, faq.steps.joined(separator: " ")]
                .contains { $0.localizedCaseInsensitiveContains(keyword) }
            return faq.category == category && matches
        }
    }

    var body: some View {
        List {
            Section {
                Picker("帮助身份", selection: $category) {
                    ForEach(helpRoles.indices, id: \.self) { Text(helpRoles[$0]).tag($0) }
                }
                .pickerStyle(.segmented)
                .onChange(of: category) { _ in query = "" }
                HStack(spacing: 9) {
                    Image(systemName: "magnifyingglass").foregroundStyle(Color.secondary)
                    TextField("搜索\(helpRoles[category])的常见问题", text: $query)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    if !query.isEmpty {
                        Button { query = "" } label: {
                            Image(systemName: "xmark.circle.fill").foregroundStyle(Color.secondary)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("清空搜索")
                    }
                }
                .padding(.horizontal, 12)
                .frame(minHeight: 44)
                .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 11))
            }
            .listRowBackground(Color.clear)

            Section("常用问题（\(filtered.count)）") {
                if filtered.isEmpty {
                    EmptyState(title: "没有找到相关问题", detail: "搜索会匹配问题、说明、操作步骤和提示，请更换关键词后重试", systemImage: "magnifyingglass")
                } else {
                    ForEach(filtered) { faq in
                        NavigationLink {
                            HelpDetailView(faq: faq)
                        } label: {
                            VStack(alignment: .leading, spacing: 5) {
                                Text(faq.question).mdFont(size: 15, weight: .bold)
                                Text(faq.answer).mdFont(size: 12).foregroundStyle(Color.secondary).lineLimit(2)
                            }
                            .padding(.vertical, 4)
                        }
                    }
                }
            }

            Section("意见反馈") {
                Text("如遇登录、排课或数据问题，请通过微信联系管理员，并说明账号、机房、时间和页面提示。")
                    .mdFont(size: 15).foregroundStyle(Color.secondary)
                Image("WeChatFeedback")
                    .resizable().scaledToFit().frame(maxWidth: 280)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                    .frame(maxWidth: .infinity)
                    .accessibilityLabel("管理员微信二维码")
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Color.mdBackground.ignoresSafeArea())
        .navigationTitle("帮助与反馈")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct HelpDetailView: View {
    let faq: HelpFAQ
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text(helpRoles[faq.category]).mdFont(size: 12, weight: .bold).foregroundStyle(Color.mdBlue)
                Text(faq.question).mdFont(size: 22, weight: .bold)
                Text(faq.answer).foregroundStyle(Color.secondary)
                HelpIllustration(kind: faq.diagram)
                Text("操作步骤").mdFont(size: 17, weight: .semibold)
                ForEach(faq.steps.indices, id: \.self) { index in
                    HStack(alignment: .top, spacing: 12) {
                        Text("\(index + 1)").mdFont(size: 12, weight: .bold).foregroundStyle(.white)
                            .frame(width: 25, height: 25).background(Color.mdBlue, in: Circle())
                        Text(faq.steps[index]).frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                Label(faq.tip, systemImage: "lightbulb.fill")
                    .mdFont(size: 15).foregroundStyle(.orange)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(18)
        }
        .background(Color.mdBackground.ignoresSafeArea())
        .navigationTitle("问题详情")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct HelpIllustration: View {
    let kind: String

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("操作示意图").mdFont(size: 11).foregroundStyle(Color.secondary)
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.secondary.opacity(0.16), lineWidth: 1))
    }

    @ViewBuilder
    private var content: some View {
        switch kind {
        case "login":
            MockField(label: "教师工号", value: "请输入工号")
            MockField(label: "登录密码", value: "••••••••")
            MockButton("登录")
        case "create":
            MockButton("导航：课表　＋ 排课　我的课程")
            MockField(label: "课程名称", value: "例如：计算机基础")
            MockField(label: "班级信息", value: "例如：2026级1班")
            MockChips(labels: ["313机房", "星期一", "1-2节"])
        case "conflict":
            MockChips(labels: ["313机房", "406机房"])
            MockNotice("该时段已有课程，请更换机房或时间", error: true)
        case "adjust":
            MockCourse(title: "计算机基础", subtitle: "313机房 · 星期一 1-2节")
            MockButton("调整课程")
        case "reminders", "notifications":
            MockNotice("08:00　今日课程提醒：查看今天的课程")
            MockNotice("18:30　明日课程提醒：查看明天的课程")
            if kind == "notifications" { MockButton("设置 → 通知 → 开启课程提醒") }
        case "readonly":
            MockNotice("排课权限已关闭，当前仅可查看课程", error: true)
            MockCourse(title: "今日全体课程", subtitle: "显示教师、机房、班级与周次")
        case "all_courses":
            VStack(alignment: .leading, spacing: 5) {
                HStack {
                    Text("1-2节｜计算机基础").mdFont(size: 12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text("313机房").mdFont(size: 18, weight: .bold).foregroundStyle(Color.mdBlue)
                }
                Text("张老师 · 2026级1班 · 1-8周").mdFont(size: 11).foregroundStyle(Color.secondary)
            }
            .padding(10)
            .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 9))
        case "search":
            MockField(label: "搜索课程", value: "课程名 / 教师 / 班级 / 机房")
            MockCourse(title: "计算机基础", subtitle: "313机房 · 张老师")
        case "admin", "admin_users":
            if kind == "admin" { MockButton("我的课程 → 进入管理中心") }
            MockChips(labels: ["系统设置", "用户管理", "禁排管理"])
            if kind == "admin_users" {
                MockNotice("张老师　允许排课：开启／关闭")
                MockNotice("313 · 星期一 · 1-2节：禁止排课", error: true)
            }
        case "admin_settings":
            MockField(label: "排课须知", value: "请按时到机房上课……")
            MockField(label: "第一周周一日期", value: "2026-09-07")
            MockButton("保存设置")
        case "admin_backup":
            MockCourse(title: "计算机基础 · 张老师", subtitle: "课头 1 · 人数 50 · 学时 16 · 人时 800")
            MockButton("导出并保存完整备份")
            MockButton("选择备份 JSON → 确认覆盖并恢复")
            MockNotice("恢复前先备份，谨慎确认覆盖操作", error: true)
        case "update":
            MockNotice("TestFlight：接受测试邀请后安装或更新")
            MockButton("设置 → 关于 → 查看版本信息")
        default:
            MockCourse(title: "明德实验排课", subtitle: "按照下方步骤完成操作")
        }
    }
}

private struct MockField: View {
    let label: String
    let value: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).mdFont(size: 11).foregroundStyle(Color.secondary)
            Text(value).mdFont(size: 12).foregroundStyle(Color.secondary)
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(10)
                .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 8))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.secondary.opacity(0.14), lineWidth: 1))
        }
    }
}

private struct MockButton: View {
    let title: String
    init(_ title: String) { self.title = title }

    var body: some View {
        Text(title).mdFont(size: 12, weight: .medium).foregroundStyle(.white)
            .lineLimit(1).minimumScaleFactor(0.75)
            .frame(maxWidth: .infinity)
            .padding(10)
            .background(Color.mdBlue, in: RoundedRectangle(cornerRadius: 8))
    }
}

private struct MockChips: View {
    let labels: [String]

    var body: some View {
        HStack(spacing: 5) {
            ForEach(labels, id: \.self) { label in
                Text(label).mdFont(size: 10).foregroundStyle(Color.mdBlue)
                    .lineLimit(1).minimumScaleFactor(0.75)
                    .padding(.horizontal, 7).padding(.vertical, 6)
                    .background(Color.mdBlue.opacity(0.08), in: RoundedRectangle(cornerRadius: 7))
                    .overlay(RoundedRectangle(cornerRadius: 7).stroke(Color.mdBlue.opacity(0.35), lineWidth: 1))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct MockNotice: View {
    let text: String
    var error = false
    init(_ text: String, error: Bool = false) {
        self.text = text
        self.error = error
    }

    var body: some View {
        Text(text).mdFont(size: 12)
            .foregroundStyle(error ? Color.mdExam : Color.mdBlueDark)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(10)
            .background((error ? Color.mdExam : Color.mdBlue).opacity(0.07), in: RoundedRectangle(cornerRadius: 8))
    }
}

private struct MockCourse: View {
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).mdFont(size: 13, weight: .semibold)
            Text(subtitle).mdFont(size: 11).foregroundStyle(Color.secondary)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 9))
        .overlay(RoundedRectangle(cornerRadius: 9).stroke(Color.secondary.opacity(0.14), lineWidth: 1))
    }
}
