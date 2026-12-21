# 明德实验排课 · 安卓原生 App

明德书院实践教学中心排课软件的原生安卓客户端（Kotlin + Jetpack Compose），通过 `https://sys1.mdsy.net:1234/api/trpc` 直连 NAS 上现有排课系统，与电脑端共用 MySQL 数据库并实时同步。应用名称为“明德实验排课”。

## 当前版本

- v1.16（versionCode 17）
- 新增 AI 排课助手，液态玻璃导航增加灰／蓝 `AutoAwesome` 图标
- AI 支持文字查询、空闲机房选择、排课／调课确认单及人工确认保存
- 微信式文字／语音切换，按住说话、松开后服务端识别并直接发送，最长 60 秒
- 全部服务器请求升级为 HTTPS；保留真实背景折射液态玻璃导航

## 主要功能

- **登录**：教师工号或管理员登录，token 本地持久化，启动自动恢复。
- **课表**：周次、机房、七天六节次网格，自动定位当前教学周；考试标识、今日课程和课程搜索。
- **每日提醒**：08:00 当天课程、18:30 次日课程；助理和关闭排课权限的教师接收全体教师课程。
- **AI 助手**：使用与网页版相同的 `ai.chat` 和 `/api/ai/transcribe` 接口，支持查询空机房、生成排课或整组调课预览；保存前再次检查权限、冲突与禁排规则。
- **管理员中心**：系统设置、用户权限、禁排规则、课程汇总、备份恢复和清空课程。
- **设置中心**：通知、外观、五档字体、帮助反馈、版本信息和检查更新。
- **排课与调课**：多机房、星期、节次和周次组合，占用自动取消，406 权限限制，课程详情与删除确认。
- **GitHub 更新**：固定 Release `android-latest`，官方线路优先，ghfast 和 gh-proxy 备用；启动自动检查和关于页手动检查。

## 语音与隐私

首次使用语音需允许麦克风权限。录音只用于本次 AI 语音识别，通过 HTTPS 上传至排课系统；识别完成或取消后删除 App 缓存中的临时录音。语音文本直接发送，不进入二次编辑；新增和修改课程仍须人工确认。

## 技术说明

- 包名 `net.mdsy.schedule`，minSdk 26（Android 8.0+），compileSdk／targetSdk 36。
- 单 Activity + Compose Material3，网络层为 `HttpURLConnection` + `org.json`。
- 本地 `liquidglass` 模块按系统版本使用 AGSL、模糊或基础回退。
- 修改服务器地址：`app/src/main/java/net/mdsy/schedule/Api.kt` 中 `BASE_URL`。
- AI 页面：`AiAssistantScreen.kt`；导航：`LiquidGlassNavigation.kt`。

## 构建

需要 JDK 17 与 Android SDK（platform android-36、build-tools 36.0.0）：

```bash
# Windows
gradlew.bat assembleDebug
# macOS / Linux
./gradlew assembleDebug
```

调试产物：`app/build/outputs/apk/debug/app-debug.apk`。正式发布使用现有签名配置执行 `assembleRelease`，并同步更新 Release 中的 `latest.json`。
