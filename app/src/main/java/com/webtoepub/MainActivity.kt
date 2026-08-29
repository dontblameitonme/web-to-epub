package com.webtoepub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.webtoepub.data.settings.AppSettings
import com.webtoepub.data.settings.DarkThemeMode
import com.webtoepub.ui.home.HomeScreen
import com.webtoepub.ui.home.HomeViewModel
import com.webtoepub.ui.preview.PreviewScreen
import com.webtoepub.ui.preview.PreviewViewModel
import com.webtoepub.ui.settings.ScriptsScreen
import com.webtoepub.ui.settings.ScriptsViewModel
import com.webtoepub.ui.settings.SettingsScreen
import com.webtoepub.ui.settings.SettingsViewModel
import com.webtoepub.ui.theme.WebToEpubTheme

object Routes {
    const val HOME = "home"
    const val PREVIEW = "preview"
    const val SETTINGS = "settings"
    const val SCRIPTS = "scripts"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WebToEpubApp
        setContent {
            val settings by app.container.settingsRepository.settings
                .collectAsState(initial = AppSettings())
            val darkTheme = when (settings.darkTheme) {
                DarkThemeMode.SYSTEM -> isSystemInDarkTheme()
                DarkThemeMode.LIGHT -> false
                DarkThemeMode.DARK -> true
            }
            WebToEpubTheme(darkTheme = darkTheme) {
                AppNavHost(app.container)
            }
        }
    }
}

@Composable
fun AppNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            val viewModel: HomeViewModel = viewModel(
                factory = viewModelFactory { initializer { HomeViewModel(container) } }
            )
            HomeScreen(viewModel = viewModel, onNavigate = { navController.navigate(it) })
        }
        composable(Routes.PREVIEW) {
            val viewModel: PreviewViewModel = viewModel(
                factory = viewModelFactory { initializer { PreviewViewModel(container) } }
            )
            PreviewScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            val viewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory { initializer { SettingsViewModel(container) } }
            )
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigate = { navController.navigate(it) },
            )
        }
        composable(Routes.SCRIPTS) {
            val viewModel: ScriptsViewModel = viewModel(
                factory = viewModelFactory { initializer { ScriptsViewModel(container) } }
            )
            ScriptsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
