package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.AppLanguage
import com.example.service.AccessibilityStatusHelper
import com.example.ui.AppStrings
import com.example.ui.MainViewModel
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShieldsScreen
import com.example.ui.theme.ShutoutTheme

enum class AppTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    SHIELDS(Icons.Rounded.Shield, Icons.Outlined.Shield),
    LOGS(Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS(Icons.Rounded.Settings, Icons.Outlined.Settings),
    ;

    fun label(lang: AppLanguage): String = when (this) {
        SHIELDS -> AppStrings.navShields(lang)
        LOGS -> AppStrings.navLogs(lang)
        SETTINGS -> AppStrings.navSettings(lang)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShutoutTheme {
                ShutoutApp()
            }
        }
    }
}

@Composable
fun ShutoutApp(
    viewModel: MainViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTab by rememberSaveable { mutableStateOf(AppTab.SHIELDS) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val lang = uiState.settings.language

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tab.label(lang)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel,
                                    )
                                },
                                label = { Text(tabLabel) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tab.label(lang)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel,
                                    )
                                },
                                label = { Text(tabLabel) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                    ) {
                        when (currentTab) {
                            AppTab.SHIELDS -> ShieldsScreen(
                                uiState = uiState,
                                onRuleSwitchToggled = viewModel::onRuleSwitchToggled,
                                onOpenLimitEditor = viewModel::openLimitEditor,
                                onCancelCooldown = viewModel::cancelCooldown,
                                onApplyLimitChange = viewModel::applyLimitChange,
                                onDismissLimitEditor = viewModel::dismissLimitEditor,
                                onOpenAccessibilitySettings = {
                                    AccessibilityStatusHelper.openAccessibilitySettings(context)
                                },
                            )

                            AppTab.LOGS -> LogsScreen(
                                uiState = uiState,
                                onClearLogs = viewModel::clearLogs,
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onOpenAccessibilitySettings = {
                                    AccessibilityStatusHelper.openAccessibilitySettings(context)
                                },
                                onUpdateLanguage = viewModel::updateLanguage,
                                onUpdateCooldownHours = viewModel::updateCooldownHours,
                                onUpdateOverlayEnabled = viewModel::updateOverlayEnabled,
                                onUpdateGoHomeOnBlock = viewModel::updateGoHomeOnBlock,
                                onUpdateInstagramPartialBlackout = viewModel::updateInstagramPartialBlackout,
                                onRunInterceptionTest = viewModel::runInterceptionTest,
                                onDismissTestPreview = viewModel::dismissTestPreview,
                            )
                        }
                    }
                }
            }
        }
    }
}
