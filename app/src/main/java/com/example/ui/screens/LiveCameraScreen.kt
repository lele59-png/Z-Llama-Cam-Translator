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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.OcrFrameResult
import com.example.camera.TextRecognitionAnalyzer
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
    onToggleTorch: () -> Unit,
    onToggleAutoLive: (Boolean) -> Unit,
    onSwapLanguages: () -> Unit,
    onSelectLanguages: (String, String) -> Unit,
    onManualTranslate: (String) -> Unit,
    onSpeakTranslation: (String, String) -> Unit,
    onOpenModelHub: () -> Unit,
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

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showManualInputDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (hasCameraPermission) {
            CameraPreviewLayer(
                isTorchOn = uiState.isTorchOn,
                onOcrFrame = onOcrFrame,
                modifier = Modifier.fillMaxSize()
            )
            HudOverlay(
                blocks = uiState.ocrBlocks,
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
                .height(290.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ObsidianBlack.copy(alpha = 0.78f),
                            ObsidianBlack.copy(alpha = 0.96f)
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
                    onOpenPicker = { showLanguageDialog = true }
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
                    onOpenModelHub = onOpenModelHub,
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

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentSourceCode = uiState.settings.sourceLangCode,
            currentTargetCode = uiState.settings.targetLangCode,
            onDismiss = { showLanguageDialog = false },
            onApply = { src, tgt ->
                onSelectLanguages(src, tgt)
                showLanguageDialog = false
            }
        )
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
    onOcrFrame: (OcrFrameResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember { TextRecognitionAnalyzer(onOcrFrame) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(isTorchOn, boundCamera) {
        boundCamera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(isTorchOn)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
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
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
            analyzer.close()
            analyzerExecutor.shutdown()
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
            // Engine Status Chip
            val (badgeBg, dotColor, statusText) = when (engineState) {
                is EngineState.Ready -> Triple(ReadyEmeraldBg, ReadyEmerald, engineState.modelName)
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
    onOpenPicker: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("language_selector_bar"),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, PanelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenPicker)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column {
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

            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenPicker)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(horizontalAlignment = Alignment.End) {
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
        }
    }
}

@Composable
private fun TranslationHudCard(
    uiState: LlamaZUiState,
    onOpenModelHub: () -> Unit,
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
            if (uiState.engineState is EngineState.NoModel) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Model GGUF Belum Terpasang",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = "Pasang SmolLM2 135M (~105 MB) atau Gemma 3 270M agar llama.cpp menerjemahkan offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedZinc
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onOpenModelHub,
                        modifier = Modifier.testTag("setup_model_hud_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonRed,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.setup_model_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Detected OCR Text Row
            if (uiState.ocrText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBlack.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(28.dp)
                            .background(PureWhite, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OCR TERDETEKSI",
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
                }
            } else if (uiState.engineState is EngineState.Ready) {
                Text(
                    text = "Arahkan kamera ke teks cetak atau ketuk ikon keyboard untuk terjemahan manual...",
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
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (uiState.translatedText.isNotBlank()) {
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
        // Auto Live Toggle Pill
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

        // Tactile Crimson-White Shutter / Freeze Trigger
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

        // Manual Text Input / Quick Test Button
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
private fun LanguagePickerDialog(
    currentSourceCode: String,
    currentTargetCode: String,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit
) {
    var selectedSource by remember { mutableStateOf(currentSourceCode) }
    var selectedTarget by remember { mutableStateOf(currentTargetCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = PureWhite,
        textContentColor = PureWhite,
        title = {
            Text(
                text = "Pilih Bahasa Terjemahan",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "BAHASA SUMBER (OCR)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedZinc
                )
                LanguageOption.entries.forEach { lang ->
                    val isSelected = lang.code == selectedSource
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedSource = lang.code },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) CrimsonContainer else ElevatedSurface,
                        border = BorderStroke(1.dp, if (isSelected) CrimsonRed else PanelBorder)
                    ) {
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                HorizontalDivider(color = PanelBorder)

                Text(
                    text = "BAHASA TARGET (OUTPUT)",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonRed
                )
                LanguageOption.targetLanguages.forEach { lang ->
                    val isSelected = lang.code == selectedTarget
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTarget = lang.code },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) CrimsonContainer else ElevatedSurface,
                        border = BorderStroke(1.dp, if (isSelected) PureWhite else PanelBorder)
                    ) {
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedSource, selectedTarget) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed, contentColor = PureWhite)
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MutedZinc)
            }
        }
    )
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
