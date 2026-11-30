package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "llamaz_prefs")

data class LlamaZSettings(
    val activeModelPath: String = "",
    val sourceLangCode: String = LanguageOption.AUTO.code,
    val targetLangCode: String = LanguageOption.INDONESIAN.code,
    val autoTranslateLive: Boolean = true,
    val autoCleanRam: Boolean = true,
    val cpuThreads: Int = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
    val maxTokens: Int = 128,
    val temperature: Float = 0.2f
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ACTIVE_MODEL_PATH = stringPreferencesKey("active_model_path")
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val AUTO_TRANSLATE_LIVE = booleanPreferencesKey("auto_translate_live")
        val AUTO_CLEAN_RAM = booleanPreferencesKey("auto_clean_ram")
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val MAX_TOKENS = intPreferencesKey("max_tokens")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val HISTORY_JSON = stringPreferencesKey("history_json")
    }

    val settingsFlow: Flow<LlamaZSettings> = context.dataStore.data.map { prefs ->
        LlamaZSettings(
            activeModelPath = prefs[Keys.ACTIVE_MODEL_PATH] ?: "",
            sourceLangCode = prefs[Keys.SOURCE_LANG] ?: LanguageOption.AUTO.code,
            targetLangCode = prefs[Keys.TARGET_LANG] ?: LanguageOption.INDONESIAN.code,
            autoTranslateLive = prefs[Keys.AUTO_TRANSLATE_LIVE] ?: true,
            autoCleanRam = prefs[Keys.AUTO_CLEAN_RAM] ?: true,
            cpuThreads = (prefs[Keys.CPU_THREADS] ?: Runtime.getRuntime().availableProcessors().coerceIn(2, 4)).coerceIn(1, 6),
            maxTokens = (prefs[Keys.MAX_TOKENS] ?: 128).coerceIn(32, 256),
            temperature = (prefs[Keys.TEMPERATURE] ?: 0.2f).coerceIn(0f, 1f)
        )
    }

    val historyFlow: Flow<List<TranslationRecord>> = context.dataStore.data.map { prefs ->
        parseHistoryJson(prefs[Keys.HISTORY_JSON] ?: "[]")
    }

    suspend fun setActiveModelPath(path: String) {
        context.dataStore.edit { it[Keys.ACTIVE_MODEL_PATH] = path }
    }

    suspend fun setLanguages(sourceCode: String, targetCode: String) {
        context.dataStore.edit {
            it[Keys.SOURCE_LANG] = sourceCode
            it[Keys.TARGET_LANG] = targetCode
        }
    }

    suspend fun setAutoTranslateLive(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_TRANSLATE_LIVE] = enabled }
    }

    suspend fun setAutoCleanRam(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLEAN_RAM] = enabled }
    }

    suspend fun setInferenceParams(threads: Int, maxTokens: Int, temperature: Float) {
        context.dataStore.edit {
            it[Keys.CPU_THREADS] = threads.coerceIn(1, 8)
            it[Keys.MAX_TOKENS] = maxTokens.coerceIn(32, 512)
            it[Keys.TEMPERATURE] = temperature.coerceIn(0f, 1f)
        }
    }

    suspend fun appendHistory(record: TranslationRecord) {
        context.dataStore.edit { prefs ->
            val current = parseHistoryJson(prefs[Keys.HISTORY_JSON] ?: "[]")
            val updated = (listOf(record) + current).take(50)
            prefs[Keys.HISTORY_JSON] = encodeHistoryJson(updated)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it[Keys.HISTORY_JSON] = "[]" }
    }

    private fun parseHistoryJson(raw: String): List<TranslationRecord> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    TranslationRecord(
                        id = obj.getString("id"),
                        sourceText = obj.getString("sourceText"),
                        translatedText = obj.getString("translatedText"),
                        sourceLangCode = obj.getString("sourceLangCode"),
                        targetLangCode = obj.getString("targetLangCode"),
                        modelName = obj.getString("modelName"),
                        tokensPerSec = obj.optDouble("tokensPerSec", 0.0).toFloat(),
                        elapsedMs = obj.optLong("elapsedMs", 0L),
                        timestampMs = obj.optLong("timestampMs", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun encodeHistoryJson(records: List<TranslationRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("sourceText", rec.sourceText)
                    put("translatedText", rec.translatedText)
                    put("sourceLangCode", rec.sourceLangCode)
                    put("targetLangCode", rec.targetLangCode)
                    put("modelName", rec.modelName)
                    put("tokensPerSec", rec.tokensPerSec.toDouble())
                    put("elapsedMs", rec.elapsedMs)
                    put("timestampMs", rec.timestampMs)
                }
            )
        }
        return arr.toString()
    }
}
