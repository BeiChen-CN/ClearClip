# 澄影 · ClearClip (`v1.0.0`)

基于 **Kotlin Multiplatform + Jetpack Compose** 打造的多平台无水印媒体解析与智能下载工作台。

## 核心特性

- **21 个内容平台支持**：
  - **国内主流**：Bilibili、抖音、快手、小红书、微信公众号（文章图片/视频/语音）、AcFun、爱奇艺、优酷、腾讯视频、红果短剧
  - **海外站点**：YouTube（含 Shorts / Live）、TikTok（视频/图集/原声）、X (Twitter)、Reddit、Vimeo、Dailymotion、Facebook、Threads、Pinterest、VK Video、OK.ru
- **访客免登录直连 + WebView 深度嗅探**：支持免登录直连解析与 WebView XHR/Fetch 响应拦截兜底；支持二维码/短信/网页安全滑块持久化登录。
- **Media3 原生混流与流媒体封装**：支持 DASH 音画无损混流、HLS (`.m3u8` / fMP4 / TS) 合并重封装、LivePhoto 实况图与 B 站 XML 弹幕保存，统一按设置规则归档至 `Movies/ClearClip`、`Pictures/ClearClip`、`Downloads/ClearClip`。
- **三套完整设计语言**：支持 **Miuix (HyperOS 2)**、**COUI (ColorOS 17)** 与 **Material 3 Expressive** 实时切换，配套 3 步三风格 OOBE 引导与 MaterialKolor / Monet 色彩规范。
- **本地 + 云端双模 AI 引擎**：自动剥离分享口令营销文案与追踪参数，智能清洗文件名与画质建议。
- **内建更新检查**：支持从 GitHub Releases 自动检查最新发行版。

## 本地构建

```bash
./gradlew :composeApp:testAndroidHostTest :androidApp:assembleDebug
```

Debug APK 输出路径：`androidApp/build/outputs/apk/debug/androidApp-debug.apk`
