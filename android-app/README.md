# 明德实验排课 · 安卓原生 App

明德书院实践教学中心排课软件的原生安卓客户端（Kotlin + Jetpack Compose），直连 NAS 上现有排课系统的 tRPC 接口（`http://sys1.mdsy.net:1234/api/trpc`），与电脑端共用 MySQL 数据库，数据实时同步。应用名称为“明德实验排课”，启动图标、主界面顶部、登录页和关于页统一使用“实践教学中心”图标。

## 当前版本

- v1.15（versionCode 16）
- 底部导航升级为真实背景折射液态玻璃，支持按压浮起透镜、拖动跟随和松手选中
- 深色、浅色和应用字体设置保持可用，课表及课程列表增加悬浮导航滚动留白
- 升级 Compose 与 Android 构建环境，保留 Android 8.0（minSdk 26）支持
- GitHub 官方为首选更新线路，ghfast、gh-proxy 依次作为大陆备用线路

## 功能

- **登录**：教师工号登录 / 管理员登录，token 本地持久化（SharedPreferences），启动自动恢复登录
- **课表**：周次 + 机房 7 天 × 6 节次网格，自动定位当前教学周；顶部卡片、切换栏和网格行高采用紧凑布局，单屏显示更多课程；考试周及当前周涉及考试的机房使用淡红底、细红边和轻微红色外泛光；32 dp 紧凑方形机房标签完整显示机房号及座位数；课程列表模式支持搜索；考试课程红色高亮；排课须知折叠公告
- **今日课程**：课表页在排课须知与周次之间显示当前教师当天全部课程，包括节次、课程名、机房、班级、周次和人数；助理账号 `112233` 及被关闭排课权限的教师显示全体教师课程并标明教师姓名；每门课程的机房号放大显示在第一行末尾；多课时内部滚动，最大高度 120 dp
- **每日提醒**：每天 08:00 提醒当天课程，18:30 提醒次日课程；按教学周、星期和当前登录教师过滤，通知可展开查看完整安排；助理账号及被关闭排课权限的教师接收全体教师课程，提醒前从服务器刷新权限，无需重新登录；全体教师通知中的机房号同步放在第一行末尾并加粗放大；支持开机、时间/时区变化和应用更新后恢复，退出登录后取消；可在设置中统一开关
- **管理员中心**：管理员在“我的”页面进入；支持修改系统标题、副标题、排课须知和开学日期；新增、编辑、删除用户及开关排课权限；新增、删除、清空禁排规则；查看课程学时汇总；导出、恢复完整 JSON 备份；二次确认后清空全部课程
- **设置中心**：我的页面右上角进入，支持通知开关、深色／浅色／跟随系统、帮助与反馈、详细版本信息和检查更新
- **帮助与反馈**：三类身份切换、当前分类问题搜索、常见问题列表、图文步骤详情；意见反馈中展示管理员微信二维码，支持弹窗放大
- **GitHub 更新**：源码与 APK 均发布在公有仓库 `cat0073212/mingde-experiment-schedule`；启动时自动检查，也可在“关于”中手动检查；应用从固定 Release `android-latest` 获取 `latest.json`，添加时间戳避免代理旧缓存，依次尝试 GitHub 官方、ghfast.top 和 gh-proxy.com，不通过 NAS 分发更新
- **启动弹窗**：发现新版时显示“立即更新（官方优先）／暂不更新”，弹窗内可直接选择备用线路；排课须知启动时顶层弹出，倒计时 5 秒后才可关闭；支持“不再提醒”，按公告内容记忆，公告更新后重新提示
- **排课**：多机房/多星期/多节次/多周次组合，周次全选/单周/双周；占用机房自动取消选择并置灰；后端冲突明细展示；点课表空白格快速排课；406 机房的快捷排课入口仅管理员可见，教师端无“＋”且空白格不可点击
- **调课 / 删除**：教师可改删自己的课，管理员可管理全部课程、可排 406；禁排及保存错误直接显示在表单顶部；删除二次确认；被关闭排课权限的教师仅可查看

## 技术说明

- 包名：`net.mdsy.schedule`，minSdk 26（Android 8.0+），compileSdk／targetSdk 36
- 单 Activity + Compose Material3，网络层为 `HttpURLConnection` + `org.json`（零第三方网络依赖）
- 本地 `liquidglass` 模块提供真实背景折射；Android 13 及以上使用完整渲染，Android 12 使用模糊回退，较旧版本使用基础回退；开源许可见模块内 `LICENSE` 与 `NOTICE`
- Android 13 及以上首次使用需允许通知权限；建议在手机系统设置中允许后台运行和自启动。提醒采用兼容省电策略的系统调度，极端省电模式下可能延迟
- 后端为 HTTP 明文接口，Manifest 已声明 `usesCleartextTraffic="true"`
- 修改服务器地址：`app/src/main/java/net/mdsy/schedule/Api.kt` 中 `BASE_URL`

## 源码结构

```
app/src/main/java/net/mdsy/schedule/
  MainActivity.kt      # 入口、主题、登录恢复、主导航、启动更新及通知权限
  Api.kt               # tRPC 客户端、管理接口、冲突解析
  Data.kt              # 数据模型、业务常量及按日期筛选课程
  LoginScreen.kt       # 登录页
  ScheduleScreen.kt    # 课表网格 + 今日课程 + 课程列表
  CourseFormScreen.kt  # 排课 / 调课表单
  MyCoursesScreen.kt   # 我的课程、管理员入口、退出登录
  AdminScreen.kt       # 系统设置、用户、禁排、汇总及备份恢复
  DetailSheet.kt       # 课程详情底部弹层（编辑/删除）
  Components.kt        # 主题色、Chip、课程卡片等共享组件
  Reminders.kt         # 每日课程通知、定时调度及开机恢复
  UpdateChecker.kt     # GitHub 版本信息获取与大陆加速线路
  UpdateDialog.kt      # 启动更新弹窗
  SettingsScreen.kt    # 设置与关于
  HelpScreen.kt        # 三类帮助、问题搜索、图文详情及微信反馈
```

## 构建

需要 JDK 17 与 Android SDK（platform android-36、build-tools 36.0.0）：

```bash
# Windows
gradlew.bat assembleDebug
# macOS / Linux
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`（debug 签名，可直接安装测试）。

发布正式版请自行配置签名后执行 `assembleRelease`。
