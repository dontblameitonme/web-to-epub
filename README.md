# WebToEpub（网页转 EPUB）

一款 Material Design 3 风格的 Android 原生应用：输入一个或多个网页链接，自动抓取并剔除广告、导航栏等无关内容，仅保留正文，合并生成一本 EPUB 电子书（每个网页一章）。

## 功能特性

- **多链接批量处理**：粘贴多条链接（换行/空格分隔），逐条提取正文
- **正文提取**：基于 Jsoup + Readability4J，自动识别标题与正文
- **反截断三级策略**，应对中文站点常见的"打开 App 继续阅读"弹窗与"展开全文"截断：
  1. 默认桌面 UA 抓取 PC 版网页（多数站点移动版截断而桌面版完整）
  2. 内置用户脚本《骚扰拦截》注入清洗（覆盖知乎、贴吧、百家号、CSDN、简书等 70+ 站点）
  3. WebView 渲染兜底：真实执行 JS、自动点击"展开全文"、滚动加载后导出 DOM
- **图片可选嵌入**：正文图片下载去重后嵌入 EPUB，可在设置/生成页开关
- **标准 EPUB 3**：含 EPUB 3 nav 与 EPUB 2 NCX 双目录，兼容主流阅读器
- **保存与分享**：通过系统文件选择器保存，支持系统分享
- **用户脚本手动更新**：粘贴导入 / 文件导入 / 从 ScriptCat 拉取最新版 / 一键恢复内置版

## 技术栈

- Kotlin + Jetpack Compose（Material 3，动态取色）
- OkHttp / Jsoup / Readability4J
- DataStore Preferences、Navigation Compose
- 自研轻量 EPUB 3 打包器（`ZipOutputStream`）与最小 userscript 运行器

## 构建

```bash
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk（arm64-v8a）
```

要求：JDK 17+，Android SDK（compileSdk 36，minSdk 26）。

## 已知限制

- 依赖 JS 动态渲染的页面请使用「WebView 渲染」重抓；个别强反爬或需登录的站点仍可能失败
- 用户脚本依赖上游维护，可在「设置 → 用户脚本管理」手动更新

## 许可

本项目以 GPL-3.0 发布。内置用户脚本《骚扰拦截》（v1.5.9）由 [airbash](https://github.com/AirBashX/UserScript) 编写，GPL-3.0 许可，来源：[ScriptCat #724](https://scriptcat.org/zh-CN/script-show-page/724)。
