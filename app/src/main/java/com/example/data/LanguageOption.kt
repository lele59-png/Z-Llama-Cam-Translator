package com.example.data

enum class LanguageOption(
    val code: String,
    val displayName: String,
    val englishPromptName: String,
    val localeTag: String
) {
    AUTO("auto", "Deteksi Otomatis", "the detected source language", "en-US"),
    INDONESIAN("id", "Indonesia", "Indonesian", "id-ID"),
    ENGLISH("en", "Inggris", "English", "en-US"),
    JAPANESE("ja", "Jepang", "Japanese", "ja-JP"),
    KOREAN("ko", "Korea", "Korean", "ko-KR"),
    CHINESE("zh", "Mandarin", "Simplified Chinese", "zh-CN"),
    ARABIC("ar", "Arab", "Arabic", "ar-SA"),
    SPANISH("es", "Spanyol", "Spanish", "es-ES"),
    FRENCH("fr", "Prancis", "French", "fr-FR"),
    GERMAN("de", "Jerman", "German", "de-DE"),
    MALAY("ms", "Melayu", "Malay", "ms-MY");

    companion object {
        val targetLanguages: List<LanguageOption> = entries.filter { it != AUTO }
        fun fromCode(code: String): LanguageOption =
            entries.firstOrNull { it.code == code } ?: INDONESIAN
    }
}
