package com.example.ui

import android.app.Application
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
import com.example.data.ModelDownloader
import com.example.data.SettingsDataStore
import com.example.data.TranslationRecord
import com.example.data.TranslationStreamEvent
import kotlinx.coroutines.Job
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
    private var lastAutoTranslateMs = 0L
    private var lastSubmittedOcrText = ""

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        initTts(application)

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
            if (activePath.isNotBlank() && File(activePath).exists()) {
                val installed = _uiState.value.installedModels.firstOrNull { it.filePath == activePath }
                val name = installed?.displayName ?: File(activePath).nameWithoutExtension
                llamaEngine.loadModel(
                    modelPath = activePath,
                    displayName = name,
                    threads = initialSettings.cpuThreads,
                    maxTokens = initialSettings.maxTokens,
                    temperature = initialSettings.temperature
                )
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

        _uiState.update {
            it.copy(
                ocrText = result.fullText,
                ocrBlocks = result.blocks
            )
        }

        if (!state.settings.autoTranslateLive) return
        if (state.engineState !is EngineState.Ready) return
        if (state.isTranslating) return

        val cleaned = result.fullText.trim()
        if (cleaned.length < 3) return

        val now = System.currentTimeMillis()
        val significantlyChanged = !cleaned.equals(lastSubmittedOcrText, ignoreCase = true)
        if (significantlyChanged && now - lastAutoTranslateMs >= 1600L) {
            lastAutoTranslateMs = now
            lastSubmittedOcrText = cleaned
            translateText(cleaned, saveToHistory = false)
        }
    }

    fun triggerManualSnapOrUnfreeze() {
        val current = _uiState.value
        if (current.isFrozen) {
            _uiState.update { it.copy(isFrozen = false) }
            return
        }

        val text = current.ocrText.trim()
        if (text.isBlank()) {
            _toastEvents.tryEmit("Tidak ada teks terdeteksi di kamera. Arahkan ke teks atau pakai Mode Teks.")
            return
        }
        _uiState.update { it.copy(isFrozen = true) }
        lastSubmittedOcrText = text
        translateText(text, saveToHistory = true)
    }

    fun translateCustomText(inputText: String) {
        val trimmed = inputText.trim()
        if (trimmed.isBlank()) return
        lastSubmittedOcrText = trimmed
        _uiState.update {
            it.copy(
                ocrText = trimmed,
                isFrozen = true
            )
        }
        translateText(trimmed, saveToHistory = true)
    }

    fun translateText(text: String, saveToHistory: Boolean) {
        val state = _uiState.value
        val engine = state.engineState
        if (engine !is EngineState.Ready) {
            _uiState.update {
                it.copy(
                    translationError = "Pasang & aktifkan model GGUF di tab Model GGUF terlebih dahulu.",
                    isTranslating = false
                )
            }
            return
        }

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
                                    modelName = engine.modelName,
                                    tokensPerSec = event.tokensPerSec,
                                    elapsedMs = event.elapsedMs,
                                    timestampMs = System.currentTimeMillis()
                                )
                            )
                        }
                    }

                    is TranslationStreamEvent.Failed -> {
                        _uiState.update {
                            it.copy(
                                isTranslating = false,
                                translationError = event.message
                            )
                        }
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

    fun setLanguages(sourceCode: String, targetCode: String) {
        viewModelScope.launch {
            settingsStore.setLanguages(sourceCode, targetCode)
            val currentText = _uiState.value.lastSourceTranslated.ifBlank { _uiState.value.ocrText }
            if (currentText.isNotBlank() && _uiState.value.engineState is EngineState.Ready) {
                translateText(currentText, saveToHistory = false)
            }
        }
    }

    fun swapLanguages() {
        val current = _uiState.value.settings
        if (current.sourceLangCode == LanguageOption.AUTO.code) {
            setLanguages(current.targetLangCode, LanguageOption.ENGLISH.code)
        } else {
            setLanguages(current.targetLangCode, current.sourceLangCode)
        }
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
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Gagal memuat model")
            }
        }
    }

    fun unloadCurrentModel() {
        viewModelScope.launch {
            translateJob?.cancel()
            llamaEngine.unloadModel()
            settingsStore.setActiveModelPath("")
            _toastEvents.tryEmit("Model dilepas dari memori.")
        }
    }

    fun deleteInstalledModel(model: InstalledModel) {
        viewModelScope.launch {
            val active = _uiState.value.engineState
            if (active is EngineState.Ready && active.modelPath == model.filePath) {
                llamaEngine.unloadModel()
                settingsStore.setActiveModelPath("")
            }
            downloader.deleteModel(model.filePath)
            refreshInstalledModels()
            _toastEvents.tryEmit("Model ${model.displayName} dihapus.")
        }
    }

    fun updateInferenceParams(threads: Int, maxTokens: Int, temperature: Float) {
        viewModelScope.launch {
            settingsStore.setInferenceParams(threads, maxTokens, temperature)
            llamaEngine.updateParameters(threads, maxTokens, temperature)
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
        translateJob?.cancel()
        downloadJob?.cancel()
        tts?.stop()
        tts?.shutdown()
    }
}
