package com.webtoepub.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.webtoepub.AppContainer
import com.webtoepub.data.settings.AppSettings
import com.webtoepub.data.settings.DarkThemeMode
import com.webtoepub.data.settings.UaMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings

    init {
        viewModelScope.launch {
            container.settingsRepository.settings.collect { _settings.value = it }
        }
    }

    fun setEmbedImages(value: Boolean) = launch { container.settingsRepository.setEmbedImages(value) }
    fun setDefaultUa(value: UaMode) = launch { container.settingsRepository.setDefaultUa(value) }
    fun setConcurrency(value: Int) = launch { container.settingsRepository.setConcurrency(value) }
    fun setCustomUa(value: String) = launch { container.settingsRepository.setCustomUserAgent(value) }
    fun setDarkTheme(value: DarkThemeMode) = launch { container.settingsRepository.setDarkTheme(value) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val settings by viewModel.settings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            ListItem(
                headlineContent = { Text("嵌入图片") },
                supportingContent = { Text("生成 EPUB 时下载正文中的图片；关闭则仅保留文字") },
                trailingContent = {
                    Switch(checked = settings.embedImages, onCheckedChange = viewModel::setEmbedImages)
                },
            )

            ListItem(
                headlineContent = { Text("默认访问模式") },
                supportingContent = { Text("PC 版（桌面 UA）可绕过多数「打开 App」截断") },
            )
            Row(Modifier.padding(horizontal = 16.dp)) {
                UaMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { viewModel.setDefaultUa(mode) }
                            .padding(end = 16.dp),
                    ) {
                        RadioButton(selected = settings.defaultUa == mode, onClick = { viewModel.setDefaultUa(mode) })
                        Text(if (mode == UaMode.DESKTOP) "PC 版网页" else "移动版网页")
                    }
                }
            }

            ListItem(
                headlineContent = { Text("并发抓取数") },
                supportingContent = { Text("当前：${settings.concurrency}") },
                trailingContent = {
                    Row {
                        IconButton(onClick = { viewModel.setConcurrency(settings.concurrency - 1) }) {
                            Text("-", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("${settings.concurrency}", Modifier.align(Alignment.CenterVertically))
                        IconButton(onClick = { viewModel.setConcurrency(settings.concurrency + 1) }) {
                            Text("+", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                },
            )

            ListItem(
                headlineContent = { Text("深色模式") },
            )
            Row(Modifier.padding(horizontal = 16.dp)) {
                listOf(
                    DarkThemeMode.SYSTEM to "跟随系统",
                    DarkThemeMode.LIGHT to "浅色",
                    DarkThemeMode.DARK to "深色",
                ).forEach { (mode, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { viewModel.setDarkTheme(mode) }
                            .padding(end = 12.dp),
                    ) {
                        RadioButton(selected = settings.darkTheme == mode, onClick = { viewModel.setDarkTheme(mode) })
                        Text(label)
                    }
                }
            }

            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("自定义 User-Agent（可选）", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = settings.customUserAgent,
                    onValueChange = viewModel::setCustomUa,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("留空则使用内置 UA") },
                    maxLines = 2,
                )
            }

            Spacer(Modifier.height(8.dp))

            ListItem(
                headlineContent = { Text("用户脚本管理") },
                supportingContent = { Text("骚扰拦截脚本的更新与导入") },
                leadingContent = { Icon(Icons.Outlined.Code, contentDescription = null) },
                modifier = Modifier.clickable { onNavigate("scripts") },
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
