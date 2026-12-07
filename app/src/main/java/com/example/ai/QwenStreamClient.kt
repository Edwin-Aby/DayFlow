package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String, // "system" | "user" | "assistant"
    val content: String
)

class CoachApiException(
    val httpStatus: Int,
    message: String
) : IOException(message)

object QwenStreamClient {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun streamChat(
        config: CoachConnectionConfig,
        model: String,
        messages: List<ChatTurn>
    ): Flow<String> = flow {
        val mode = config.activeMode
        if (mode == CoachConnectionMode.UNCONFIGURED) {
            throw CoachApiException(
                httpStatus = 0,
                message = "AI Coach needs a Proxy URL or a personal Qwen/OpenRouter/Groq API key. Tap Connect Coach to set it up."
            )
        }

        val targetUrl = when (mode) {
            CoachConnectionMode.PROXY -> config.proxyUrl.trim()
            CoachConnectionMode.BYOK -> config.providerPreset.baseUrl
            CoachConnectionMode.UNCONFIGURED -> ""
        }

        val requestJson = buildRequestPayload(model = model, messages = messages)
        val requestBuilder = Request.Builder()
            .url(targetUrl)
            .post(requestJson.toRequestBody(jsonMediaType))
            .header("Accept", "text/event-stream")
            .header("X-DayFlow-Client", "android")

        if (mode == CoachConnectionMode.BYOK) {
            requestBuilder.header("Authorization", "Bearer ${config.customApiKey.trim()}")
            if (config.providerPreset == CoachProviderPreset.OPENROUTER_FREE) {
                requestBuilder.header("HTTP-Referer", "https://github.com/dayflow-app/dayflow")
                requestBuilder.header("X-Title", "DayFlow")
            }
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) {
                val rawError = body?.string().orEmpty()
                throw CoachApiException(
                    httpStatus = response.code,
                    message = formatHttpError(response.code, rawError)
                )
            }

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if ("application/json" in contentType) {
                // Handle non-streamed JSON fallback gracefully
                val fullJson = body.string()
                val text = extractNonStreamingContent(fullJson)
                if (text.isNotEmpty()) emit(text)
                return@use
            }

            val source = body.source()
            while (!source.exhausted()) {
                currentCoroutineContext().ensureActive()
                val line = source.readUtf8Line() ?: break
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                if (!trimmed.startsWith("data:")) continue

                val dataPart = trimmed.removePrefix("data:").trim()
                if (dataPart == "[DONE]") break

                val delta = extractSseDelta(dataPart)
                if (delta.isNotEmpty()) {
                    emit(delta)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    fun buildRequestPayload(model: String, messages: List<ChatTurn>): String {
        val msgArray = JSONArray()
        messages.forEach { turn ->
            msgArray.put(
                JSONObject()
                    .put("role", turn.role)
                    .put("content", turn.content)
            )
        }
        return JSONObject()
            .put("model", model)
            .put("messages", msgArray)
            .put("stream", true)
            .put("temperature", 0.6)
            .put("max_tokens", 1024)
            .toString()
    }

    fun extractSseDelta(jsonLine: String): String {
        return runCatching {
            val root = JSONObject(jsonLine)
            val choices = root.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            val first = choices.optJSONObject(0) ?: return ""
            val delta = first.optJSONObject("delta")
            if (delta != null) {
                return delta.optString("content", "")
            }
            val message = first.optJSONObject("message")
            message?.optString("content", "").orEmpty()
        }.getOrDefault("")
    }

    fun extractNonStreamingContent(jsonText: String): String {
        return runCatching {
            val root = JSONObject(jsonText)
            val choices = root.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            val first = choices.optJSONObject(0) ?: return ""
            val msg = first.optJSONObject("message")
            msg?.optString("content", "").orEmpty()
        }.getOrDefault("")
    }

    fun formatHttpError(code: Int, rawBody: String): String {
        val parsedMsg = runCatching {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")
                ?: obj.optString("error")
                ?: obj.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }

        return when (code) {
            401, 403 -> parsedMsg ?: "Authentication rejected (HTTP $code). Check your API key or proxy secret."
            404 -> "Endpoint or model not found (HTTP 404). Verify your Proxy URL or provider preset."
            429 -> parsedMsg ?: "Rate limit reached (HTTP 429). Please wait a moment and retry."
            in 500..599 -> parsedMsg ?: "AI upstream server is temporarily busy (HTTP $code). Please retry."
            else -> parsedMsg ?: "Request failed (HTTP $code)."
        }
    }
}
