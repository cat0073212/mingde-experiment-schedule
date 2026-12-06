# 明德实验排课 iOS 版

原生 SwiftUI 工程，最低支持 iOS 16.0，Bundle ID 为 `net.mdsy.schedule`。

## 当前功能

- 教师与管理员登录、登录状态恢复。
- 20 周、11 个机房、七天六节次课表。
- 今日课程；助理账号和关闭排课权限的教师显示全体教师课程。
- 整个空白课表格均可点击进入快捷排课，支持新增、调整、删除课程及本地冲突校验。
- 406 机房仅管理员可排；禁排和服务端冲突显示明确错误。
- 08:00 当天课程、18:30 次日课程本地通知，预排未来 14 天。
- 通知开关、浅色／深色／跟随系统、常驻可搜索帮助与反馈。
- 管理员中心包含系统设置、用户新增／编辑／删除、排课权限开关、禁排管理、课程汇总、完整 JSON 备份导出／恢复及清空课程。

## 打开与构建

iPhoneDuo 适配需要 **Xcode 27.1 或更新版本**与 iOS 27.1 SDK；打开 `MingDeSchedule.xcodeproj`，选择共享 Scheme `MingDeSchedule`。最低运行版本仍为 iOS 16.0，旧系统不会加载 Duo 专用 API。

导航库已随工程放在 `Vendor/TabBar`，基于 `sunimp/TabBar` 0.3.0 保留浮动胶囊、液态选中、角标、纵向栏轨道及遮挡区避让，并针对纵向导航固定图标位置。首次构建时 Swift Package Manager 只需获取 `airbnb/lottie-ios`。

```bash
xcodebuild -project MingDeSchedule.xcodeproj \
  -scheme MingDeSchedule \
  -configuration Debug \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO build
```

无签名构建仅验证源码和 SDK 编译，不会生成可安装 IPA，也不能把 `.app` 改名成 IPA 后安装到手机。

## iPhoneDuo 布局

- 闭合外屏竖握／横握：单栏；正常全屏且系统轨道在右侧时，标签栏贴在右侧轨道最下方，仅显示图标。
- 展开内屏横握：左侧机房课表、右侧课程总览；标签栏位于系统侧边轨道。
- 展开内屏竖握：保留双栏，标签栏回到底部横向。
- 半折叠：iOS 27.1 `ArrangementView` 按有效折叠区域分栏，避免交互控件跨折痕。
- 普通 iPhone 与外屏继续使用单栏；尺寸变化依据横纵 size class，不按设备型号硬编码。
- 页面背景铺满全屏，主要内容从左侧安全区域开始排布，并通过子控制器 safe area 避让右侧导航、摄像头和折叠区域；分屏导致系统轨道换侧时以安全避让为准。
- 课表角标显示今日课程数量；长按纵向标签栏可展开标题，横向保留液态选中效果。

TabBar 上游说明其玻璃效果在运行时使用少量私有 UIKit／QuartzCore API，并自动降级到公开 API。当前用于 TestFlight 前技术验证；正式上架 App Store 前需单独评估审核风险。第三方许可随应用资源打包在 `ThirdParty` 目录。

Duo 各姿态、动画和双栏交互仍需在 Xcode 27.1 Device Hub 或真机上复核；云端无签名构建不构成视觉与交互验收。

## 数据与网络

应用连接现有 NAS 排课系统的 `/api/trpc` 接口，不保存教师名单或课程副本作为独立数据源。账号密码仅用于登录请求，工程中不包含默认账号或密码。

当前服务地址使用 HTTP，因此工程配置了 App Transport Security 的临时 HTTP 兼容项。正式公开发布前建议为 NAS 接口配置受信任 HTTPS 证书，再移除该兼容项。

## 通知限制

通知由系统 `UserNotifications` 在设备本地触发，不依赖 APNs。应用每次刷新课表时预排未来 14 天；应用未打开期间发生的新排课或调课不会自动更新本地通知，后续可接入 APNs 或服务端同步改善。

## 签名与分发

生成可安装 IPA 必须具有匹配 Bundle ID 的 Apple 签名证书和 provisioning profile：

- 推荐 Apple Developer Program + TestFlight，教师通过邀请安装测试。
- Ad Hoc IPA 需要先将每台测试 iPhone 的 UDID 登记到 provisioning profile。
- 不把 Apple ID 密码、私钥或完整 provisioning 内容发到聊天中；以后由仓库管理员直接配置 GitHub Secrets。

`.github/workflows/ios-build.yml` 执行模拟器和真机目标的无签名编译，检查生成的 Info.plist，并将真机 Release `.app` 按标准 `Payload/*.app` 结构构造为未签名 IPA。该产物用于验证打包和为后续签名做准备，**没有开发者签名与 provisioning profile，不能直接安装到普通 iPhone**。

Apple Developer Program 审核通过后，再配置签名归档与 IPA 导出；不要从未知来源获取企业证书或绕过 Apple 签名。
