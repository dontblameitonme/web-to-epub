package com.webtoepub

import android.app.Application
import android.content.Context
import com.webtoepub.data.extractor.ContentExtractor
import com.webtoepub.data.fetcher.WebFetcher
import com.webtoepub.data.model.Article
import com.webtoepub.data.script.ScriptRepository
import com.webtoepub.data.settings.SettingsRepository
import com.webtoepub.webview.WebViewRenderer

/** 简单的手动依赖容器 */
class AppContainer(context: Context) {
    val settingsRepository = SettingsRepository(context.applicationContext)
    val scriptRepository = ScriptRepository(context.applicationContext)
    val webFetcher = WebFetcher()
    val contentExtractor = ContentExtractor()
    val webViewRenderer = WebViewRenderer(context.applicationContext)
    val appContext: Context = context.applicationContext

    /** 主页提取成功后传递给预览页的文章列表 */
    var pendingArticles: List<Article> = emptyList()
}

class WebToEpubApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
