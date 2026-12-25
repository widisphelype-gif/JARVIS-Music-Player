package com.jarvis.music

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class AiProvider(val label: String) {
    OPENAI("OpenAI"),
    GEMINI("Google Gemini"),
    CLAUDE("Anthropic Claude")
}

data class AiConfig(
    val provider: AiProvider = AiProvider.OPENAI,
    val openAiKey: String = "",
    val geminiKey: String = "",
    val claudeKey: String = "",
    val openAiModel: String = "gpt-4.1-mini",
    val geminiModel: String = "gemini-2.5-flash",
    val claudeModel: String = "claude-sonnet-4-5"
)

object AiAssistantApi {
    private const val PREFS = "jarvis_ai_secure"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        PREFS,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun loadConfig(context: Context): AiConfig {
        val p = prefs(context)
        return AiConfig(
            provider = runCatching { AiProvider.valueOf(p.getString("provider", "OPENAI")!!) }.getOrDefault(AiProvider.OPENAI),
            openAiKey = p.getString("openai_key", "") ?: "",
            geminiKey = p.getString("gemini_key", "") ?: "",
            claudeKey = p.getString("claude_key", "") ?: "",
            openAiModel = p.getString("openai_model", "gpt-4.1-mini") ?: "gpt-4.1-mini",
            geminiModel = p.getString("gemini_model", "gemini-2.5-flash") ?: "gemini-2.5-flash",
            claudeModel = p.getString("claude_model", "claude-sonnet-4-5") ?: "claude-sonnet-4-5"
        )
    }

    fun saveConfig(context: Context, config: AiConfig) {
        prefs(context).edit()
            .putString("provider", config.provider.name)
            .putString("openai_key", config.openAiKey.trim())
            .putString("gemini_key", config.geminiKey.trim())
            .putString("claude_key", config.claudeKey.trim())
            .putString("openai_model", config.openAiModel.trim())
            .putString("gemini_model", config.geminiModel.trim())
            .putString("claude_model", config.claudeModel.trim())
            .apply()
    }

    fun ask(context: Context, prompt: String): String {
        val config = loadConfig(context)
        return when (config.provider) {
            AiProvider.OPENAI -> askOpenAi(config, prompt)
            AiProvider.GEMINI -> askGemini(config, prompt)
            AiProvider.CLAUDE -> askClaude(config, prompt)
        }
    }

    private fun request(url: String, headers: Map<String, String>, body: JSONObject): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(response).optJSONObject("error")?.optString("message") }.getOrNull()
                throw IllegalStateException(detail?.takeIf { it.isNotBlank() } ?: "Erro HTTP $code")
            }
            return JSONObject(response)
        } finally {
            connection.disconnect()
        }
    }

    private fun askOpenAi(c: AiConfig, prompt: String): String {
        require(c.openAiKey.isNotBlank()) { "Adicione sua chave da OpenAI nas configurações de IA." }
        val body = JSONObject()
            .put("model", c.openAiModel)
            .put("input", "Você é o JARVIS, assistente de voz em português do Brasil. Responda de forma clara e curta.\n\nUsuário: $prompt")
        val result = request("https://api.openai.com/v1/responses", mapOf("Authorization" to "Bearer ${c.openAiKey}"), body)
        val output = result.optJSONArray("output") ?: JSONArray()
        for (i in 0 until output.length()) {
            val content = output.optJSONObject(i)?.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val item = content.optJSONObject(j) ?: continue
                if (item.optString("type") == "output_text") return item.optString("text")
            }
        }
        return "Não consegui encontrar texto na resposta."
    }

    private fun askGemini(c: AiConfig, prompt: String): String {
        require(c.geminiKey.isNotBlank()) { "Adicione sua chave do Gemini nas configurações de IA." }
        val parts = JSONArray().put(JSONObject().put("text", "Você é o JARVIS, assistente de voz em português do Brasil. Responda de forma clara e curta.\n\n$prompt"))
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        val result = request(
            "https://generativelanguage.googleapis.com/v1beta/models/${c.geminiModel}:generateContent?key=${c.geminiKey}",
            emptyMap(), body
        )
        return result.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
            ?.optString("text") ?: "Não consegui encontrar texto na resposta."
    }

    private fun askClaude(c: AiConfig, prompt: String): String {
        require(c.claudeKey.isNotBlank()) { "Adicione sua chave do Claude nas configurações de IA." }
        val body = JSONObject()
            .put("model", c.claudeModel)
            .put("max_tokens", 700)
            .put("system", "Você é o JARVIS, assistente de voz em português do Brasil. Responda de forma clara e curta.")
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        val result = request(
            "https://api.anthropic.com/v1/messages",
            mapOf("x-api-key" to c.claudeKey, "anthropic-version" to "2023-06-01"),
            body
        )
        return result.optJSONArray("content")?.optJSONObject(0)?.optString("text")
            ?: "Não consegui encontrar texto na resposta."
    }
}
