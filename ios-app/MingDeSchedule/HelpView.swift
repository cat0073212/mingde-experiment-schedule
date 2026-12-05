import SwiftUI

private struct HelpFAQ: Identifiable {
    let category: Int
    let question: String
    let answer: String
    let steps: [String]
    let tip: String
    let icon: String
    var id: String { question }
}

private let helpRoles = ["可排课教师", "查看课程教师", "管理员"]
private let helpFAQs = [
    HelpFAQ(category: 0, question: "如何登录并查看自己的课表？", answer: "使用教师工号和密码登录，课表页可按周次和机房查看课程。", steps: ["打开明德实验排课，选择“教师登录”。", "输入管理员分配的工号和密码，点击“登录”。", "进入“课表”，切换周次、机房，点击课程卡片查看详情。"], tip: "忘记密码或无法登录时，请联系管理员核对账号。", icon: "person.crop.circle.badge.checkmark"),
    HelpFAQ(category: 0, question: "如何新增一门课程？", answer: "在“排课”页填写课程，选择机房、时间和周次。", steps: ["点击底部“排课”，也可点击课表空白格的“＋”。", "填写课程名称、班级信息和授课人数。", "选择机房、星期、节次和周次，支持一次选择多个组合。", "点击“保存排课”，成功后课表立即刷新。"], tip: "406 机房仅管理员可以排课。", icon: "plus.square.on.square"),
    HelpFAQ(category: 0, question: "提示机房或时间冲突怎么办？", answer: "冲突机房会自动取消选择，保存失败时会显示具体原因。", steps: ["先查看页面顶部的冲突课程、教师、班级和具体时段。", "更换置灰的冲突机房，或调整星期、节次和周次。", "确认选择后重新保存。"], tip: "管理员禁止的时段也会显示明确提示，请勿反复提交相同组合。", icon: "exclamationmark.triangle"),
    HelpFAQ(category: 0, question: "如何调整或删除已有课程？", answer: "在“我的”或课程详情中进入调课，删除前需要二次确认。", steps: ["打开“我的”，找到自己的课程，也可在课表中点击课程。", "点击“调整课程”，修改信息后保存。", "需要删除时，在课程详情中选择“删除课程”并确认。"], tip: "教师只能调整自己的课程，管理员可管理全部课程。", icon: "square.and.pencil"),
    HelpFAQ(category: 0, question: "今日课程和每日提醒在哪里？", answer: "课表顶部显示今日课程，应用可预排当天和次日课程通知。", steps: ["打开“课表”，在周次上方查看“今日课程”。", "每天 08:00 提醒当天课程，18:30 提醒次日课程。", "进入“我的 → 设置”，开启每日课程通知并允许系统权限。"], tip: "本地通知按最近一次刷新的课表预排 14 天；课表变化后请打开应用刷新。", icon: "bell.badge"),
    HelpFAQ(category: 1, question: "为什么我的账号只能查看课程？", answer: "管理员已关闭该账号的排课权限，因此不能新增、调整或删除课程。", steps: ["打开“我的”，查看账号下方的权限提示。", "此时底部“排课”不可用，课程详情也不会提供调课和删除。", "需要恢复排课时，请联系管理员开启权限。"], tip: "权限变化不影响查看课表，重新登录可读取最新权限。", icon: "eye"),
    HelpFAQ(category: 1, question: "如何查看全体教师当天课程？", answer: "无排课权限的教师和助理账号会看到“今日全体课程”。", steps: ["进入“课表”，查看排课须知下方的“今日全体课程”。", "课程第一行显示课程名称，右侧显示放大的机房号。", "每日通知也会汇总全体教师课程并标注教师姓名。"], tip: "恢复排课权限后，将重新显示自己的今日课程。", icon: "person.3"),
    HelpFAQ(category: 1, question: "如何按周次、机房或关键字查课？", answer: "机房课表适合查看占用情况，课程列表适合搜索。", steps: ["在“课表”中选择周次和机房，查看七天、各节次安排。", "进入“我的”，在课程列表搜索课程名、教师、班级或机房。", "点击课程查看完整信息。"], tip: "横向滑动课表可以查看完整的七天安排。", icon: "magnifyingglass"),
    HelpFAQ(category: 2, question: "管理员如何排课和调课？", answer: "管理员可以排全部机房，并可调整或删除所有教师的课程。", steps: ["选择“管理员登录”，输入管理员账号和密码。", "在排课表单中填写授课教师姓名，可选择包括 406 在内的全部机房。", "从课表或“我的”打开任一课程，执行调课或删除。"], tip: "用户、禁排、汇总、备份等完整管理中心将在后续 iOS 阶段补齐，目前请继续使用电脑端。", icon: "person.badge.shield.checkmark"),
    HelpFAQ(category: 2, question: "如何设置排课须知和开学日期？", answer: "这些系统设置与所有终端共享，修改后会影响周次和提醒。", steps: ["当前 iOS 首版请使用现有电脑端管理系统修改系统设置。", "按 YYYY-MM-DD 设置第一周周一日期。", "保存后在手机课表点击刷新，同步最新设置。"], tip: "正确的第一周日期是自动定位当前教学周和每日提醒的基础。", icon: "calendar.badge.clock"),
    HelpFAQ(category: 2, question: "iOS 版如何安装和更新？", answer: "iPhone 安装包必须经过 Apple 签名，不能用安卓 APK 的更新方式替代。", steps: ["首版云端构建用于验证源码，不直接生成可安装 IPA。", "签名后推荐通过 TestFlight 邀请教师安装测试。", "Ad Hoc IPA 仅可安装到 provisioning profile 已登记 UDID 的设备。"], tip: "请勿向他人提供 Apple ID 密码、证书私钥或完整证书内容。", icon: "arrow.down.app"),
]

struct HelpView: View {
    @State private var category = 0
    @State private var query = ""
    private var filtered: [HelpFAQ] {
        helpFAQs.filter { faq in
            faq.category == category && (query.isEmpty || faq.question.localizedCaseInsensitiveContains(query) || faq.answer.localizedCaseInsensitiveContains(query))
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
            }
            .listRowBackground(Color.clear)

            Section("常用问题（\(filtered.count)）") {
                if filtered.isEmpty {
                    EmptyState(title: "没有找到相关问题", detail: "请更换关键词后重试", systemImage: "magnifyingglass")
                } else {
                    ForEach(filtered) { faq in
                        NavigationLink {
                            HelpDetailView(faq: faq)
                        } label: {
                            VStack(alignment: .leading, spacing: 5) {
                                Text(faq.question).font(.subheadline.bold())
                                Text(faq.answer).font(.caption).foregroundStyle(Color.secondary).lineLimit(2)
                            }
                            .padding(.vertical, 4)
                        }
                    }
                }
            }

            Section("意见反馈") {
                Text("如遇登录、排课或数据问题，请通过微信联系管理员，并说明账号、机房、时间和页面提示。")
                    .font(.subheadline).foregroundStyle(Color.secondary)
                Image("WeChatFeedback")
                    .resizable().scaledToFit().frame(maxWidth: 280)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                    .frame(maxWidth: .infinity)
                    .accessibilityLabel("管理员微信二维码")
            }
        }
        .navigationTitle("帮助与反馈")
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $query, prompt: "搜索\(helpRoles[category])的常见问题")
    }
}

private struct HelpDetailView: View {
    let faq: HelpFAQ
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text(helpRoles[faq.category]).font(.caption.bold()).foregroundStyle(Color.mdBlue)
                Text(faq.question).font(.title2.bold())
                Text(faq.answer).foregroundStyle(Color.secondary)
                SectionCard {
                    Image(systemName: faq.icon).font(.system(size: 42)).foregroundStyle(Color.mdBlue)
                        .frame(maxWidth: .infinity).padding(.vertical, 22)
                    Text("操作示意图").font(.caption).foregroundStyle(Color.secondary)
                        .frame(maxWidth: .infinity)
                }
                Text("操作步骤").font(.headline)
                ForEach(faq.steps.indices, id: \.self) { index in
                    HStack(alignment: .top, spacing: 12) {
                        Text("\(index + 1)").font(.caption.bold()).foregroundStyle(.white)
                            .frame(width: 25, height: 25).background(Color.mdBlue, in: Circle())
                        Text(faq.steps[index]).frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                Label(faq.tip, systemImage: "lightbulb.fill")
                    .font(.subheadline).foregroundStyle(.orange)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(18)
        }
        .background(Color.mdBackground.ignoresSafeArea())
        .navigationTitle("问题详情")
        .navigationBarTitleDisplayMode(.inline)
    }
}
