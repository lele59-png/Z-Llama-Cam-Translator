package com.example.data

import com.llamatik.library.platform.GenStream
import com.llamatik.library.platform.LlamaBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface EngineState {
    data object NoModel : EngineState
    data class Loading(val modelName: String) : EngineState
    data class Ready(val modelName: String, val modelPath: String) : EngineState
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

    suspend fun loadModel(
        modelPath: String,
        displayName: String,
        threads: Int,
        maxTokens: Int,
        temperature: Float
    ): Result<Unit> = withContext(Dispatchers.IO) {
        engineMutex.withLock {
            runCatching {
                val file = File(modelPath)
                require(file.exists() && file.length() > 1_000_000L) {
                    "File model GGUF tidak ditemukan atau rusak."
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

    private fun applyParamsLocked(threads: Int, maxTokens: Int, temperature: Float) {
        LlamaBridge.updateGenerateParams(
            temperature = temperature,
            maxTokens = maxTokens,
            topP = 0.9f,
            topK = 40,
            repeatPenalty = 1.1f,
            contextLength = 1024,
            numThreads = threads,
            useMmap = true,
            flashAttention = false,
            batchSize = 256
        )
    }

    fun translateStream(
        sourceText: String,
        sourceLang: LanguageOption,
        targetLang: LanguageOption
    ): Flow<TranslationStreamEvent> = callbackFlow {
        val cleanedInput = sourceText.trim().take(600)
        if (cleanedInput.isBlank()) {
            trySend(TranslationStreamEvent.Failed("Teks kosong."))
            close()
            return@callbackFlow
        }

        if (_engineState.value !is EngineState.Ready) {
            trySend(TranslationStreamEvent.Failed("Model GGUF belum dimuat ke llama.cpp."))
            close()
            return@callbackFlow
        }

        engineMutex.lock()
        val startMs = System.currentTimeMillis()
        val builder = StringBuilder()
        var chunkCount = 0

        val systemInstruction = buildString {
            append("You are an accurate, concise translator. ")
            if (sourceLang == LanguageOption.AUTO) {
                append("Detect the source language and translate the user's text into ${targetLang.englishPromptName}. ")
            } else {
                append("Translate the user's text from ${sourceLang.englishPromptName} into ${targetLang.englishPromptName}. ")
            }
            append("Output ONLY the translated text without quotes, explanations, or extra commentary.")
        }

        val userPrompt = "Text:\n$cleanedInput\n\nTranslation (${targetLang.englishPromptName}):"

        try {
            LlamaBridge.generateStreamWithContext(
                systemPrompt = systemInstruction,
                contextBlock = "",
                userPrompt = userPrompt,
                callback = object : GenStream {
                    override fun onDelta(text: String) {
                        builder.append(text)
                        chunkCount++
                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        val tps = chunkCount.toFloat() / (elapsed / 1000f)
                        trySend(
                            TranslationStreamEvent.Delta(
                                accumulatedText = cleanOutput(builder.toString()),
                                tokenCount = chunkCount,
                                tokensPerSec = tps,
                                elapsedMs = elapsed
                            )
                        )
                    }

                    override fun onComplete() {
                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        val tps = chunkCount.toFloat() / (elapsed / 1000f)
                        trySend(
                            TranslationStreamEvent.Completed(
                                finalText = cleanOutput(builder.toString()),
                                tokenCount = chunkCount,
                                tokensPerSec = tps,
                                elapsedMs = elapsed
                            )
                        )
                        if (engineMutex.isLocked) engineMutex.unlock()
                        close()
                    }

                    override fun onError(message: String) {
                        trySend(TranslationStreamEvent.Failed(message.ifBlank { "Inferensi llama.cpp gagal" }))
                        if (engineMutex.isLocked) engineMutex.unlock()
                        close()
                    }
                }
            )
        } catch (t: Throwable) {
            trySend(TranslationStreamEvent.Failed(t.message ?: "Terjadi kesalahan native llama.cpp"))
            if (engineMutex.isLocked) engineMutex.unlock()
            close()
        }

        awaitClose {
            if (engineMutex.isLocked) {
                runCatching { engineMutex.unlock() }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun unloadModel() = withContext(Dispatchers.IO) {
        engineMutex.withLock {
            if (loadedPath != null) {
                runCatching { LlamaBridge.shutdown() }
                loadedPath = null
            }
            _engineState.value = EngineState.NoModel
        }
    }

    private fun cleanOutput(raw: String): String {
        return raw
            .replace("<|im_end|>", "")
            .replace("<|endoftext|>", "")
            .replace("<end_of_turn>", "")
            .trim()
            .removeSurrounding("\"")
            .trim()
    }
}
