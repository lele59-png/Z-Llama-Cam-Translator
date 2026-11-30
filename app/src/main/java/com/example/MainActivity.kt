package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LlamaZViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveCameraScreen
import com.example.ui.screens.ModelHubScreen
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.LlamaZTheme
import com.example.ui.theme.MutedZinc
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.launch

enum class LlamaZTab {
    CAMERA,
    MODELS,
    HISTORY
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#09090B"))
        )
        setContent {
            LlamaZTheme {
                LlamaZApp()
            }
        }
    }
}

@Composable
fun LlamaZApp(
    viewModel: LlamaZViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(LlamaZTab.CAMERA) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Handle system back on non-primary tabs to return to Camera
    BackHandler(enabled = currentTab != LlamaZTab.CAMERA) {
        currentTab = LlamaZTab.CAMERA
    }

    LaunchedEffect(currentTab) {
        if (currentTab != LlamaZTab.CAMERA) {
            viewModel.onCameraPaused()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = CharcoalSurface,
                    contentColor = PureWhite,
                    actionColor = CrimsonRed
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianBlack,
                contentColor = PureWhite,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == LlamaZTab.CAMERA,
                    onClick = { currentTab = LlamaZTab.CAMERA },
                    modifier = Modifier.testTag("nav_tab_camera"),
                    icon = {
                        Icon(
                            imageVector = if (currentTab == LlamaZTab.CAMERA) Icons.Filled.CameraAlt else Icons.Outlined.CameraAlt,
                            contentDescription = stringResource(R.string.nav_camera)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_camera)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PureWhite,
                        selectedTextColor = PureWhite,
                        indicatorColor = CrimsonRed,
                        unselectedIconColor = MutedZinc,
                        unselectedTextColor = MutedZinc
                    )
                )
                NavigationBarItem(
                    selected = currentTab == LlamaZTab.MODELS,
                    onClick = { currentTab = LlamaZTab.MODELS },
                    modifier = Modifier.testTag("nav_tab_models"),
                    icon = {
                        Icon(
                            imageVector = if (currentTab == LlamaZTab.MODELS) Icons.Filled.Memory else Icons.Outlined.Memory,
                            contentDescription = stringResource(R.string.nav_models)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_models)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PureWhite,
                        selectedTextColor = PureWhite,
                        indicatorColor = CrimsonRed,
                        unselectedIconColor = MutedZinc,
                        unselectedTextColor = MutedZinc
                    )
                )
                NavigationBarItem(
                    selected = currentTab == LlamaZTab.HISTORY,
                    onClick = { currentTab = LlamaZTab.HISTORY },
                    modifier = Modifier.testTag("nav_tab_history"),
                    icon = {
                        Icon(
                            imageVector = if (currentTab == LlamaZTab.HISTORY) Icons.Filled.History else Icons.Outlined.History,
                            contentDescription = stringResource(R.string.nav_history)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_history)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PureWhite,
                        selectedTextColor = PureWhite,
                        indicatorColor = CrimsonRed,
                        unselectedIconColor = MutedZinc,
                        unselectedTextColor = MutedZinc
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .background(ObsidianBlack)
        ) {
            when (currentTab) {
                LlamaZTab.CAMERA -> LiveCameraScreen(
                    uiState = uiState,
                    onOcrFrame = viewModel::onOcrFrame,
                    onSnapOrUnfreeze = viewModel::triggerManualSnapOrUnfreeze,
                    onTranslateOcrNow = viewModel::translateCurrentOcrNow,
                    onStopTranslation = viewModel::stopTranslation,
                    onToggleTorch = viewModel::toggleTorch,
                    onToggleAutoLive = viewModel::setAutoTranslateLive,
                    onSwapLanguages = viewModel::swapLanguages,
                    onSelectLanguages = viewModel::setLanguages,
                    onManualTranslate = viewModel::translateCustomText,
                    onSpeakTranslation = viewModel::speakText,
                    onQuickInstallModel = viewModel::quickInstallRecommendedModel,
                    onCancelDownload = viewModel::cancelDownload,
                    onOpenModelHub = { currentTab = LlamaZTab.MODELS },
                    onPauseCamera = viewModel::onCameraPaused,
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )

                LlamaZTab.MODELS -> ModelHubScreen(
                    uiState = uiState,
                    onDownloadModel = viewModel::downloadModel,
                    onCancelDownload = viewModel::cancelDownload,
                    onImportLocalGguf = viewModel::importLocalGguf,
                    onActivateModel = viewModel::activateModel,
                    onCleanRamNow = viewModel::cleanRamNow,
                    onToggleAutoCleanRam = viewModel::setAutoCleanRam,
                    onUnloadModel = viewModel::unloadCurrentModel,
                    onDeleteModel = viewModel::deleteInstalledModel,
                    onUpdateParams = viewModel::updateInferenceParams
                )

                LlamaZTab.HISTORY -> HistoryScreen(
                    history = uiState.history,
                    onSpeak = viewModel::speakText,
                    onClearHistory = viewModel::clearHistory,
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
        }
    }
}
