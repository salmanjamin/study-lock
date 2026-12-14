package com.example.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed interface GeminiApiCallResult {
    data class Success(val text: String) : GeminiApiCallResult
    data class Failure(
        val status: AiApiConnectionStatus,
        val detail: String
    ) : GeminiApiCallResult
}

/**
 * Direct HTTPS client for the official Google Gemini REST API using the end user's own
 * personal Gemini API Key passed exclusively in the `x-goog-api-key` HTTP header.
 *
 * Security invariants:
 * - Never embeds the API key in URL query parameters.
 * - Never attaches HTTP logging interceptors or prints the API key to logcat.
 * - Never uses any hardcoded or shared developer API key.
 */
object PersonalGeminiApiClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val PRIMARY_MODEL = "gemini-2.5-flash"
    private const val FALLBACK_MODEL = "gemini-2.0-flash"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Validates a user's personal Gemini API Key with a real minimal official Gemini API call.
     */
    suspend fun testApiKeyConnection(apiKey: String): GeminiApiCallResult {
        val cleanKey = apiKey.trim()
        if (!PersonalGeminiKeyVault.isPlausibleKeyFormat(cleanKey)) {
            return GeminiApiCallResult.Failure(
                status = AiApiConnectionStatus.INVALID_KEY,
                detail = "Key format is invalid."
            )
        }

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("maxOutputTokens", 8)
                    put("temperature", 0.0)
                }
            )
        }

        val primaryResult = executeGenerateContent(PRIMARY_MODEL, cleanKey, bodyJson)
        if (primaryResult is GeminiApiCallResult.Failure && shouldRetryWithFallback(primaryResult)) {
            return executeGenerateContent(FALLBACK_MODEL, cleanKey, bodyJson)
        }
        return primaryResult
    }

    /**
     * Calls official Gemini API with strict structured JSON response schema for restriction parsing.
     */
    suspend fun generateStructuredJson(
        apiKey: String,
        systemInstruction: String,
        userPrompt: String,
        responseSchema: JSONObject
    ): GeminiApiCallResult {
        val cleanKey = apiKey.trim()
        if (!PersonalGeminiKeyVault.isPlausibleKeyFormat(cleanKey)) {
            return GeminiApiCallResult.Failure(
                status = AiApiConnectionStatus.INVALID_KEY,
                detail = "API key is missing or malformed."
            )
        }

        val bodyJson = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                    put("temperature", 0.1)
                    put("maxOutputTokens", 2048)
                }
            )
        }

        val primaryResult = executeGenerateContent(PRIMARY_MODEL, cleanKey, bodyJson)
        if (primaryResult is GeminiApiCallResult.Failure && shouldRetryWithFallback(primaryResult)) {
            return executeGenerateContent(FALLBACK_MODEL, cleanKey, bodyJson)
        }
        return primaryResult
    }

    private fun shouldRetryWithFallback(failure: GeminiApiCallResult.Failure): Boolean {
        return failure.status == AiApiConnectionStatus.RATE_LIMITED ||
            (failure.status == AiApiConnectionStatus.NETWORK_ERROR &&
                failure.detail.contains("404", ignoreCase = true))
    }

    private suspend fun executeGenerateContent(
        modelName: String,
        apiKey: String,
        bodyJson: JSONObject
    ): GeminiApiCallResult = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/$modelName:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val extracted = extractCandidateText(rawBody)
                    if (extracted != null) {
                        GeminiApiCallResult.Success(extracted)
                    } else {
                        GeminiApiCallResult.Failure(
                            status = AiApiConnectionStatus.NETWORK_ERROR,
                            detail = "Empty response from Gemini API."
                        )
                    }
                } else {
                    classifyHttpError(response.code, rawBody)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            GeminiApiCallResult.Failure(
                status = AiApiConnectionStatus.NETWORK_ERROR,
                detail = "No internet connection."
            )
        } catch (_: SocketTimeoutException) {
            GeminiApiCallResult.Failure(
                status = AiApiConnectionStatus.NETWORK_ERROR,
                detail = "Connection timed out."
            )
        } catch (_: IOException) {
            GeminiApiCallResult.Failure(
                status = AiApiConnectionStatus.NETWORK_ERROR,
                detail = "Network error while reaching Gemini API."
            )
        } catch (_: Exception) {
            GeminiApiCallResult.Failure(
                status = AiApiConnectionStatus.NETWORK_ERROR,
                detail = "Unexpected error communicating with Gemini API."
            )
        }
    }

    internal fun classifyHttpError(httpCode: Int, rawErrorBody: String): GeminiApiCallResult.Failure {
        val apiMessage = runCatching {
            JSONObject(rawErrorBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        val lower = "$apiMessage $rawErrorBody".lowercase()

        return when {
            httpCode == 401 || httpCode == 403 ||
                (httpCode == 400 && ("api key" in lower || "api_key_invalid" in lower)) -> {
                GeminiApiCallResult.Failure(
                    status = AiApiConnectionStatus.INVALID_KEY,
                    detail = apiMessage.ifBlank { "Invalid or unauthorized Gemini API Key (HTTP $httpCode)." }
                )
            }

            httpCode == 429 && ("quota" in lower || "billing" in lower || "exceeded" in lower) -> {
                GeminiApiCallResult.Failure(
                    status = AiApiConnectionStatus.QUOTA_EXCEEDED,
                    detail = apiMessage.ifBlank { "Gemini API quota exceeded (HTTP 429)." }
                )
            }

            httpCode == 429 -> {
                GeminiApiCallResult.Failure(
                    status = AiApiConnectionStatus.RATE_LIMITED,
                    detail = apiMessage.ifBlank { "Rate limit reached. Wait a moment and retry." }
                )
            }

            else -> {
                GeminiApiCallResult.Failure(
                    status = AiApiConnectionStatus.NETWORK_ERROR,
                    detail = apiMessage.ifBlank { "Gemini API returned HTTP $httpCode." }
                )
            }
        }
    }

    private fun extractCandidateText(rawResponse: String): String? {
        return runCatching {
            val root = JSONObject(rawResponse)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val content = candidates.getJSONObject(0).optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val text = parts.getJSONObject(i).optString("text", "")
                if (text.isNotEmpty()) sb.append(text)
            }
            sb.toString().trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
}
