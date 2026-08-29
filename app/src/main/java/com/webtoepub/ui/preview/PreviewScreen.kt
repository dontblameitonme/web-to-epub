package com.webtoepub.ui.preview

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.webtoepub.AppContainer
import com.webtoepub.epub.BookMeta
import com.webtoepub.epub.EpubBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PreviewViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val bookTitle: String = "",
        val author: String = "",
        val embedImages: Boolean = true,
        val building: Boolean = false,
        val saved: Boolean = false,
        val snackbar: String? = null,
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    val articles = container.pendingArticles

    /** 生成的临时文件，等待用户选择保存位置 */
    var pendingFile: File? = null
        private set

    init {
        viewModelScope.launch {
            val settings = container.settingsRepository.settings.first()
            _uiState.update {
                it.copy(
                    bookTitle = articles.firstOrNull()?.title ?: "未命名书籍",
                    embedImages = settings.embedImages,
                )
            }
        }
    }

    fun setBookTitle(title: String) = _uiState.update { it.copy(bookTitle = title) }
    fun setAuthor(author: String) = _uiState.update { it.copy(author = author) }
    fun setEmbedImages(value: Boolean) = _uiState.update { it.copy(embedImages = value) }

    /** 生成 EPUB 到缓存目录，完成后回调（用于唤起保存对话框） */
    fun buildEpub(onReady: () -> Unit) {
        if (_uiState.value.building || articles.isEmpty()) return
        _uiState.update { it.copy(building = true) }
        viewModelScope.launch {
            try {
                val settings = container.settingsRepository.settings.first()
                val ua = container.webFetcher.userAgentFor(settings.defaultUa, settings.customUserAgent)
                val title = _uiState.value.bookTitle.ifBlank { "未命名书籍" }
                val dir = File(container.appContext.cacheDir, "epub").apply { mkdirs() }
                val file = File(dir, sanitizeFileName(title) + ".epub")
                EpubBuilder.build(
                    meta = BookMeta(title, _uiState.value.author),
                    articles = articles,
                    embedImages = _uiState.value.embedImages,
                    userAgent = ua,
                    outputFile = file,
                )
                pendingFile = file
                _uiState.update { it.copy(building = false) }
                onReady()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(building = false, snackbar = "生成失败：${e.message}")
                }
            }
        }
    }

    /** 将生成的文件复制到用户选择的位置 */
    fun saveTo(uri: Uri) {
        val file = pendingFile ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    container.appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw Exception("无法写入所选位置")
                }
                _uiState.update { it.copy(saved = true, snackbar = "已保存") }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbar = "保存失败：${e.message}") }
            }
        }
    }

    fun consumeSnackbar() = _uiState.update { it.copy(snackbar = null) }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(50).ifBlank { "book" }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(
    viewModel: PreviewViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // 保存位置选择器：先生成完成后再唤起
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/epub+zip")
    ) { uri ->
        if (uri != null) viewModel.saveTo(uri)
    }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("预览与生成") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = state.bookTitle,
                onValueChange = viewModel::setBookTitle,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("书名") },
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.author,
                onValueChange = viewModel::setAuthor,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("作者（可选）") },
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("嵌入图片", modifier = Modifier.weight(1f))
                Switch(checked = state.embedImages, onCheckedChange = viewModel::setEmbedImages)
            }

            Text(
                "共 ${viewModel.articles.size} 篇文章",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(viewModel.articles) { article ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                article.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                article.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (state.building) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("正在生成 EPUB（含图片下载可能较慢）…")
                }
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    viewModel.buildEpub {
                        val name = viewModel.pendingFile?.name ?: "book.epub"
                        saveLauncher.launch(name)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.building,
            ) {
                Text("生成 EPUB 并保存")
            }

            if (state.saved) {
                TextButton(
                    onClick = {
                        val file = viewModel.pendingFile ?: return@TextButton
                        val uri = FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/epub+zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "分享 EPUB"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("分享刚生成的 EPUB")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
