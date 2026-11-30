package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.OcrFrameResult
import com.example.camera.TextRecognitionAnalyzer
import com.example.data.DownloadState
import com.example.data.EngineState
import com.example.data.LanguageOption
import com.example.ui.LlamaZUiState
import com.example.ui.components.HudOverlay
import com.example.ui.components.LlamaZBadge
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MutedZinc
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ReadyEmerald
import com.example.ui.theme.ReadyEmeraldBg
import com.example.ui.theme.SignalRed
import com.example.ui.theme.WarningAmber
import java.util.concurrent.Executors

@Composable
fun LiveCameraScreen(
    uiState: LlamaZUiState,
    onOcrFrame: (OcrFrameResult) -> Unit,
    onSnapOrUnfreeze: () -> Unit,
    onTranslateOcrNow: () -> Unit,
    onStopTranslation: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleAutoLive: (Boolean) -> Unit,
    onSwapLanguages: () -> Unit,
    onSelectLanguages: (String, String) -> Unit,
    onManualTranslate: (String) -> Unit,
    onSpeakTranslation: (String, String) -> Unit,
    onQuickInstallModel: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenModelHub: () -> Unit,
    onPauseCamera: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onShowMessage("Izin kamera ditolak. Anda masih bisa memakai Mode Teks Manual.")
        }
    }

    var showManualInputDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (hasCameraPermission) {
            CameraPreviewLayer(
                isTorchOn = uiState.isTorchOn,
                isFrozen = uiState.isFrozen,
                onOcrFrame = onOcrFrame,
                onPauseCamera = onPauseCamera,
                modifier = Modifier.fillMaxSize()
            )
            HudOverlay(
                blocks = uiState.ocrBlocks,
                imageWidth = uiState.ocrImageWidth,
                imageHeight = uiState.ocrImageHeight,
                isScanning = uiState.settings.autoTranslateLive && !uiState.isFrozen,
                isFrozen = uiState.isFrozen,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CameraPermissionFallback(
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenManualText = { showManualInputDialog = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
            )
        }

        // Top gradient scrim for HUD legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBlack.copy(alpha = 0.92f),
                            ObsidianBlack.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Bottom gradient scrim for translation deck
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(310.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ObsidianBlack.copy(alpha = 0.80f),
                            ObsidianBlack.copy(alpha = 0.97f)
                        )
                    )
                )
        )

        // Foreground HUD Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD Header + Language Switcher
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TopHudBar(
                    engineState = uiState.engineState,
                    isTorchOn = uiState.isTorchOn,
                    hasCameraPermission = hasCameraPermission,
                    onToggleTorch = onToggleTorch,
                    onOpenModelHub = onOpenModelHub
                )

                LanguageSelectorBar(
                    sourceLang = LanguageOption.fromCode(uiState.settings.sourceLangCode),
                    targetLang = LanguageOption.fromCode(uiState.settings.targetLangCode),
                    onSwap = onSwapLanguages,
                    onSelectSource = { srcCode ->
                        onSelectLanguages(srcCode, uiState.settings.targetLangCode)
                    },
                    onSelectTarget = { tgtCode ->
                        onSelectLanguages(uiState.settings.sourceLangCode, tgtCode)
                    }
                )
            }

            // Bottom Translation Result Card + Camera Action Controls
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TranslationHudCard(
                    uiState = uiState,
                    onQuickInstallModel = onQuickInstallModel,
                    onCancelDownload = onCancelDownload,
                    onOpenModelHub = onOpenModelHub,
                    onTranslateNow = onTranslateOcrNow,
                    onStopTranslation = onStopTranslation,
                    onCopy = { text ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("LlamaZ Translation", text))
                        onShowMessage("Terjemahan disalin ke papan klip.")
                    },
                    onSpeak = { text ->
                        onSpeakTranslation(text, uiState.settings.targetLangCode)
                    }
                )

                BottomActionDeck(
                    isAutoLive = uiState.settings.autoTranslateLive,
                    isFrozen = uiState.isFrozen,
                    isTranslating = uiState.isTranslating,
                    hasCameraPermission = hasCameraPermission,
                    onToggleAutoLive = onToggleAutoLive,
                    onSnapOrUnfreeze = onSnapOrUnfreeze,
                    onOpenManualInput = { showManualInputDialog = true }
                )
            }
        }
    }

    if (showManualInputDialog) {
        ManualTranslateDialog(
            initialText = uiState.ocrText,
            onDismiss = { showManualInputDialog = false },
            onSubmit = { text ->
                onManualTranslate(text)
                showManualInputDialog = false
            }
        )
    }
}

@Composable
private fun CameraPreviewLayer(
    isTorchOn: Boolean,
    isFrozen: Boolean,
    onOcrFrame: (OcrFrameResult) -> Unit,
    onPauseCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentIsFrozen by rememberUpdatedState(isFrozen)
    val currentOnPauseCamera by rememberUpdatedState(onPauseCamera)

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember { TextRecognitionAnalyzer(onOcrFrame) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(isFrozen) {
        analyzer.isPaused = isFrozen
    }

    LaunchedEffect(isTorchOn, boundCamera) {
        boundCamera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(isTorchOn)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        var disposed = false
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    analyzer.isPaused = true
                    boundCamera?.let { cam ->
                        if (cam.cameraInfo.hasFlashUnit()) {
                            cam.cameraControl.enableTorch(false)
                        }
                    }
                    currentOnPauseCamera()
                }
                Lifecycle.Event.ON_RESUME -> {
                    analyzer.isPaused = currentIsFrozen
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        val listener = Runnable {
            if (disposed || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.INITIALIZED)) {
                return@Runnable
            }
            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull()
                ?: return@Runnable

            val preview = Preview.Builder().build().apply {
                surfaceProvider = previewView.surfaceProvider
            }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .apply {
                    setAnalyzer(analyzerExecutor, analyzer)
                }

            val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                CameraSelector.DEFAULT_BACK_CAMERA
            } else {
                CameraSelector.DEFAULT_FRONT_CAMERA
            }

            runCatching {
                cameraProvider.unbindAll()
                boundCamera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            analyzer.isPaused = true
            if (cameraProviderFuture.isDone && !cameraProviderFuture.isCancelled) {
                runCatching {
                    cameraProviderFuture.get().unbindAll()
                }
            }
            boundCamera = null
            analyzer.close()
            analyzerExecutor.shutdownNow()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun TopHudBar(
    engineState: EngineState,
    isTorchOn: Boolean,
    hasCameraPermission: Boolean,
    onToggleTorch: () -> Unit,
    onOpenModelHub: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LlamaZBadge(size = 38.dp)
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "LLAMA",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                    Text(
                        text = "Z",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrimsonRed
                    )
                }
                Text(
                    text = "LIVE CAM · LLAMA.CPP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedZinc
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val (badgeBg, dotColor, statusText) = when (engineState) {
                is EngineState.Ready -> Triple(ReadyEmeraldBg, ReadyEmerald, engineState.modelName)
                is EngineState.Standby -> Triple(ElevatedSurface, ReadyEmerald, "RAM HEMAT · SIAP")
                is EngineState.Loading -> Triple(ElevatedSurface, WarningAmber, "MEMUAT...")
                is EngineState.Error -> Triple(CrimsonContainer, SignalRed, "ERROR")
                is EngineState.NoModel -> Triple(CrimsonContainer, CrimsonRed, "PASANG MODEL")
            }

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("engine_status_chip")
                    .clickable(onClick = onOpenModelHub),
                shape = RoundedCornerShape(50),
                color = badgeBg,
                border = BorderStroke(1.dp, dotColor.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 120.dp)
                    )
                }
            }

            if (hasCameraPermission) {
                Surface(
                    shape = CircleShape,
                    color = if (isTorchOn) CrimsonRed else CharcoalSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, if (isTorchOn) PureWhite else PanelBorder)
                ) {
                    IconButton(
                        onClick = onToggleTorch,
                        modifier = Modifier.testTag("torch_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Lampu kilat kamera",
                            tint = PureWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageSelectorBar(
    sourceLang: LanguageOption,
    targetLang: LanguageOption,
    onSwap: () -> Unit,
    onSelectSource: (String) -> Unit,
    onSelectTarget: (String) -> Unit
) {
    var sourceMenuExpanded by remember { mutableStateOf(false) }
    var targetMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("language_selector_bar"),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, PanelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Source Language Material 3 Dropdown Menu
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("source_language_dropdown_trigger")
                        .clickable { sourceMenuExpanded = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DARI",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedZinc
                        )
                        Text(
                            text = sourceLang.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Pilih bahasa sumber",
                        tint = MutedZinc
                    )
                }

                DropdownMenu(
                    expanded = sourceMenuExpanded,
                    onDismissRequest = { sourceMenuExpanded = false },
                    containerColor = CharcoalSurface,
                    border = BorderStroke(1.dp, PanelBorder),
                    modifier = Modifier
                        .widthIn(min = 200.dp)
                        .heightIn(max = 320.dp)
                        .testTag("source_language_dropdown_menu")
                ) {
                    LanguageOption.entries.forEach { lang ->
                        val isSelected = lang.code == sourceLang.code
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lang.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = CrimsonRed
                                    )
                                }
                            } else null,
                            colors = MenuDefaults.itemColors(
                                textColor = if (isSelected) PureWhite else MutedZinc,
                                trailingIconColor = CrimsonRed
                            ),
                            modifier = Modifier
                                .testTag("source_language_option_${lang.code}")
                                .background(if (isSelected) CrimsonContainer else Color.Transparent),
                            onClick = {
                                sourceMenuExpanded = false
                                onSelectSource(lang.code)
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onSwap,
                modifier = Modifier
                    .testTag("swap_languages_button")
                    .size(48.dp)
                    .background(CrimsonRed, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = "Tukar bahasa",
                    tint = PureWhite
                )
            }

            // Target Language Material 3 Dropdown Menu
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("target_language_dropdown_trigger")
                        .clickable { targetMenuExpanded = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Pilih bahasa target",
                        tint = CrimsonRed
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "KE",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonRed
                        )
                        Text(
                            text = targetLang.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                DropdownMenu(
                    expanded = targetMenuExpanded,
                    onDismissRequest = { targetMenuExpanded = false },
                    containerColor = CharcoalSurface,
                    border = BorderStroke(1.dp, CrimsonRed.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .widthIn(min = 210.dp)
                        .heightIn(max = 320.dp)
                        .testTag("target_language_dropdown_menu")
                ) {
                    LanguageOption.targetLanguages.forEach { lang ->
                        val isSelected = lang.code == targetLang.code
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lang.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = CrimsonRed
                                    )
                                }
                            } else null,
                            colors = MenuDefaults.itemColors(
                                textColor = if (isSelected) PureWhite else MutedZinc,
                                trailingIconColor = CrimsonRed
                            ),
                            modifier = Modifier
                                .testTag("target_language_option_${lang.code}")
                                .background(if (isSelected) CrimsonContainer else Color.Transparent),
                            onClick = {
                                targetMenuExpanded = false
                                onSelectTarget(lang.code)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranslationHudCard(
    uiState: LlamaZUiState,
    onQuickInstallModel: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenModelHub: () -> Unit,
    onTranslateNow: () -> Unit,
    onStopTranslation: () -> Unit,
    onCopy: (String) -> Unit,
    onSpeak: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CharcoalSurface.copy(alpha = 0.94f),
        border = BorderStroke(
            1.dp,
            if (uiState.isTranslating) CrimsonRed else PanelBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uiState.engineState is EngineState.NoModel || uiState.engineState is EngineState.Error) {
                val dl = uiState.downloadState as? DownloadState.Downloading
                if (dl != null) {
                    val downloadedMb = dl.downloadedBytes / (1024f * 1024f)
                    val totalMb = dl.totalBytes / (1024f * 1024f)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mengunduh Model Qwen 2.5 0.5B...",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                            TextButton(onClick = onCancelDownload) {
                                Text("Batal", color = SignalRed)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { dl.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = CrimsonRed,
                            trackColor = PanelBorder
                        )
                        Text(
                            text = String.format(
                                "%.1f / %.1f MB (%.1f MB/s)",
                                downloadedMb,
                                totalMb,
                                dl.speedMbps
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedZinc
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Model GGUF Belum Terpasang",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = "Pasang model ringan Qwen 2.5 0.5B (~339 MB) untuk terjemahan akurat Indonesia & multibahasa di llama.cpp.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedZinc
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onQuickInstallModel,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_install_hud_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonRed,
                                    contentColor = PureWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pasang Cepat",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenModelHub,
                                modifier = Modifier.testTag("setup_model_hud_button"),
                                border = BorderStroke(1.dp, PureWhite),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Pilih Model",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            } else if (uiState.engineState is EngineState.Loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = WarningAmber,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Memuat ${(uiState.engineState as EngineState.Loading).modelName} ke memori llama.cpp...",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite
                    )
                }
            }

            // Detected OCR Text Row with explicit Translate Now trigger
            if (uiState.ocrText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBlack.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(30.dp)
                            .background(PureWhite, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TEKS OCR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedZinc
                        )
                        Text(
                            text = uiState.ocrText.replace("\n", " "),
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val canTranslateEngine = uiState.engineState is EngineState.Ready ||
                        uiState.engineState is EngineState.Standby
                    if (canTranslateEngine && !uiState.isTranslating) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("translate_ocr_now_button")
                                .clickable(onClick = onTranslateNow),
                            shape = RoundedCornerShape(8.dp),
                            color = CrimsonContainer,
                            border = BorderStroke(1.dp, CrimsonRed)
                        ) {
                            Text(
                                text = "Terjemahkan",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            } else if (uiState.engineState is EngineState.Ready || uiState.engineState is EngineState.Standby) {
                Text(
                    text = "Arahkan kamera ke teks cetak atau ketuk TEKS untuk menerjemahkan kalimat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedZinc
                )
            }

            // Translated Output from llama.cpp
            AnimatedVisibility(
                visible = uiState.isTranslating ||
                    uiState.translatedText.isNotBlank() ||
                    uiState.translationError != null
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = PanelBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .heightIn(min = 34.dp)
                                .height(42.dp)
                                .background(CrimsonRed, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "TERJEMAHAN LLAMA.CPP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonRed
                                )
                                if (uiState.isTranslating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        color = CrimsonRed,
                                        strokeWidth = 2.dp
                                    )
                                } else if (uiState.tokensPerSec > 0f) {
                                    Text(
                                        text = String.format(
                                            "%.1f tok/s · %d ms",
                                            uiState.tokensPerSec,
                                            uiState.elapsedMs
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedZinc
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            if (uiState.translationError != null) {
                                Text(
                                    text = uiState.translationError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SignalRed
                                )
                            } else {
                                Text(
                                    text = uiState.translatedText.ifBlank { "Menghasilkan token..." },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PureWhite,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (uiState.isTranslating) {
                            IconButton(
                                onClick = onStopTranslation,
                                modifier = Modifier.testTag("stop_translation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Hentikan inferensi",
                                    tint = SignalRed
                                )
                            }
                        } else if (uiState.translatedText.isNotBlank()) {
                            Row {
                                IconButton(
                                    onClick = { onSpeak(uiState.translatedText) },
                                    modifier = Modifier.testTag("speak_translation_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Bacakan terjemahan",
                                        tint = PureWhite
                                    )
                                }
                                IconButton(
                                    onClick = { onCopy(uiState.translatedText) },
                                    modifier = Modifier.testTag("copy_translation_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Salin terjemahan",
                                        tint = PureWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomActionDeck(
    isAutoLive: Boolean,
    isFrozen: Boolean,
    isTranslating: Boolean,
    hasCameraPermission: Boolean,
    onToggleAutoLive: (Boolean) -> Unit,
    onSnapOrUnfreeze: () -> Unit,
    onOpenManualInput: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("auto_live_toggle")
                .clickable { onToggleAutoLive(!isAutoLive) },
            shape = RoundedCornerShape(50),
            color = if (isAutoLive) CrimsonContainer else CharcoalSurface,
            border = BorderStroke(1.dp, if (isAutoLive) CrimsonRed else PanelBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = if (isAutoLive) CrimsonRed else MutedZinc,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isAutoLive) "AUTO LIVE" else "MANUAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = PureWhite
                )
            }
        }

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(3.dp, PureWhite, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(if (isFrozen) PureWhite else CrimsonRed)
                .testTag("camera_shutter_button")
                .clickable(enabled = hasCameraPermission, onClick = onSnapOrUnfreeze),
            contentAlignment = Alignment.Center
        ) {
            if (isTranslating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = if (isFrozen) CrimsonRed else PureWhite,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = if (isFrozen) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (isFrozen) "Lanjutkan kamera" else "Bekukan dan terjemahkan",
                    tint = if (isFrozen) ObsidianBlack else PureWhite,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("manual_text_button")
                .clickable(onClick = onOpenManualInput),
            shape = RoundedCornerShape(50),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, PanelBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Keyboard,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "TEKS",
                    style = MaterialTheme.typography.labelMedium,
                    color = PureWhite
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    onRequestPermission: () -> Unit,
    onOpenManualText: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, PanelBorder),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(CrimsonContainer)
                        .border(1.5.dp, CrimsonRed, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite
                )

                Text(
                    text = stringResource(R.string.camera_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedZinc
                )

                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_camera_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonRed,
                        contentColor = PureWhite
                    )
                ) {
                    Text(
                        text = stringResource(R.string.grant_camera_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenManualText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("fallback_manual_text_button"),
                    border = BorderStroke(1.dp, PureWhite),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite)
                ) {
                    Text(
                        text = stringResource(R.string.manual_mode_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualTranslateDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    val samplePhrases = listOf(
        "Caution: Wet floor ahead. Watch your step.",
        "Open daily from 08:00 AM to 10:00 PM.",
        "Emergency exit only. Alarm will sound."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = PureWhite,
        textContentColor = PureWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = CrimsonRed
                    )
                    Text("Uji Terjemahan llama.cpp", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = MutedZinc)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_translate_input"),
                    placeholder = { Text("Masukkan teks yang ingin diterjemahkan...", color = MutedZinc) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonRed,
                        unfocusedBorderColor = PanelBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        cursorColor = CrimsonRed
                    )
                )
                Text(
                    text = "CONTOH CEPAT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedZinc
                )
                samplePhrases.forEach { sample ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { text = sample },
                        shape = RoundedCornerShape(8.dp),
                        color = ElevatedSurface,
                        border = BorderStroke(1.dp, PanelBorder)
                    ) {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("manual_translate_submit"),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed, contentColor = PureWhite)
            ) {
                Text("Terjemahkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MutedZinc)
            }
        }
    )
}
