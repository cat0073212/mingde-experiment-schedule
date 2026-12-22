# 明德实验排课 iOS 版

原生 SwiftUI 工程，最低支持 iOS 16.0，Bundle ID 为 `net.mdsy.schedule`。当前版本 v1.20（Build 20）。

## 当前功能

- 教师与管理员登录、登录状态恢复，全部接口使用 HTTPS。
- 20 周、11 个机房、七天六节次课表；今日课程、快捷排课、调整与删除课程。
- 406 机房仅管理员可排；禁排和服务端冲突显示明确错误。
- AI 排课助手与安卓版使用同一 `ai.chat` 接口，支持文字、机房选择、排课／调课预览及人工确认保存。
- 微信式文字／语音切换，按住说话、松开后由服务端识别并直接发送；录音最长 60 秒，首次使用需允许麦克风权限。
- 08:00 当天课程、18:30 次日课程本地通知，预排未来 14 天。
- 通知开关、浅色／深色／跟随系统、五档字体与常驻可搜索帮助反馈。
- 管理员中心包含系统设置、用户、排课权限、禁排、汇总、备份恢复及清空课程。

## 打开与构建

iPhoneDuo 适配需要 **Xcode 27.1 或更新版本**与 iOS 27.1 SDK；打开 `MingDeSchedule.xcodeproj`，选择共享 Scheme `MingDeSchedule`。最低运行版本仍为 iOS 16.0，旧系统不会加载 Duo 专用 API。

导航库随工程放在 `Vendor/TabBar`，保留浮动胶囊、液态选中、角标、纵向栏轨道及遮挡区避让。AI 入口使用 SF Symbols `sparkles`，颜色、选中和玻璃效果与其他入口一致。

```bash
xcodebuild -project MingDeSchedule.xcodeproj \
  -scheme MingDeSchedule \
  -configuration Debug \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO build
```

## iPhoneDuo 布局

- 闭合外屏竖握／横握使用单栏；展开内屏使用课表与课程总览双栏。
- 纵向导航位于系统侧边轨道，横向导航保留液态选中效果。
- 页面背景铺满全屏，并避让摄像头、折叠区域和系统导航轨道。
- 各姿态和动画仍需在 Device Hub 或真机上复核；云端编译不构成视觉验收。

## 数据与网络

应用连接 `https://sys1.mdsy.net:1234` 的 `/api/trpc`，账号密码仅用于登录请求，工程中不包含默认账号或密码。AI 语音通过 HTTPS 上传当前这次录音，识别完成后立即删除 App 临时录音文件；AI 不会绕过排课权限或直接保存课程。

## 签名与分发

`.github/workflows/ios-build.yml` 提供无签名编译和 IPA 打包验证；`.github/workflows/ios-testflight.yml` 使用 GitHub Secrets 中的 App Store Connect API 密钥进行云签名、归档和 TestFlight 上传。当前 TestFlight 构建号为 20。

Apple 密钥、签名证书和 provisioning profile 不得提交到源码仓库。外部 Beta 审核与公开测试链接由现有工作流和 App Store Connect 配置维护。
