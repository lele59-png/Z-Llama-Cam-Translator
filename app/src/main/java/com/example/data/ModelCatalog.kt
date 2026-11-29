package com.example.data

data class GgufModelSpec(
    val id: String,
    val name: String,
    val fileName: String,
    val paramsLabel: String,
    val quantLabel: String,
    val approxSizeMb: Int,
    val minRamGb: String,
    val badge: String,
    val description: String,
    val downloadUrl: String
)

data class InstalledModel(
    val fileName: String,
    val displayName: String,
    val filePath: String,
    val sizeBytes: Long,
    val isBuiltInCatalog: Boolean,
    val spec: GgufModelSpec? = null
)

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(
        val modelId: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedMbps: Float
    ) : DownloadState {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class Error(val modelId: String, val message: String) : DownloadState
}

data class TranslationRecord(
    val id: String,
    val sourceText: String,
    val translatedText: String,
    val sourceLangCode: String,
    val targetLangCode: String,
    val modelName: String,
    val tokensPerSec: Float,
    val elapsedMs: Long,
    val timestampMs: Long
)

object ModelCatalog {
    val lightweightModels: List<GgufModelSpec> = listOf(
        GgufModelSpec(
            id = "smollm2-135m",
            name = "SmolLM2 135M Instruct",
            fileName = "SmolLM2-135M-Instruct-Q4_K_M.gguf",
            paramsLabel = "135M",
            quantLabel = "Q4_K_M",
            approxSizeMb = 105,
            minRamGb = "2 GB RAM",
            badge = "PALING RINGAN",
            description = "Model super ringan (~105 MB) untuk respons instan di perangkat Android hemat memori.",
            downloadUrl = "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf?download=true"
        ),
        GgufModelSpec(
            id = "gemma-3-270m",
            name = "Gemma 3 270M IT",
            fileName = "gemma-3-270m-it-Q4_K_M.gguf",
            paramsLabel = "270M",
            quantLabel = "Q4_K_M",
            approxSizeMb = 253,
            minRamGb = "3 GB RAM",
            badge = "SEIMBANG",
            description = "Model ringkas Google generasi baru (~253 MB) dengan kualitas instruksi & terjemahan bersih.",
            downloadUrl = "https://huggingface.co/unsloth/gemma-3-270m-it-GGUF/resolve/main/gemma-3-270m-it-Q4_K_M.gguf?download=true"
        ),
        GgufModelSpec(
            id = "qwen25-05b",
            name = "Qwen 2.5 0.5B Instruct",
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            paramsLabel = "0.5B",
            quantLabel = "Q4_K_M",
            approxSizeMb = 491,
            minRamGb = "4 GB RAM",
            badge = "MULTIBAHASA",
            description = "Terjemahan akurat untuk 29+ bahasa (Indonesia, Inggris, Jepang, Korea, Mandarin, Arab).",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf?download=true"
        )
    )
}
