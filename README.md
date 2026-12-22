# 明德实验排课

明德书院实践教学中心移动排课应用，与现有排课系统同步课程数据，支持课表查看、排课、调课、AI 排课助手、课程提醒和管理员管理功能。

## 主要功能

- 按周次、机房和课程列表查看课表，支持课程搜索与详情查看。
- 教师按权限排课、调整或删除本人课程，管理员可管理全部课程。
- 冲突与禁排提示、406 机房权限控制、考试周和考试机房标识。
- 当日课程展示、每日早晚课程提醒、排课须知与不再提醒设置。
- AI 排课助手支持文字查询、空闲机房选择、排课／调课确认单，以及微信式按住说话、松开识别并直接发送；保存课程前仍需人工确认。
- 深色模式、独立五档字体大小与实时预览、三类身份帮助教程与意见反馈。
- 管理员系统设置、用户权限、禁排规则、课程汇总和备份恢复。
- iOS 版适配 iPhone Duo 纵向栏、折叠区域与双栏布局。

## 源码目录

- `android-app/`：Android 原生应用，Kotlin 与 Jetpack Compose。
- `ios-app/`：iOS 原生应用，SwiftUI 与 UIKit。
- `.github/workflows/ios-build.yml`：macOS 云端 Debug、Release 与未签名 IPA 构建。
- `.github/workflows/ios-testflight.yml`：Apple 云签名归档并上传 TestFlight。

两端均通过 `https://sys1.mdsy.net:1234` 连接现有排课系统。AI 对话使用 `ai.chat`，语音由服务端 `/api/ai/transcribe` 识别；账号权限、冲突校验和人工确认规则与网页版一致。

## 下载与更新

[Releases](https://github.com/cat0073212/mingde-experiment-schedule/releases) 提供当前版本的 APK、未签名 IPA、更新元数据和两端源码。

APK 可直接用于支持的应用安装流程。IPA 为未签名构建，需要有效的 Apple 开发者签名后才能安装到 iPhone；正式测试通过 TestFlight 分发，公开测试链接保持不变。

## TestFlight 发布配置

1. 在 App Store Connect 的“用户和访问 → 集成 → App Store Connect API”创建团队密钥。云签名建议使用 Admin 权限，并记录 Key ID、Issuer ID，下载只可获取一次的 `.p8` 密钥文件。
2. 在开发者账户 Membership 页面查看 Team ID。
3. 在本仓库“Settings → Secrets and variables → Actions”添加 `APPLE_TEAM_ID`、`ASC_KEY_ID`、`ASC_ISSUER_ID` 和 `ASC_API_KEY_P8_BASE64`。
4. 打开“Actions → iOS TestFlight → Run workflow”。Build 号每次上传必须递增；本次使用 `20`。
5. 工作流通过 Xcode 云签名完成归档并上传到 App Store Connect。外部测试工作流会补充测试内容、演示账号及 Beta 审核信息；公开链接无需随版本更换。

密钥只保存在 GitHub Actions Secrets 中，不要将 `.p8` 文件或密钥值提交到源码仓库。

## 当前版本

Android 与 iOS 均为 v1.20；Android versionCode 21，iOS Build 20。新增 AI 会话保留与确认式新对话，支持合并课程的多机房编辑、详细机房不可用原因与连排推荐，并修复 iOS 调整课程时的性能卡顿。
