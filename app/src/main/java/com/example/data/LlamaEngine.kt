package com.example.data

import com.llamatik.library.platform.GenStream
import com.llamatik.library.platform.LlamaBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

sealed interface EngineState {
    data object NoModel : EngineState
    data class Loading(val modelName: String) : EngineState
    data class Ready(val modelName: String, val modelPath: String) : EngineState
    data class Standby(val modelName: String, val modelPath: String) : EngineState
    data class Error(val message: String) : EngineState
}

sealed interface TranslationStreamEvent {
    data class Delta(
        val accumulatedText: String,
        val tokenCount: Int,
        val tokensPerSec: Float,
        val elapsedMs: Long
    ) : TranslationStreamEvent

    data class Completed(
        val finalText: String,
        val tokenCount: Int,
        val tokensPerSec: Float,
        val elapsedMs: Long
    ) : TranslationStreamEvent

    data class Failed(val message: String) : TranslationStreamEvent
}

class LlamaEngine {

    private val engineMutex = Mutex()

    private val _engineState = MutableStateFlow<EngineState>(EngineState.NoModel)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    private var loadedPath: String? = null
    private var lastThreads: Int = 4
    private var lastMaxTokens: Int = 128
    private var lastTemperature: Float = 0.2f

    suspend fun loadModel(
        modelPath: String,
        displayName: String,
        threads: Int,
        maxTokens: Int,
        temperature: Float
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { LlamaBridge.nativeCancelGenerate() }
        engineMutex.withLock {
            runCatching {
                val file = File(modelPath)
                require(isValidGguf(file)) {
                    "File model GGUF tidak valid atau belum selesai diunduh."
                }
                if (loadedPath == modelPath && _engineState.value is EngineState.Ready) {
                    applyParamsLocked(threads, maxTokens, temperature)
                    return@runCatching
                }

                _engineState.value = EngineState.Loading(displayName)
                if (loadedPath != null) {
                    runCatching { LlamaBridge.shutdown() }
                    loadedPath = null
                }

                applyParamsLocked(threads, maxTokens, temperature)
                val initialized = LlamaBridge.initGenerateModel(modelPath)
                check(initialized) {
                    "llama.cpp gagal memuat model GGUF. Pastikan RAM perangkat mencukupi."
                }
                loadedPath = modelPath
                _engineState.value = EngineState.Ready(displayName, modelPath)
            }.onFailure { err ->
                loadedPath = null
                _engineState.value = EngineState.Error(err.message ?: "Gagal memuat model llama.cpp")
            }
        }
    }

    suspend fun updateParameters(threads: Int, maxTokens: Int, temperature: Float) =
        withContext(Dispatchers.IO) {
            engineMutex.withLock {
                applyParamsLocked(threads, maxTokens, temperature)
            }
        }

    fun cancelActiveGeneration() {
        runCatching { LlamaBridge.nativeCancelGenerate() }
    }

    private fun applyParamsLocked(threads: Int, maxTokens: Int, temperature: Float) {
        lastThreads = threads.coerceIn(1, 6)
        lastMaxTokens = maxTokens.coerceIn(32, 256)
        lastTemperature = temperature
        LlamaBridge.updateGenerateParams(
            temperature = lastTemperature,
            maxTokens = lastMaxTokens,
            topP = 0.9f,
            topK = 40,
            repeatPenalty = 1.15f,
            contextLength = 512,
            numThreads = lastThreads,
            useMmap = true,
            flashAttention = false,
            batchSize = 128
        )
    }

    suspend fun releaseMemoryStandby(): Boolean = withContext(Dispatchers.IO) {
        cancelActiveGeneration()
        engineMutex.withLock {
            val current = _engineState.value
            if (current is EngineState.Ready) {
                runCatching { LlamaBridge.shutdown() }
                loadedPath = null
                _engineState.value = EngineState.Standby(current.modelName, current.modelPath)
                true
            } else {
                false
            }
        }
    }

    fun translateStream(
        sourceText: String,
        sourceLang: LanguageOption,
        targetLang: LanguageOption
    ): Flow<TranslationStreamEvent> = channelFlow {
        val cleanedInput = sourceText
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(500)

        if (cleanedInput.isBlank()) {
            send(TranslationStreamEvent.Failed("Teks kosong."))
            return@channelFlow
        }

        val currentBeforeLock = _engineState.value
        if (currentBeforeLock !is EngineState.Ready && currentBeforeLock !is EngineState.Standby) {
            send(TranslationStreamEvent.Failed("Model GGUF belum dimuat ke llama.cpp."))
            return@channelFlow
        }

        // Ask any ongoing native generation to stop cleanly before waiting for the mutex
        cancelActiveGeneration()

        engineMutex.withLock {
            val lockedState = _engineState.value
            if (lockedState is EngineState.Standby) {
                _engineState.value = EngineState.Loading(lockedState.modelName)
                val reloadOk = runCatching {
                    val file = File(lockedState.modelPath)
                    require(isValidGguf(file)) {
                        "File model GGUF tidak valid atau terhapus."
                    }
                    applyParamsLocked(lastThreads, lastMaxTokens, lastTemperature)
                    val initialized = LlamaBridge.initGenerateModel(lockedState.modelPath)
                    check(initialized) {
                        "llama.cpp gagal memuat ulang model GGUF ke RAM."
                    }
                    loadedPath = lockedState.modelPath
                    _engineState.value = EngineState.Ready(lockedState.modelName, lockedState.modelPath)
                }.onFailure { err ->
                    loadedPath = null
                    _engineState.value = EngineState.Error(err.message ?: "Gagal memuat ulang model")
                    send(TranslationStreamEvent.Failed(err.message ?: "Gagal memuat ulang model"))
                }.isSuccess
                if (!reloadOk) return@withLock
            } else if (lockedState !is EngineState.Ready) {
                send(TranslationStreamEvent.Failed("Model GGUF belum siap."))
                return@withLock
            }

            val startMs = System.currentTimeMillis()
            val builder = StringBuilder()
            var chunkCount = 0

            val sourceClause = if (sourceLang == LanguageOption.AUTO) {
                "the detected language"
            } else {
                sourceLang.englishPromptName
            }

            val systemPrompt =
                "You are a precise offline translator. Translate from $sourceClause into ${targetLang.englishPromptName}. " +
                    "Output ONLY the final ${targetLang.englishPromptName} translation. " +
                    "Do not add quotes, notes, or explanations."

            val contextBlock =
                "Translation task: convert input text directly into natural ${targetLang.englishPromptName}."

            val userPrompt =
                "Translate into ${targetLang.englishPromptName}:\n$cleanedInput"

            suspendCancellableCoroutine<Unit> { cont ->
                val finished = AtomicBoolean(false)

                cont.invokeOnCancellation {
                    cancelActiveGeneration()
                }

                try {
                    LlamaBridge.generateStreamWithContext(
                        systemPrompt = systemPrompt,
                        contextBlock = contextBlock,
                        userPrompt = userPrompt,
                        callback = object : GenStream {
                            override fun onDelta(text: String) {
                                if (finished.get()) return
                                builder.append(text)
                                chunkCount++
                                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                                val tps = chunkCount.toFloat() / (elapsed / 1000f)
                                val cleaned = cleanOutput(builder.toString())
                                if (cleaned.isNotEmpty()) {
                                    trySend(
                                        TranslationStreamEvent.Delta(
                                            accumulatedText = cleaned,
                                            tokenCount = chunkCount,
                                            tokensPerSec = tps,
                                            elapsedMs = elapsed
                                        )
                                    )
                                }
                            }

                            override fun onComplete() {
                                if (!finished.compareAndSet(false, true)) return
                                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                                val tps = chunkCount.toFloat() / (elapsed / 1000f)
                                val finalOut = cleanOutput(builder.toString())
                                if (finalOut.isBlank()) {
                                    trySend(
                                        TranslationStreamEvent.Failed(
                                            "Model tidak menghasilkan teks. Coba pilih Qwen 2.5 0.5B atau ulangi."
                                        )
                                    )
                                } else {
                                    trySend(
                                        TranslationStreamEvent.Completed(
                                            finalText = finalOut,
                                            tokenCount = chunkCount,
                                            tokensPerSec = tps,
                                            elapsedMs = elapsed
                                        )
                                    )
                                }
                                if (cont.isActive) cont.resume(Unit)
                            }

                            override fun onError(message: String) {
                                if (!finished.compareAndSet(false, true)) return
                                trySend(
                                    TranslationStreamEvent.Failed(
                                        message.ifBlank { "Inferensi llama.cpp gagal" }
                                    )
                                )
                                if (cont.isActive) cont.resume(Unit)
                            }
                        }
                    )
                } catch (t: Throwable) {
                    if (finished.compareAndSet(false, true)) {
                        trySend(
                            TranslationStreamEvent.Failed(
                                t.message ?: "Terjadi kesalahan native llama.cpp"
                            )
                        )
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun unloadModel() = withContext(Dispatchers.IO) {
        cancelActiveGeneration()
        engineMutex.withLock {
            if (loadedPath != null) {
                runCatching { LlamaBridge.shutdown() }
                loadedPath = null
            }
            _engineState.value = EngineState.NoModel
        }
    }

    private fun isValidGguf(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 1_000_000L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                val read = fis.read(header)
                read == 4 &&
                    header[0] == 'G'.code.toByte() &&
                    header[1] == 'G'.code.toByte() &&
                    header[2] == 'U'.code.toByte() &&
                    header[3] == 'F'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun cleanOutput(raw: String): String {
        var text = raw
            .replace("<|im_start|>assistant", "")
            .replace("<|im_end|>", "")
            .replace("<|endoftext|>", "")
            .replace("<|eot_id|>", "")
            .replace("<start_of_turn>model", "")
            .replace("<end_of_turn>", "")
            .trim()

        val prefixes = listOf(
            "Translation:",
            "Translated text:",
            "Terjemahan:",
            "Output:",
            "Result:",
            "Answer:"
        )
        for (prefix in prefixes) {
            if (text.startsWith(prefix, ignoreCase = true)) {
                text = text.substring(prefix.length).trim()
            }
        }

        if (text.startsWith("\"") && text.endsWith("\"") && text.length >= 2) {
            text = text.substring(1, text.length - 1).trim()
        }
        return text
    }
}
