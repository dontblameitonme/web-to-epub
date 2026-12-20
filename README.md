# WebToEpub

Android app that fetches web pages, extracts main article content, and packages one or more URLs into an EPUB 3 ebook (one chapter per page, with Nav and NCX tables of contents).

Supports batch URL input, optional embedded image deduplication, and saving or sharing through the system file picker. To bypass mobile app-download prompts and collapsed text, extraction tries desktop User-Agent fetching first, then injects the bundled userscript, and falls back to WebView rendering to run JavaScript and export the resulting DOM. Userscripts can be imported, updated from ScriptCat, or reset to the bundled copy in settings.

Stack: Kotlin, Jetpack Compose (Material 3), OkHttp, Jsoup, Readability4J, DataStore Preferences, Navigation Compose.

## Build

Requires JDK 17+ and Android SDK (`compileSdk 36`, `minSdk 26`, `arm64-v8a`):

```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

## Limitations

- Pages that depend on client-side rendering require the WebView fallback; sites with login walls or strict anti-bot checks may still fail.
- Userscript effectiveness depends on upstream maintenance.

## License

GPL-3.0. Bundles the userscript by [airbash](https://github.com/AirBashX/UserScript) (v1.5.9, GPL-3.0, [ScriptCat #724](https://scriptcat.org/zh-CN/script-show-page/724)).
