package net.mdsy.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class HelpFaq(
    val category: Int,
    val question: String,
    val summary: String,
    val steps: List<String>,
    val tip: String,
    val diagram: String,
)

private val helpRoles = listOf("可排课教师", "不可排课教师", "管理员")

private val helpFaqs = listOf(
    HelpFaq(0, "如何登录并查看自己的课表？", "使用教师工号和密码登录，课表页可按周次、机房查看课程。", listOf(
        "打开明德实验排课，在登录页选择“教师登录”。",
        "输入管理员分配的工号和密码，点击“登录”。",
        "进入“课表”后选择周次和机房；切换“课程列表”可集中查看并搜索课程。",
    ), "忘记密码或无法登录时，请联系管理员核对账号状态或重置密码。", "login"),
    HelpFaq(0, "如何新增一门课程？", "点击底部“排课”，填写课程并选择机房、时间和周次。", listOf(
        "点击底部导航中间的“排课”；也可在机房课表中点击带“＋”的空白时段快速排课。",
        "填写课程名称、班级信息和授课人数。",
        "选择机房、星期、节次及周次，支持一次选择多个组合。",
        "点击“保存排课”。成功后课表会立即刷新，并同步到电脑端。",
    ), "406 机房仅管理员可以排课；普通教师端不会显示该机房的快捷排课入口。", "create"),
    HelpFaq(0, "如何选择单周、双周或连续多周？", "排课表单的周次区域支持全选、单周、双周和手动多选。", listOf(
        "在排课页面找到“周次”区域。",
        "使用“全选”“单周”“双周”快速选择，也可逐个点击周次标签。",
        "确认已选周次无误后保存；课程只会出现在所选周次。",
    ), "当前教学周由管理员设置的第一周周一日期自动计算。", "weeks"),
    HelpFaq(0, "提示机房或时间冲突怎么办？", "系统会标出冲突时段，已占用的机房会自动取消选择。", listOf(
        "如果先选择机房，再选择已被占用的星期、节次或周次，冲突机房会自动取消并置灰。",
        "如果保存时后端发现冲突，表单顶部会显示冲突课程、教师、班级及具体时段。",
        "根据提示更换机房、时间或周次，再重新保存。",
    ), "不要重复点击保存；先根据冲突明细调整选择。", "conflict"),
    HelpFaq(0, "如何调整或删除已有课程？", "在“我的课程”或课程详情中进入调课，删除前需要二次确认。", listOf(
        "打开“我的课程”，找到自己的课程；也可在课表中点击课程卡片。",
        "点击“调整课程”，修改课程信息、机房、时间或周次。",
        "点击“保存调整”；若时段被管理员禁止或存在冲突，页面顶部会显示原因。",
        "需要删除时，在课程详情中选择删除并再次确认。",
    ), "教师只能调整或删除自己的课程，管理员可以管理全部课程。", "adjust"),
    HelpFaq(0, "今日课程和每日提醒在哪里？", "课表顶部显示今日课程，系统每天提醒当天及次日安排。", listOf(
        "打开“课表”，在排课须知与周次之间查看“今日课程”。",
        "每天 08:00 提醒当天课程，18:30 提醒次日课程。",
        "进入“我的课程 → 设置 → 通知”，开启课程提醒并允许系统通知权限。",
    ), "为避免手机系统停止后台任务，建议允许应用自启动和后台运行。", "reminders"),
    HelpFaq(1, "为什么我的账号只能查看课程？", "管理员已关闭该账号的排课权限，因此不能新增、调整或删除课程。", listOf(
        "打开“我的课程”，账号卡片下方会显示“排课权限已被管理员关闭”。",
        "此时底部“排课”不可用，课程详情也不会提供调课或删除操作。",
        "需要恢复排课时，请联系管理员在“管理员中心 → 用户管理”中开启权限。",
    ), "权限变化不影响查看课表；重新打开应用后会读取最新账号权限。", "readonly"),
    HelpFaq(1, "如何查看全体教师当天课程？", "无排课权限的教师会自动看到“今日全体课程”，与助理账号一致。", listOf(
        "进入“课表”，查看排课须知下方的“今日全体课程”。",
        "每门课程第一行显示节次、课程名称和放大的机房号。",
        "第二行显示教师、班级、周次和人数；课程较多时可在卡片内上下滑动。",
    ), "每日通知也会汇总全体教师课程，并在每门课程中标注教师姓名。", "all_courses"),
    HelpFaq(1, "如何按周次、机房或关键字查课？", "机房课表适合查看占用情况，课程列表适合搜索。", listOf(
        "在“机房课表”中点击周次和机房标签，查看七天、各节次的安排。",
        "切换到“课程列表”，输入课程名、教师、班级或机房号。",
        "点击课程卡片可查看完整信息。",
    ), "课程列表的搜索范围是当前选择的周次。", "search"),
    HelpFaq(1, "为什么收不到全体教师课程提醒？", "请检查应用内开关、系统通知权限和后台运行限制。", listOf(
        "进入“我的课程 → 设置 → 通知”，确认“课程提醒”已开启。",
        "点击“系统通知权限设置”，允许明德实验排课发送通知。",
        "在手机系统设置中允许自启动、后台运行，并将电池策略设为不限制或智能限制。",
        "保持账号处于登录状态；退出登录会取消每日提醒。",
    ), "极端省电模式下，系统可能推迟提醒时间。", "notifications"),
    HelpFaq(1, "恢复排课权限后会有什么变化？", "重新打开应用后即可排课，今日课程与通知恢复为只显示自己的课程。", listOf(
        "管理员开启排课权限后，重新打开应用或重新登录。",
        "底部“排课”恢复可用，可新增课程并调整自己的课程。",
        "“今日全体课程”恢复为“今日课程”，每日提醒也只汇总自己的课程。",
    ), "每日提醒发出前也会自动读取最新权限。", "readonly"),
    HelpFaq(2, "如何进入管理员中心？", "使用管理员账号登录，在“我的课程”页面点击“进入管理中心”。", listOf(
        "在登录页选择管理员登录，输入管理员账号和密码。",
        "打开底部“我的课程”，点击账号卡片下方的“进入管理中心”。",
        "顶部可切换系统设置、用户管理、禁排管理、课程汇总和备份恢复。",
    ), "管理员仍可排 406 机房，并可调整或删除全部教师的课程。", "admin"),
    HelpFaq(2, "如何管理用户和排课权限？", "用户管理支持新增、编辑、删除账号及开关教师排课权限。", listOf(
        "进入“管理员中心 → 用户管理”。",
        "点击“添加用户”，填写姓名、数字工号、11 位手机号和初始密码。",
        "点击用户右侧编辑图标可修改资料或重置密码；删除用户需要确认。",
        "使用“允许手机及电脑端排课”开关控制权限。关闭后，该教师转为查看课程及全体教师提醒模式。",
    ), "删除用户不会自动删除其已有课程，操作前请确认。", "admin_users"),
    HelpFaq(2, "如何设置禁止排课时段？", "按机房、星期、节次和周次组合添加禁排规则。", listOf(
        "进入“管理员中心 → 禁排管理”。",
        "分别选择至少一个机房、星期、节次和周次，支持多选。",
        "点击“添加禁排规则”；教师保存这些组合时会看到明确提示。",
        "可逐条删除规则，也可确认后清空全部规则。",
    ), "禁排规则限制教师排课，管理员仍可排课。", "admin_blocked"),
    HelpFaq(2, "如何修改排课须知和开学日期？", "系统设置会同步到所有终端，公告更新后可再次弹窗提醒。", listOf(
        "进入“管理员中心 → 系统设置”。",
        "修改系统标题、副标题和排课须知。",
        "按 YYYY-MM-DD 格式填写第一周周一日期，例如 2026-09-07。",
        "点击“保存设置”，其他终端刷新后同步显示。",
    ), "正确的第一周日期是自动定位当前教学周和每日课程提醒的基础。", "admin_settings"),
    HelpFaq(2, "如何查看课程与学时汇总？", "课程汇总按教师、课程和班级组合统计课头、人数、学时及人时。", listOf(
        "进入“管理员中心 → 课程汇总”。",
        "查看课程名称、教师、班级和周次范围。",
        "核对课头数、授课人数、学时、人时和联系电话。",
    ), "汇总数据来自当前系统课程，调整课程后重新进入页面即可刷新。", "admin_summary"),
    HelpFaq(2, "如何备份或恢复系统数据？", "可导出完整 JSON 备份；恢复会覆盖当前对应数据，需谨慎操作。", listOf(
        "进入“管理员中心 → 备份恢复”，先点击“导出并保存备份”。",
        "选择保存位置，妥善保管包含用户资料和密码哈希的 JSON 文件。",
        "恢复时选择完整备份文件，核对用户、课程、设置和禁排规则数量。",
        "勾选覆盖确认并点击“确认覆盖并恢复”；完成后按提示重新登录。",
    ), "恢复和清空全部课程均不可轻易撤销，务必先导出备份。", "admin_backup"),
    HelpFaq(2, "如何检查应用更新？", "应用启动会自动检查，也可在关于页面手动检查。", listOf(
        "发现新版时，启动页会弹出更新提示，选择“立即更新”下载安装包。",
        "也可进入“我的课程 → 设置 → 关于 → 检查更新”。",
        "优先使用大陆加速下载线路；下载后覆盖安装，无需卸载旧版。",
    ), "覆盖安装可保留登录状态和设置；请勿安装来源不明的安装包。", "update"),
)

@Composable
fun HelpScreen(onBack: () -> Unit) {
    var category by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<HelpFaq?>(null) }
    var qrPreview by remember { mutableStateOf(false) }

    selected?.let { faq ->
        HelpDetail(faq, onBack = { selected = null })
        return
    }

    val filtered = helpFaqs.filter {
        it.category == category && run {
            val keyword = query.trim()
            keyword.isEmpty() || it.question.contains(keyword, ignoreCase = true) ||
                it.summary.contains(keyword, ignoreCase = true) ||
                it.steps.any { step -> step.contains(keyword, ignoreCase = true) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        HelpTopBar("帮助与反馈", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("按身份查看使用帮助", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("选择身份后，可搜索常见问题并查看图文步骤。", color = TextSub, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                helpRoles.forEachIndexed { index, role ->
                    AppChip(
                        label = role, active = category == index, height = 42,
                        modifier = Modifier.weight(1f),
                        onClick = { category = index; query = "" },
                    )
                }
            }
            Text(
                when (category) {
                    0 -> "排课、调课、冲突处理与个人课程提醒"
                    1 -> "查看课程、全体教师课程与每日提醒"
                    else -> "用户、禁排、设置、汇总及数据备份"
                },
                color = TextFaint, fontSize = 12.sp,
            )
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("搜索${helpRoles[category]}的常见问题", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextFaint) },
                trailingIcon = if (query.isNotEmpty()) ({
                    TextButton(onClick = { query = "" }) { Text("清空") }
                }) else null,
                shape = RoundedCornerShape(12.dp), colors = fieldColors(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("常用问题", color = TextMain, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("${filtered.size} 个", color = TextFaint, fontSize = 12.sp)
            }
            if (filtered.isEmpty()) {
                EmptyHint("没有找到相关问题，请更换关键词")
            } else filtered.forEach { faq ->
                Surface(
                    color = SurfaceColor, shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderGray), onClick = { selected = faq },
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(faq.question, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(faq.summary, color = TextSub, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.KeyboardArrowRight, "查看图文解答", tint = Primary)
                    }
                }
            }
            FeedbackCard(onShowQr = { qrPreview = true })
            Spacer(Modifier.height(18.dp))
        }
    }

    if (qrPreview) AlertDialog(
        onDismissRequest = { qrPreview = false }, containerColor = SurfaceColor,
        title = { Text("微信联系管理员") },
        text = {
            Image(
                painter = painterResource(R.drawable.wechat_feedback),
                contentDescription = "管理员微信二维码大图",
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                contentScale = ContentScale.Fit,
            )
        },
        confirmButton = { TextButton(onClick = { qrPreview = false }) { Text("关闭") } },
    )
}

@Composable
private fun HelpDetail(faq: HelpFaq, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        HelpTopBar("问题详情", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(helpRoles[faq.category], color = Primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(faq.question, color = TextMain, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
            Text(faq.summary, color = TextSub, fontSize = 14.sp, lineHeight = 22.sp)
            HelpIllustration(faq.diagram)
            Text("操作步骤", color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            faq.steps.forEachIndexed { index, step ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Surface(color = Primary, shape = RoundedCornerShape(50)) {
                        Text(
                            "${index + 1}", color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.size(24.dp).wrapContentHeight(),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(step, color = TextMain, fontSize = 14.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                }
            }
            Surface(color = Primary.copy(alpha = 0.07f), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("提示", color = Primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(faq.tip, color = TextSub, fontSize = 13.sp, lineHeight = 20.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun FeedbackCard(onShowQr: () -> Unit) {
    Surface(color = SurfaceColor, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, BorderGray)) {
        Column(Modifier.padding(15.dp)) {
            Text("意见反馈", color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "遇到使用问题或有功能建议，可微信联系管理员。请说明账号身份、操作步骤和问题页面。",
                color = TextSub, fontSize = 13.sp, lineHeight = 20.sp,
            )
            Spacer(Modifier.height(12.dp))
            Image(
                painter = painterResource(R.drawable.wechat_feedback),
                contentDescription = "管理员微信二维码，点击放大",
                modifier = Modifier.fillMaxWidth().height(330.dp).clickable(onClick = onShowQr),
                contentScale = ContentScale.Fit,
            )
            TextButton(onClick = onShowQr, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("点击放大微信二维码")
            }
        }
    }
}

@Composable
private fun HelpTopBar(title: String, onBack: () -> Unit) {
    Surface(color = SurfaceColor, shadowElevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回", tint = TextMain) }
            Text(title, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HelpIllustration(kind: String) {
    Surface(color = SubtleBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, BorderGray)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text("操作示意图", color = TextFaint, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            when (kind) {
                "login" -> {
                    MockField("教师工号", "请输入工号")
                    MockField("登录密码", "••••••••")
                    MockButton("登录")
                }
                "create" -> {
                    MockButton("底部导航：课表　＋ 排课　我的课程", primary = true)
                    MockField("课程名称", "例如：计算机基础")
                    MockField("班级信息", "例如：2026级1班")
                    MockChips(listOf("313机房", "星期一", "1-2节"))
                }
                "weeks" -> {
                    MockChips(listOf("全选", "单周", "双周"))
                    Spacer(Modifier.height(8.dp))
                    MockChips(listOf("1周", "2周", "3周", "4周"))
                }
                "conflict" -> {
                    MockChips(listOf("313机房", "406机房"))
                    MockNotice("该时段已有课程，请更换机房或时间", error = true)
                }
                "adjust" -> {
                    MockCourse("计算机基础", "313机房 · 星期一 1-2节")
                    MockButton("调整课程")
                }
                "reminders", "notifications" -> {
                    MockNotice("08:00　今日课程提醒：查看今天的课程")
                    MockNotice("18:30　明日课程提醒：查看明天的课程")
                    if (kind == "notifications") MockButton("设置 → 通知 → 开启课程提醒")
                }
                "readonly" -> {
                    MockNotice("排课权限已关闭，当前仅可查看课程", error = true)
                    MockCourse("今日全体课程", "显示教师、机房、班级与周次")
                }
                "all_courses" -> {
                    Surface(color = SurfaceColor, shape = RoundedCornerShape(9.dp)) {
                        Column(Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("1-2节｜计算机基础", color = TextMain, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text("313机房", color = Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("张老师 · 2026级1班 · 1-8周", color = TextSub, fontSize = 11.sp)
                        }
                    }
                }
                "search" -> {
                    MockField("搜索课程", "课程名 / 教师 / 班级 / 机房")
                    MockCourse("计算机基础", "313机房 · 张老师")
                }
                "admin", "admin_users" -> {
                    if (kind == "admin") MockButton("我的课程 → 进入管理中心")
                    MockChips(listOf("系统设置", "用户管理", "禁排管理"))
                    if (kind == "admin_users") MockNotice("张老师　允许排课：开启／关闭")
                }
                "admin_blocked" -> {
                    MockChips(listOf("313", "星期一", "1-2节", "第1周"))
                    MockNotice("禁止教师在所选组合时段排课", error = true)
                }
                "admin_settings" -> {
                    MockField("排课须知", "请按时到机房上课……")
                    MockField("第一周周一日期", "2026-09-07")
                    MockButton("保存设置")
                }
                "admin_summary" -> {
                    MockCourse("计算机基础 · 张老师", "课头 1 · 人数 50 · 学时 16 · 人时 800")
                }
                "admin_backup" -> {
                    MockButton("导出并保存完整备份")
                    MockButton("选择备份 JSON → 确认覆盖并恢复")
                    MockNotice("恢复前先备份，谨慎确认覆盖操作", error = true)
                }
                "update" -> {
                    MockNotice("发现新版本：立即更新／暂不更新")
                    MockButton("设置 → 关于 → 检查更新")
                }
            }
        }
    }
}

@Composable
private fun MockField(label: String, value: String) {
    Text(label, color = TextSub, fontSize = 11.sp)
    Surface(
        color = SurfaceColor, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, BorderGray),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) { Text(value, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun MockButton(text: String, primary: Boolean = true) {
    Surface(color = if (primary) Primary else SurfaceColor, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text, color = if (primary) Color.White else TextMain, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(10.dp))
    }
}

@Composable
private fun MockChips(labels: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        labels.forEach { label ->
            Surface(color = Primary.copy(alpha = 0.08f), shape = RoundedCornerShape(7.dp), border = BorderStroke(1.dp, Primary.copy(alpha = 0.35f))) {
                Text(label, color = Primary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun MockNotice(text: String, error: Boolean = false) {
    Surface(
        color = if (error) ExamRed.copy(alpha = 0.07f) else Primary.copy(alpha = 0.07f),
        shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) { Text(text, color = if (error) ExamRed else PrimaryDark, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(10.dp)) }
}

@Composable
private fun MockCourse(title: String, subtitle: String) {
    Surface(color = SurfaceColor, shape = RoundedCornerShape(9.dp), border = BorderStroke(1.dp, BorderGray), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(title, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSub, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
