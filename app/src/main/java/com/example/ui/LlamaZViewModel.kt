package com.example.ui

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.OcrFrameResult
import com.example.camera.RecognizedBlockOverlay
import com.example.data.DownloadState
import com.example.data.EngineState
import com.example.data.GgufModelSpec
import com.example.data.InstalledModel
import com.example.data.LanguageOption
import com.example.data.LlamaEngine
import com.example.data.LlamaZSettings
import com.example.data.ModelCatalog
import com.example.data.ModelDownloader
import com.example.data.SettingsDataStore
import com.example.data.TranslationRecord
import com.example.data.TranslationStreamEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

data class LlamaZUiState(
    val settings: LlamaZSettings = LlamaZSettings(),
    val engineState: EngineState = EngineState.NoModel,
    val installedModels: List<InstalledModel> = emptyList(),
    val downloadState: DownloadState = DownloadState.Idle,
    val isImportingFile: Boolean = false,
    val ocrText: String = "",
    val ocrBlocks: List<RecognizedBlockOverlay> = emptyList(),
    val ocrImageWidth: Float = 1080f,
    val ocrImageHeight: Float = 1920f,
    val isFrozen: Boolean = false,
    val isTorchOn: Boolean = false,
    val isTranslating: Boolean = false,
    val translatedText: String = "",
    val lastSourceTranslated: String = "",
    val tokensPerSec: Float = 0f,
    val elapsedMs: Long = 0L,
    val tokenCount: Int = 0,
    val translationError: String? = null,
    val history: List<TranslationRecord> = emptyList(),
    val isTtsSpeaking: Boolean = false
)

class LlamaZViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsDataStore(application)
    private val downloader = ModelDownloader(application)
    private val llamaEngine = LlamaEngine()

    private val _uiState = MutableStateFlow(LlamaZUiState())
    val uiState: StateFlow<LlamaZUiState> = _uiState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var downloadJob: Job? = null
    private var translateJob: Job? = null
    private var idleCleanupJob: Job? = null
    private var lastAutoTranslateMs = 0L
    private var lastSubmittedNormalizedOcr = ""
    private var lastCandidateOcr = ""
    private var candidateStableCount = 0

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    companion object {
        private const val IDLE_RAM_CLEANUP_MS = 25_000L
        private const val BACKGROUND_RAM_CLEANUP_MS = 5_000L
    }

    private val memoryCallbacks = object : ComponentCallbacks2 {
        @Suppress("DEPRECATION")
        override fun onTrimMemory(level: Int) {
            when {
                level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                    onCameraPaused()
                }
                level == 15 || // TRIM_MEMORY_RUNNING_CRITICAL
                    level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                    handleMemoryTrim(isCritical = true)
                }
                level == 10 -> { // TRIM_MEMORY_RUNNING_LOW
                    handleMemoryTrim(isCritical = false)
                }
            }
        }

        override fun onConfigurationChanged(newConfig: Configuration) = Unit

        override fun onLowMemory() {
            handleMemoryTrim(isCritical = true)
        }
    }

    init {
        initTts(application)
        application.registerComponentCallbacks(memoryCallbacks)

        viewModelScope.launch {
            llamaEngine.engineState.collect { engine ->
                _uiState.update { it.copy(engineState = engine) }
            }
        }

        viewModelScope.launch {
            settingsStore.historyFlow.collect { historyList ->
                _uiState.update { it.copy(history = historyList) }
            }
        }

        viewModelScope.launch {
            val initialSettings = settingsStore.settingsFlow.first()
            _uiState.update { it.copy(settings = initialSettings) }
            refreshInstalledModels()

            val activePath = initialSettings.activeModelPath
            val modelToLoad = when {
                activePath.isNotBlank() && File(activePath).exists() -> activePath
                _uiState.value.installedModels.isNotEmpty() -> _uiState.value.installedModels.first().filePath
                else -> ""
            }

            if (modelToLoad.isNotBlank()) {
                val installed = _uiState.value.installedModels.firstOrNull { it.filePath == modelToLoad }
                val name = installed?.displayName ?: File(modelToLoad).nameWithoutExtension
                val loaded = llamaEngine.loadModel(
                    modelPath = modelToLoad,
                    displayName = name,
                    threads = initialSettings.cpuThreads,
                    maxTokens = initialSettings.maxTokens,
                    temperature = initialSettings.temperature
                )
                if (loaded.isSuccess) {
                    scheduleIdleRamCleanup()
                }
            }

            settingsStore.settingsFlow.collect { updated ->
                _uiState.update { it.copy(settings = updated) }
            }
        }
    }

    private fun initTts(application: Application) {
        tts = TextToSpeech(application) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }

    fun refreshInstalledModels() {
        val models = downloader.listInstalledModels()
        _uiState.update { it.copy(installedModels = models) }
    }

    fun onOcrFrame(result: OcrFrameResult) {
        val state = _uiState.value
        if (state.isFrozen) return

        val sameText = result.fullText == state.ocrText
        val sameBlocks = result.blocks == state.ocrBlocks
        if (!sameText || !sameBlocks) {
            _uiState.update {
                it.copy(
                    ocrText = result.fullText,
                    ocrBlocks = result.blocks,
                    ocrImageWidth = result.imageWidth,
                    ocrImageHeight = result.imageHeight
                )
            }
        }

        if (!state.settings.autoTranslateLive) return
        if (state.engineState !is EngineState.Ready && state.engineState !is EngineState.Standby) return
        if (state.isTranslating) return

        val normalized = result.fullText.replace(Regex("\\s+"), " ").trim()
        if (normalized.length < 4 || !normalized.any { it.isLetter() }) {
            candidateStableCount = 0
            return
        }

        // Wait for 2 consecutive similar OCR frames before auto-translating to avoid flicker noise
        if (isTextSimilar(normalized, lastCandidateOcr)) {
            candidateStableCount++
        } else {
            lastCandidateOcr = normalized
            candidateStableCount = 1
        }
        if (candidateStableCount < 2) return

        val now = System.currentTimeMillis()
        val changedEnough = !isTextSimilar(normalized, lastSubmittedNormalizedOcr)
        if (changedEnough && now - lastAutoTranslateMs >= 2800L) {
            lastAutoTranslateMs = now
            lastSubmittedNormalizedOcr = normalized
            translateText(result.fullText.trim(), saveToHistory = false)
        }
    }

    fun onCameraPaused() {
        llamaEngine.cancelActiveGeneration()
        translateJob?.cancel()
        _uiState.update {
            it.copy(
                isTranslating = false,
                isTorchOn = false,
                ocrBlocks = emptyList()
            )
        }
        if (_uiState.value.settings.autoCleanRam && _uiState.value.engineState is EngineState.Ready) {
            scheduleIdleRamCleanup(BACKGROUND_RAM_CLEANUP_MS)
        }
    }

    private fun handleMemoryTrim(isCritical: Boolean) {
        llamaEngine.cancelActiveGeneration()
        translateJob?.cancel()
        idleCleanupJob?.cancel()
        val wasAutoLive = _uiState.value.settings.autoTranslateLive
        _uiState.update {
            it.copy(
                isTranslating = false,
                ocrBlocks = emptyList()
            )
        }
        if (isCritical && wasAutoLive) {
            setAutoTranslateLive(false)
        }
        if (isCritical || _uiState.value.settings.autoCleanRam) {
            viewModelScope.launch {
                val released = llamaEngine.releaseMemoryStandby()
                if (released && isCritical) {
                    _toastEvents.tryEmit("RAM llama.cpp dibersihkan otomatis agar aplikasi tetap stabil.")
                }
            }
        }
    }

    private fun scheduleIdleRamCleanup(delayMs: Long = IDLE_RAM_CLEANUP_MS) {
        idleCleanupJob?.cancel()
        if (!_uiState.value.settings.autoCleanRam) return
        idleCleanupJob = viewModelScope.launch {
            delay(delayMs)
            val current = _uiState.value
            if (!current.isTranslating &&
                current.settings.autoCleanRam &&
                current.engineState is EngineState.Ready
            ) {
                llamaEngine.releaseMemoryStandby()
            }
        }
    }

    private fun isTextSimilar(a: String, b: String): Boolean {
        if (a.isBlank() || b.isBlank()) return false
        val na = a.lowercase()
        val nb = b.lowercase()
        if (na == nb) return true
        val wordsA = na.split(" ").filter { it.isNotBlank() }.toSet()
        val wordsB = nb.split(" ").filter { it.isNotBlank() }.toSet()
        if (wordsA.isEmpty() || wordsB.isEmpty()) return false
        val intersection = wordsA.intersect(wordsB).size.toFloat()
        val union = wordsA.union(wordsB).size.toFloat()
        return (intersection / union) >= 0.80f
    }

    fun triggerManualSnapOrUnfreeze() {
        val current = _uiState.value
        if (current.isFrozen) {
            _uiState.update { it.copy(isFrozen = false) }
            return
        }

        val text = current.ocrText.trim()
        if (text.isBlank()) {
            _toastEvents.tryEmit("Tidak ada teks terdeteksi di kamera. Arahkan ke teks atau ketuk tombol TEKS.")
            return
        }
        _uiState.update { it.copy(isFrozen = true) }
        lastSubmittedNormalizedOcr = text.replace(Regex("\\s+"), " ").trim()
        translateText(text, saveToHistory = true)
    }

    fun translateCurrentOcrNow() {
        val text = _uiState.value.ocrText.trim()
        if (text.isBlank()) return
        lastSubmittedNormalizedOcr = text.replace(Regex("\\s+"), " ").trim()
        translateText(text, saveToHistory = true)
    }

    fun translateCustomText(inputText: String) {
        val trimmed = inputText.trim()
        if (trimmed.isBlank()) return
        lastSubmittedNormalizedOcr = trimmed.replace(Regex("\\s+"), " ").trim()
        _uiState.update {
            it.copy(
                ocrText = trimmed,
                isFrozen = true
            )
        }
        translateText(trimmed, saveToHistory = true)
    }

    fun stopTranslation() {
        llamaEngine.cancelActiveGeneration()
        translateJob?.cancel()
        _uiState.update { it.copy(isTranslating = false) }
        scheduleIdleRamCleanup()
    }

    fun translateText(text: String, saveToHistory: Boolean) {
        val state = _uiState.value
        val engine = state.engineState
        val modelNameForRecord = when (engine) {
            is EngineState.Ready -> engine.modelName
            is EngineState.Standby -> engine.modelName
            else -> {
                _uiState.update {
                    it.copy(
                        translationError = "Model GGUF belum terpasang. Ketuk tombol unduh di atas untuk memasang model ringan.",
                        isTranslating = false
                    )
                }
                return
            }
        }

        idleCleanupJob?.cancel()
        llamaEngine.cancelActiveGeneration()
        translateJob?.cancel()

        val sourceLang = LanguageOption.fromCode(state.settings.sourceLangCode)
        val targetLang = LanguageOption.fromCode(state.settings.targetLangCode)

        translateJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTranslating = true,
                    translatedText = "",
                    lastSourceTranslated = text,
                    translationError = null,
                    tokenCount = 0,
                    tokensPerSec = 0f,
                    elapsedMs = 0L
                )
            }

            llamaEngine.translateStream(text, sourceLang, targetLang).collect { event ->
                when (event) {
                    is TranslationStreamEvent.Delta -> {
                        _uiState.update {
                            it.copy(
                                isTranslating = true,
                                translatedText = event.accumulatedText,
                                tokenCount = event.tokenCount,
                                tokensPerSec = event.tokensPerSec,
                                elapsedMs = event.elapsedMs
                            )
                        }
                    }

                    is TranslationStreamEvent.Completed -> {
                        _uiState.update {
                            it.copy(
                                isTranslating = false,
                                translatedText = event.finalText,
                                tokenCount = event.tokenCount,
                                tokensPerSec = event.tokensPerSec,
                                elapsedMs = event.elapsedMs,
                                translationError = null
                            )
                        }
                        if (saveToHistory && event.finalText.isNotBlank()) {
                            settingsStore.appendHistory(
                                TranslationRecord(
                                    id = UUID.randomUUID().toString(),
                                    sourceText = text,
                                    translatedText = event.finalText,
                                    sourceLangCode = sourceLang.code,
                                    targetLangCode = targetLang.code,
                                    modelName = modelNameForRecord,
                                    tokensPerSec = event.tokensPerSec,
                                    elapsedMs = event.elapsedMs,
                                    timestampMs = System.currentTimeMillis()
                                )
                            )
                        }
                        scheduleIdleRamCleanup()
                    }

                    is TranslationStreamEvent.Failed -> {
                        _uiState.update {
                            it.copy(
                                isTranslating = false,
                                translationError = event.message
                            )
                        }
                        scheduleIdleRamCleanup()
                    }
                }
            }
        }
    }

    fun toggleTorch() {
        _uiState.update { it.copy(isTorchOn = !it.isTorchOn) }
    }

    fun setAutoTranslateLive(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoTranslateLive(enabled)
            if (enabled) {
                _uiState.update { it.copy(isFrozen = false) }
            }
        }
    }

    fun setTargetLanguage(targetCode: String) {
        val currentSource = _uiState.value.settings.sourceLangCode
        setLanguages(currentSource, targetCode)
    }

    fun setLanguages(sourceCode: String, targetCode: String) {
        val safeTarget = if (sourceCode == targetCode && sourceCode != LanguageOption.AUTO.code) {
            if (targetCode == LanguageOption.INDONESIAN.code) LanguageOption.ENGLISH.code
            else LanguageOption.INDONESIAN.code
        } else {
            targetCode
        }
        _uiState.update {
            it.copy(
                settings = it.settings.copy(
                    sourceLangCode = sourceCode,
                    targetLangCode = safeTarget
                )
            )
        }
        viewModelScope.launch {
            settingsStore.setLanguages(sourceCode, safeTarget)
            val currentText = _uiState.value.lastSourceTranslated.ifBlank { _uiState.value.ocrText }
            val eng = _uiState.value.engineState
            if (currentText.isNotBlank() && (eng is EngineState.Ready || eng is EngineState.Standby)) {
                translateText(currentText, saveToHistory = false)
            }
        }
    }

    fun swapLanguages() {
        val current = _uiState.value.settings
        if (current.sourceLangCode == LanguageOption.AUTO.code) {
            val newTarget = if (current.targetLangCode == LanguageOption.ENGLISH.code) {
                LanguageOption.INDONESIAN.code
            } else {
                LanguageOption.ENGLISH.code
            }
            setLanguages(current.targetLangCode, newTarget)
        } else {
            setLanguages(current.targetLangCode, current.sourceLangCode)
        }
    }

    fun quickInstallRecommendedModel() {
        val recommended = ModelCatalog.lightweightModels.firstOrNull { it.id == "qwen25-05b-q2k" }
            ?: ModelCatalog.lightweightModels.first()
        downloadModel(recommended)
    }

    fun downloadModel(spec: GgufModelSpec) {
        if (_uiState.value.downloadState is DownloadState.Downloading) {
            _toastEvents.tryEmit("Sedang mengunduh model lain.")
            return
        }
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            downloader.downloadModel(spec).collect { dlState ->
                _uiState.update { it.copy(downloadState = dlState) }
                if (dlState is DownloadState.Idle) {
                    refreshInstalledModels()
                    val installed = _uiState.value.installedModels.firstOrNull {
                        it.fileName.equals(spec.fileName, ignoreCase = true)
                    }
                    if (installed != null) {
                        activateModel(installed)
                        _toastEvents.tryEmit("${spec.name} selesai diunduh & aktif di llama.cpp")
                    }
                } else if (dlState is DownloadState.Error) {
                    _toastEvents.tryEmit(dlState.message)
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(downloadState = DownloadState.Idle) }
        _toastEvents.tryEmit("Unduhan dibatalkan.")
    }

    fun importLocalGguf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingFile = true) }
            val result = downloader.importLocalGguf(uri)
            _uiState.update { it.copy(isImportingFile = false) }
            result.onSuccess { model ->
                refreshInstalledModels()
                activateModel(model)
                _toastEvents.tryEmit("Berhasil mengimpor ${model.displayName}")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Gagal mengimpor file .gguf")
            }
        }
    }

    fun activateModel(model: InstalledModel) {
        viewModelScope.launch {
            val s = _uiState.value.settings
            val res = llamaEngine.loadModel(
                modelPath = model.filePath,
                displayName = model.displayName,
                threads = s.cpuThreads,
                maxTokens = s.maxTokens,
                temperature = s.temperature
            )
            res.onSuccess {
                settingsStore.setActiveModelPath(model.filePath)
                _toastEvents.tryEmit("llama.cpp aktif: ${model.displayName}")
                val existingText = _uiState.value.ocrText.trim()
                if (existingText.length >= 4 && existingText.any { it.isLetter() }) {
                    translateText(existingText, saveToHistory = false)
                } else {
                    scheduleIdleRamCleanup()
                }
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Gagal memuat model")
            }
        }
    }

    fun cleanRamNow() {
        viewModelScope.launch {
            idleCleanupJob?.cancel()
            translateJob?.cancel()
            _uiState.update { it.copy(isTranslating = false) }
            val released = llamaEngine.releaseMemoryStandby()
            if (released) {
                _toastEvents.tryEmit("RAM llama.cpp dibersihkan. Model otomatis dimuat saat menerjemahkan.")
            } else {
                _toastEvents.tryEmit("RAM llama.cpp sudah dalam kondisi bersih.")
            }
        }
    }

    fun setAutoCleanRam(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoCleanRam(enabled)
            if (enabled) {
                scheduleIdleRamCleanup()
                _toastEvents.tryEmit("Pembersihan RAM otomatis diaktifkan.")
            } else {
                idleCleanupJob?.cancel()
                _toastEvents.tryEmit("Pembersihan RAM otomatis dimatikan.")
            }
        }
    }

    fun unloadCurrentModel() {
        viewModelScope.launch {
            idleCleanupJob?.cancel()
            translateJob?.cancel()
            llamaEngine.unloadModel()
            settingsStore.setActiveModelPath("")
            _toastEvents.tryEmit("Model dilepas dari memori.")
        }
    }

    fun deleteInstalledModel(model: InstalledModel) {
        viewModelScope.launch {
            val active = _uiState.value.engineState
            val matchesActive = (active is EngineState.Ready && active.modelPath == model.filePath) ||
                (active is EngineState.Standby && active.modelPath == model.filePath)
            if (matchesActive) {
                idleCleanupJob?.cancel()
                llamaEngine.unloadModel()
                settingsStore.setActiveModelPath("")
            }
            downloader.deleteModel(model.filePath)
            refreshInstalledModels()
            _toastEvents.tryEmit("Model ${model.displayName} dihapus.")
        }
    }

    fun updateInferenceParams(threads: Int, maxTokens: Int, temperature: Float) {
        val safeThreads = threads.coerceIn(1, 6)
        val safeMaxTokens = maxTokens.coerceIn(32, 256)
        viewModelScope.launch {
            settingsStore.setInferenceParams(safeThreads, safeMaxTokens, temperature)
            llamaEngine.updateParameters(safeThreads, safeMaxTokens, temperature)
        }
    }

    fun speakText(text: String, langCode: String) {
        val engine = tts ?: return
        if (!ttsReady || text.isBlank()) return
        val lang = LanguageOption.fromCode(langCode)
        val locale = Locale.forLanguageTag(lang.localeTag)
        engine.language = locale
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "llamaz_tts_${System.currentTimeMillis()}")
        _toastEvents.tryEmit("Membacakan terjemahan (${lang.displayName})...")
    }

    fun clearHistory() {
        viewModelScope.launch {
            settingsStore.clearHistory()
            _toastEvents.tryEmit("Riwayat terjemahan dibersihkan.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        getApplication<Application>().unregisterComponentCallbacks(memoryCallbacks)
        idleCleanupJob?.cancel()
        llamaEngine.cancelActiveGeneration()
        translateJob?.cancel()
        downloadJob?.cancel()
        tts?.stop()
        tts?.shutdown()
    }
}
