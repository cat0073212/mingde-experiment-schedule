# 明德实验排课

明德书院实践教学中心移动排课应用，与现有排课系统同步课程数据，支持课表查看、排课、调课、课程提醒和管理员管理功能。

## 主要功能

- 按周次、机房和课程列表查看课表，支持课程搜索与详情查看。
- 教师按权限排课、调整或删除本人课程，管理员可管理全部课程。
- 冲突与禁排提示、406 机房权限控制、考试周和考试机房标识。
- 当日课程展示、每日早晚课程提醒、排课须知与不再提醒设置。
- 深色模式、三档字体大小、三类身份帮助教程与意见反馈。
- 管理员系统设置、用户权限、禁排规则、课程汇总和备份恢复。
- iOS 版适配 iPhone Duo 纵向栏、折叠区域与双栏布局。

## 源码目录

- `android-app/`：Android 原生应用，Kotlin 与 Jetpack Compose。
- `ios-app/`：iOS 原生应用，SwiftUI 与 UIKit。
- `.github/workflows/ios-build.yml`：macOS 云端 Debug、Release 与未签名 IPA 构建。

## 下载与更新

[Releases](https://github.com/cat0073212/mingde-experiment-schedule/releases) 提供当前版本的 APK、未签名 IPA、更新元数据和两端源码。

APK 可直接用于支持的应用安装流程。IPA 为未签名构建，需要有效的 Apple 开发者签名后才能安装到 iPhone；正式分发可使用 TestFlight 或已登记设备的 Ad Hoc 签名。

## 当前版本

v1.13（Android versionCode 14，iOS Build 14）。
