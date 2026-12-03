# 明德实验排课 · 安卓原生 App

明德书院实践教学中心排课软件的原生安卓客户端（Kotlin + Jetpack Compose），与现有电脑端排课系统共用数据，支持手机看课、排课、调课和每日课程提醒。

## 当前版本

- v1.6（versionCode 7）
- 应用包名：`net.mdsy.schedule`
- Android 8.0 及以上（minSdk 26）

## 功能

- 教师与管理员登录、启动自动恢复登录
- 机房周课表、课程列表、今日课程、考试周与考试机房红色微光标识
- 手机排课、调课、删除、冲突及管理员禁排提示
- 406 机房仅管理员可排课
- 每天 08:00 当天课程提醒、18:30 次日课程提醒
- 通知开关、深色／浅色／跟随系统、帮助与反馈、关于及检查更新
- 排课须知启动弹窗、5 秒倒计时和不再提醒

## 下载与更新

APK 和更新元数据发布在本仓库的固定 Release：`android-latest`。

应用依次使用以下公开线路获取更新，不经过 NAS：

1. `https://ghfast.top/https://github.com/cat0073212/mingde-experiment-schedule/releases/download/android-latest/latest.json`
2. `https://gh-proxy.com/https://github.com/cat0073212/mingde-experiment-schedule/releases/download/android-latest/latest.json`
3. GitHub 官方 Release 地址

APK 文件名固定为 `mingde-experiment-schedule.apk`，更新元数据文件名固定为 `latest.json`。

## 源码结构

```text
app/src/main/java/net/mdsy/schedule/
  MainActivity.kt      # 入口、主题、登录恢复、主导航、数据加载
  Api.kt               # tRPC 客户端、冲突解析
  Data.kt              # 数据模型、业务常量及按日期筛选课程
  LoginScreen.kt       # 登录页
  ScheduleScreen.kt    # 课表网格、今日课程、课程列表
  CourseFormScreen.kt  # 排课、调课表单
  MyCoursesScreen.kt   # 我的课程、退出登录
  DetailSheet.kt       # 课程详情底部弹层
  Components.kt        # 动态主题色和共享组件
  Reminders.kt         # 每日课程通知及定时调度
  SettingsScreen.kt    # 设置、帮助、关于和更新界面
  UpdateChecker.kt     # GitHub 多线路更新检查
```

## 构建

需要 JDK 17、Android SDK platform 34 和 build-tools 35.0.0。

```bash
gradlew.bat assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

当前发布包沿用既有本机 debug 签名，以确保旧版本可覆盖安装。正式发布时建议配置独立 release 签名并长期保存签名文件。
