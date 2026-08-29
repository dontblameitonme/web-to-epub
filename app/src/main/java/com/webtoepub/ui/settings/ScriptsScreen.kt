package com.webtoepub.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.webtoepub.AppContainer
import com.webtoepub.data.script.ScriptInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScriptsViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val info: ScriptInfo = ScriptInfo(),
        val busy: Boolean = false,
        val snackbar: String? = null,
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        viewModelScope.launch {
            container.scriptRepository.info.collect { info ->
                _uiState.update { it.copy(info = info) }
            }
        }
    }

    /** 从脚本源地址检查并拉取更新 */
    fun updateFromUrl() {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = container.scriptRepository.updateFromUrl()
            _uiState.update {
                it.copy(
                    busy = false,
                    snackbar = result.fold(
                        onSuccess = { info -> "已更新：${info.name} ${info.displayVersion}" },
                        onFailure = { e -> e.message ?: "更新失败" },
                    ),
                )
            }
        }
    }

    /** 粘贴导入 */
    fun updateFromText(text: String) {
        viewModelScope.launch {
            val result = container.scriptRepository.updateFromText(text, "粘贴导入")
            _uiState.update {
                it.copy(
                    snackbar = result.fold(
                        onSuccess = { info -> "已导入：${info.name} ${info.displayVersion}" },
                        onFailure = { e -> e.message ?: "导入失败" },
                    ),
                )
            }
        }
    }

    /** 恢复内置版本 */
    fun resetToBuiltin() {
        viewModelScope.launch {
            val result = container.scriptRepository.resetToBuiltin()
            _uiState.update {
                it.copy(
                    snackbar = result.fold(
                        onSuccess = { info -> "已恢复内置版本：${info.name} ${info.displayVersion}" },
                        onFailure = { e -> e.message ?: "恢复失败" },
                    ),
                )
            }
        }
    }

    fun consumeSnackbar() = _uiState.update { it.copy(snackbar = null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptsScreen(
    viewModel: ScriptsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pasteDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    // 文件导入
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?.toString(Charsets.UTF_8)
            }.getOrNull()
            if (text.isNullOrBlank()) {
                viewModel.updateFromText("")
            } else {
                viewModel.updateFromText(text)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("用户脚本管理") },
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
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 当前脚本信息
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(state.info.name, style = MaterialTheme.typography.titleMedium)
                    Text("版本：${state.info.displayVersion}")
                    if (state.info.author.isNotBlank()) Text("作者：${state.info.author}")
                    Text("来源：${state.info.source.ifBlank { "内置" }}")
                    if (state.info.updatedAt > 0) {
                        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        Text("更新时间：${formatter.format(Date(state.info.updatedAt))}")
                    }
                }
            }

            Button(
                onClick = viewModel::updateFromUrl,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
            ) {
                if (state.busy) {
                    CircularProgressIndicator(
                        Modifier.padding(end = 8.dp),
                        strokeWidth = 2.dp,
                    )
                }
                Text("从 ScriptCat 检查更新")
            }

            OutlinedButton(
                onClick = { pasteDialogOpen = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("粘贴导入新脚本")
            }

            OutlinedButton(
                onClick = { fileLauncher.launch(arrayOf("text/javascript", "application/javascript", "*/*")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("从文件导入（.user.js）")
            }

            OutlinedButton(
                onClick = viewModel::resetToBuiltin,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("恢复内置版本")
            }

            Text(
                "说明：当前内置脚本为《骚扰拦截》（作者 airbash，GPL-3.0 许可），" +
                    "用于在 WebView 渲染时自动拦截「打开 App」弹窗、下载弹窗、登录提示等骚扰元素，" +
                    "覆盖知乎、贴吧、百家号、CSDN、简书等 70+ 站点。脚本源：scriptcat.org/zh-CN/script-show-page/724",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
        }
    }

    // 粘贴导入对话框
    if (pasteDialogOpen) {
        var pasteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasteDialogOpen = false },
            title = { Text("粘贴 .user.js 脚本全文") },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    placeholder = { Text("// ==UserScript== ...") },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pasteDialogOpen = false
                        viewModel.updateFromText(pasteText)
                    },
                    enabled = pasteText.isNotBlank(),
                ) {
                    Text("导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { pasteDialogOpen = false }) { Text("取消") }
            },
        )
    }
}
