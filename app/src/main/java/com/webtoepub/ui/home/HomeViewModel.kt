package com.webtoepub.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.webtoepub.AppContainer
import com.webtoepub.data.model.Article
import com.webtoepub.data.model.LinkItem
import com.webtoepub.data.model.LinkStatus
import com.webtoepub.data.settings.UaMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicLong

/** 重抓方式 */
enum class FetchMode { DEFAULT, DESKTOP, WEBVIEW }

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val links: List<LinkItem> = emptyList(),
        val isWorking: Boolean = false,
        val bookTitle: String = "",
        val snackbar: String? = null,
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    private val idGenerator = AtomicLong(0)

    val articles: List<Article>
        get() = _uiState.value.links.mapNotNull {
            (it.status as? LinkStatus.Success)?.article
        }

    /** 解析粘贴文本中的链接并添加（去重） */
    fun addUrls(raw: String) {
        val urls = raw.split(Regex("[\\s,;，；]+"))
            .map { it.trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()

        if (urls.isEmpty()) {
            _uiState.update { it.copy(snackbar = "未识别到有效链接（需以 http/https 开头）") }
            return
        }

        _uiState.update { state ->
            val existing = state.links.mapTo(HashSet()) { it.url }
            val newItems = urls.filterNot { it in existing }.map {
                LinkItem(id = idGenerator.incrementAndGet(), url = it)
            }
            val skipped = urls.size - newItems.size
            state.copy(
                links = state.links + newItems,
                snackbar = if (skipped > 0) "已添加 ${newItems.size} 条，跳过 $skipped 条重复链接" else null,
            )
        }
    }

    fun removeLink(id: Long) {
        _uiState.update { it.copy(links = it.links.filterNot { l -> l.id == id }) }
    }

    fun clearAll() {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(links = emptyList()) }
    }

    fun moveLink(id: Long, delta: Int) {
        _uiState.update { state ->
            val index = state.links.indexOfFirst { it.id == id }
            val target = index + delta
            if (index < 0 || target < 0 || target >= state.links.size) return@update state
            val list = state.links.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            state.copy(links = list)
        }
    }

    fun setBookTitle(title: String) {
        _uiState.update { it.copy(bookTitle = title) }
    }

    /** 抓取所有未成功的链接 */
    fun fetchRemaining(onDone: (() -> Unit)? = null) {
        if (_uiState.value.isWorking) return
        val targets = _uiState.value.links.filter {
            it.status is LinkStatus.Idle || it.status is LinkStatus.Error
        }
        if (targets.isEmpty()) {
            finishFetch(onDone)
            return
        }
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val concurrency = container.settingsRepository.settings.first().concurrency
            val semaphore = Semaphore(concurrency)
            runCatching {
                coroutineScope {
                    targets.forEach { item ->
                        launch(Dispatchers.IO) {
                            semaphore.withPermit { fetchOne(item.id) }
                        }
                    }
                }
            }
            _uiState.update { it.copy(isWorking = false) }
            finishFetch(onDone)
        }
    }

    private fun finishFetch(onDone: (() -> Unit)?) {
        val successArticles = articles
        when {
            successArticles.isEmpty() -> _uiState.update { it.copy(snackbar = "没有成功提取的正文，无法生成") }
            else -> {
                container.pendingArticles = successArticles
                onDone?.invoke()
            }
        }
    }

    /** 单链接重抓 */
    fun refetch(id: Long, mode: FetchMode) {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            when (mode) {
                FetchMode.DEFAULT -> fetchOne(id)
                FetchMode.DESKTOP -> fetchOne(id, uaOverride = UaMode.DESKTOP)
                FetchMode.WEBVIEW -> fetchOne(id, useWebView = true)
            }
            _uiState.update { it.copy(isWorking = false) }
        }
    }

    private suspend fun fetchOne(id: Long, uaOverride: UaMode? = null, useWebView: Boolean = false) {
        val item = _uiState.value.links.firstOrNull { it.id == id } ?: return
        updateStatus(id, LinkStatus.Fetching)
        try {
            val settings = container.settingsRepository.settings.first()
            val article = if (useWebView) {
                val script = runCatching { container.scriptRepository.readCurrentScript() }.getOrNull()
                val html = container.webViewRenderer.render(item.url, script, desktopUa = true)
                container.contentExtractor.extract(item.url, html)
            } else {
                val mode = uaOverride ?: settings.defaultUa
                val ua = container.webFetcher.userAgentFor(mode, settings.customUserAgent)
                val html = container.webFetcher.fetchHtml(item.url, ua)
                container.contentExtractor.extract(item.url, html)
            }
            updateStatus(id, LinkStatus.Success(article))
        } catch (e: Exception) {
            updateStatus(id, LinkStatus.Error(e.message ?: "未知错误"))
        }
    }

    private fun updateStatus(id: Long, status: LinkStatus) {
        _uiState.update { state ->
            state.copy(links = state.links.map { if (it.id == id) it.copy(status = status) else it })
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbar = null) }
    }
}
