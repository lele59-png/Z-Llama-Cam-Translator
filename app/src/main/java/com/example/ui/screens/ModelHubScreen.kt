package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadState
import com.example.data.EngineState
import com.example.data.GgufModelSpec
import com.example.data.InstalledModel
import com.example.data.ModelCatalog
import com.example.ui.LlamaZUiState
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
import kotlin.math.roundToInt

@Composable
fun ModelHubScreen(
    uiState: LlamaZUiState,
    onDownloadModel: (GgufModelSpec) -> Unit,
    onCancelDownload: () -> Unit,
    onImportLocalGguf: (Uri) -> Unit,
    onActivateModel: (InstalledModel) -> Unit,
    onCleanRamNow: () -> Unit,
    onToggleAutoCleanRam: (Boolean) -> Unit,
    onUnloadModel: () -> Unit,
    onDeleteModel: (InstalledModel) -> Unit,
    onUpdateParams: (Int, Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportLocalGguf(uri)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, PanelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.height(176.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_llamaz_banner),
                            contentDescription = "Ilustrasi LlamaZ kamera dan mesin llama.cpp",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            ObsidianBlack.copy(alpha = 0.72f),
                                            ObsidianBlack.copy(alpha = 0.96f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CrimsonRed
                            ) {
                                Text(
                                    text = "NATIVE C++ · LLAMA.CPP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "Pusat Model GGUF Ringan",
                                style = MaterialTheme.typography.headlineSmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Jalankan terjemahan 100% offline di CPU ponsel Anda tanpa internet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedZinc
                            )
                        }
                    }
                }
            }
        }

        // Active Engine Status & Tuning Card
        item {
            EngineControlCard(
                uiState = uiState,
                onCleanRamNow = onCleanRamNow,
                onToggleAutoCleanRam = onToggleAutoCleanRam,
                onUnloadModel = onUnloadModel,
                onUpdateParams = onUpdateParams,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            )
        }

        // Import Local GGUF Button (Zero-permission SAF)
        item {
            OutlinedButton(
                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                enabled = !uiState.isImportingFile,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("import_gguf_button"),
                border = BorderStroke(1.dp, PureWhite),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite)
            ) {
                if (uiState.isImportingFile) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = CrimsonRed,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Mengimpor file .gguf...")
                } else {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = CrimsonRed
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.import_gguf_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Custom / Imported Models Section
        val customInstalled = uiState.installedModels.filter { !it.isBuiltInCatalog }
        if (customInstalled.isNotEmpty()) {
            item {
                Text(
                    text = "MODEL LOKAL IMPOR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedZinc,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                )
            }
            items(customInstalled, key = { it.filePath }) { model ->
                InstalledCustomModelCard(
                    model = model,
                    isActive = (uiState.engineState as? EngineState.Ready)?.modelPath == model.filePath,
                    onActivate = { onActivateModel(model) },
                    onDelete = { onDeleteModel(model) },
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                )
            }
        }

        // Curated Lightweight GGUF Catalog
        item {
            Text(
                text = "KATALOG MODEL RINGAN TERPILIH",
                style = MaterialTheme.typography.labelMedium,
                color = CrimsonRed,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            )
        }

        items(ModelCatalog.lightweightModels, key = { it.id }) { spec ->
            val installed = uiState.installedModels.firstOrNull {
                it.fileName.equals(spec.fileName, ignoreCase = true)
            }
            val isActive = installed != null &&
                (uiState.engineState as? EngineState.Ready)?.modelPath == installed.filePath
            val dl = uiState.downloadState as? DownloadState.Downloading
            val isDownloadingThis = dl?.modelId == spec.id

            CatalogModelCard(
                spec = spec,
                installed = installed,
                isActive = isActive,
                isLoadingThis = (uiState.engineState as? EngineState.Loading)?.modelName == spec.name,
                downloadProgress = if (isDownloadingThis) dl else null,
                isAnyDownloading = dl != null,
                onDownload = { onDownloadModel(spec) },
                onCancelDownload = onCancelDownload,
                onActivate = { installed?.let(onActivateModel) },
                onDelete = { installed?.let(onDeleteModel) },
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun EngineControlCard(
    uiState: LlamaZUiState,
    onCleanRamNow: () -> Unit,
    onToggleAutoCleanRam: (Boolean) -> Unit,
    onUnloadModel: () -> Unit,
    onUpdateParams: (Int, Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, PanelBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = CrimsonRed
                        )
                    }
                    Column {
                        Text(
                            text = "Status Engine llama.cpp",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        val statusLine = when (val eng = uiState.engineState) {
                            is EngineState.Ready -> "Aktif di RAM: ${eng.modelName}"
                            is EngineState.Standby -> "Standby (RAM bersih): ${eng.modelName}"
                            is EngineState.Loading -> "Memuat ${eng.modelName}..."
                            is EngineState.Error -> eng.message
                            EngineState.NoModel -> "Belum ada model aktif di memori"
                        }
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = when (uiState.engineState) {
                                is EngineState.Ready -> ReadyEmerald
                                is EngineState.Standby -> PureWhite
                                is EngineState.Loading -> WarningAmber
                                is EngineState.Error -> SignalRed
                                EngineState.NoModel -> MutedZinc
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.engineState is EngineState.Ready) {
                        IconButton(
                            onClick = onCleanRamNow,
                            modifier = Modifier.testTag("clean_ram_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = "Bersihkan RAM llama.cpp sekarang",
                                tint = PureWhite
                            )
                        }
                    }
                    if (uiState.engineState is EngineState.Ready || uiState.engineState is EngineState.Standby) {
                        IconButton(
                            onClick = onUnloadModel,
                            modifier = Modifier.testTag("unload_model_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = "Lepas model dari memori",
                                tint = SignalRed
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = PanelBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Auto Bersih RAM llama.cpp",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PureWhite
                    )
                    Text(
                        text = "Bebaskan RAM otomatis setelah 25 dtk idle atau saat memori rendah, lalu muat ulang otomatis saat menerjemahkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedZinc
                    )
                }
                Switch(
                    checked = uiState.settings.autoCleanRam,
                    onCheckedChange = onToggleAutoCleanRam,
                    modifier = Modifier.testTag("auto_clean_ram_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureWhite,
                        checkedTrackColor = CrimsonRed,
                        uncheckedThumbColor = MutedZinc,
                        uncheckedTrackColor = ElevatedSurface,
                        uncheckedBorderColor = PanelBorder
                    )
                )
            }

            // CPU Threads & Max Tokens Sliders
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("CPU Threads", style = MaterialTheme.typography.bodySmall, color = MutedZinc)
                    Text(
                        "${uiState.settings.cpuThreads} threads",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite
                    )
                }
                Slider(
                    value = uiState.settings.cpuThreads.coerceIn(1, 6).toFloat(),
                    onValueChange = {
                        onUpdateParams(
                            it.roundToInt().coerceIn(1, 6),
                            uiState.settings.maxTokens,
                            uiState.settings.temperature
                        )
                    },
                    valueRange = 1f..6f,
                    steps = 4,
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = CrimsonRed,
                        inactiveTrackColor = PanelBorder
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max Output Token", style = MaterialTheme.typography.bodySmall, color = MutedZinc)
                    Text(
                        "${uiState.settings.maxTokens} tok",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite
                    )
                }
                Slider(
                    value = uiState.settings.maxTokens.coerceIn(64, 256).toFloat(),
                    onValueChange = {
                        onUpdateParams(
                            uiState.settings.cpuThreads,
                            ((it / 32f).roundToInt() * 32).coerceIn(64, 256),
                            uiState.settings.temperature
                        )
                    },
                    valueRange = 64f..256f,
                    steps = 5,
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = CrimsonRed,
                        inactiveTrackColor = PanelBorder
                    )
                )
            }
        }
    }
}

@Composable
private fun CatalogModelCard(
    spec: GgufModelSpec,
    installed: InstalledModel?,
    isActive: Boolean,
    isLoadingThis: Boolean,
    downloadProgress: DownloadState.Downloading?,
    isAnyDownloading: Boolean,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = CharcoalSurface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) CrimsonRed else PanelBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isActive) ReadyEmeraldBg else CrimsonContainer,
                    border = BorderStroke(1.dp, if (isActive) ReadyEmerald else CrimsonRed)
                ) {
                    Text(
                        text = if (isActive) "AKTIF DI LLAMA.CPP" else spec.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "${spec.paramsLabel} · ${spec.quantLabel} · ~${spec.approxSizeMb} MB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedZinc
                )
            }

            Text(
                text = spec.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = PureWhite
            )

            Text(
                text = spec.description,
                style = MaterialTheme.typography.bodySmall,
                color = MutedZinc
            )

            if (downloadProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { downloadProgress.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = CrimsonRed,
                        trackColor = PanelBorder
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val downloadedMb = downloadProgress.downloadedBytes / (1024f * 1024f)
                        val totalMb = downloadProgress.totalBytes / (1024f * 1024f)
                        Text(
                            text = String.format(
                                "%.1f / %.1f MB (%.1f MB/s)",
                                downloadedMb,
                                totalMb,
                                downloadProgress.speedMbps
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite
                        )
                        IconButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.testTag("cancel_download_${spec.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Batalkan unduhan",
                                tint = SignalRed
                            )
                        }
                    }
                }
            } else if (installed != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onActivate,
                        enabled = !isActive && !isLoadingThis,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("activate_model_${spec.id}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActive) ElevatedSurface else CrimsonRed,
                            contentColor = PureWhite,
                            disabledContainerColor = ElevatedSurface,
                            disabledContentColor = ReadyEmerald
                        )
                    ) {
                        if (isLoadingThis) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = PureWhite,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memuat...")
                        } else if (isActive) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ReadyEmerald)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sedang Aktif")
                        } else {
                            Icon(Icons.Default.Bolt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Jalankan Model")
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_model_${spec.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus file model",
                            tint = MutedZinc
                        )
                    }
                }
            } else {
                Button(
                    onClick = onDownload,
                    enabled = !isAnyDownloading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_model_${spec.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = ObsidianBlack,
                        disabledContainerColor = ElevatedSurface,
                        disabledContentColor = MutedZinc
                    )
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unduh & Pasang (${spec.approxSizeMb} MB)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledCustomModelCard(
    model: InstalledModel,
    isActive: Boolean,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizeMb = model.sizeBytes / (1024f * 1024f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, if (isActive) CrimsonRed else PanelBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = String.format("%.1f MB · GGUF Lokal", sizeMb),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedZinc
                )
            }
            Button(
                onClick = onActivate,
                enabled = !isActive,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonRed,
                    contentColor = PureWhite,
                    disabledContainerColor = ReadyEmeraldBg,
                    disabledContentColor = ReadyEmerald
                )
            ) {
                Text(if (isActive) "Aktif" else "Pakai")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus model", tint = MutedZinc)
            }
        }
    }
}
