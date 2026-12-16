package com.example.ai

import android.util.Log
import com.example.BuildConfig
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackEntry
import com.example.model.GeneratedRecommendationDraft
import com.example.model.SentimentAnalysisResult
import com.example.model.SentimentLabel
import com.example.model.UrgencyLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

private const val TAG = "SentimentAiService"
private const val PRIMARY_MODEL = "gemini-2.5-flash"
private const val FALLBACK_MODEL = "gemini-2.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val PLACEHOLDER_GEMINI_KEY = "MY_GEMINI_API_KEY"
private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

data class AiAssistantResponse(
    val answer: String,
    val citedTopics: List<String>,
    val recommendedNextStep: String,
    val groundedRecordsCount: Int,
    val modelUsed: String
)

private class GeminiHttpException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

class SentimentAiService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val systemPromptText =
        "You are a bilingual English and Amharic (አማርኛ) NLP sentiment analysis and institutional " +
            "decision-support engine for the University of Gondar, Ethiopia. " +
            "Do not assume English sentiment patterns apply to Amharic; carefully interpret Amharic " +
            "expressions, Ethiopian academic context, and spelling variations. " +
            "Never invent unsupported statistics; base every finding strictly on the input text provided."

    private fun buildSentimentResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put("properties", JSONObject().apply {
            put("sentiment", JSONObject().apply {
                put("type", "STRING")
                put("enum", JSONArray(listOf("POSITIVE", "NEGATIVE", "NEUTRAL")))
                put("description", "Overall sentiment of the student feedback")
            })
            put("confidence", JSONObject().apply {
                put("type", "NUMBER")
                put("description", "Confidence score between 0.0 and 1.0")
            })
            put("detectedLanguage", JSONObject().apply {
                put("type", "STRING")
                put("enum", JSONArray(listOf("en", "am", "mixed")))
                put("description", "Detected language code: en for English, am for Amharic, mixed for bilingual")
            })
            put("keywords", JSONObject().apply {
                put("type", "ARRAY")
                put("items", JSONObject().put("type", "STRING"))
                put("description", "3 to 5 key terms or issues extracted from the feedback")
            })
            put("topic", JSONObject().apply {
                put("type", "STRING")
                put("description", "Short topic label such as Library Wi-Fi, Lab Equipment, Course Grading")
            })
            put("urgency", JSONObject().apply {
                put("type", "STRING")
                put("enum", JSONArray(listOf("LOW", "MEDIUM", "HIGH", "CRITICAL")))
                put("description", "Operational urgency level based on severity and impact")
            })
            put("summary", JSONObject().apply {
                put("type", "STRING")
                put("description", "One-sentence analytical summary in the same language as the feedback")
            })
        })
        put(
            "required",
            JSONArray(listOf("sentiment", "confidence", "detectedLanguage", "keywords", "topic", "urgency", "summary"))
        )
    }

    private fun buildRecommendationResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put("properties", JSONObject().apply {
            put("recommendations", JSONObject().apply {
                put("type", "ARRAY")
                put("description", "List of 1 to 4 evidence-based management recommendations")
                put("items", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject().apply {
                        put("problemSummary", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "Concise statement of recurring issue")
                        })
                        put("aiFindings", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "Evidence observed across submitted feedback")
                        })
                        put("recommendationText", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "Actionable management recommendation")
                        })
                        put("priority", JSONObject().apply {
                            put("type", "STRING")
                            put("enum", JSONArray(listOf("CRITICAL", "HIGH", "MEDIUM", "LOW")))
                        })
                        put("category", JSONObject().put("type", "STRING"))
                        put("departmentName", JSONObject().put("type", "STRING"))
                        put("evidenceCount", JSONObject().put("type", "INTEGER"))
                    })
                    put(
                        "required",
                        JSONArray(
                            listOf(
                                "problemSummary",
                                "aiFindings",
                                "recommendationText",
                                "priority",
                                "category",
                                "departmentName",
                                "evidenceCount"
                            )
                        )
                    )
                })
            })
        })
        put("required", JSONArray(listOf("recommendations")))
    }

    private fun requireApiKey(): String {
        val key = BuildConfig.GEMINI_API_KEY.trim()
        if (key.isBlank() || key.equals(PLACEHOLDER_GEMINI_KEY, ignoreCase = true)) {
            throw IllegalStateException(
                "Gemini API key is not configured. Set GEMINI_API_KEY in the AI Studio Secrets panel."
            )
        }
        return key
    }

    private suspend fun callGeminiGenerateContent(
        apiKey: String,
        modelName: String,
        prompt: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int
    ): String = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            put("system_instruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemPromptText)))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("responseSchema", responseSchema)
                put("maxOutputTokens", maxOutputTokens)
                put("temperature", 0.2)
            })
        }

        val request = Request.Builder()
            .url("$GEMINI_BASE_URL/$modelName:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                val raw = response.body.string()
                if (!response.isSuccessful) {
                    val apiErr = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty()
                    val msg = apiErr.ifBlank { "Gemini API request failed (HTTP ${response.code})." }
                    throw GeminiHttpException(response.code, msg)
                }

                val root = JSONObject(raw)
                val candidates = root.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    throw IllegalStateException("Gemini AI returned no response candidates.")
                }
                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")
                    ?.optJSONArray("parts")
                val text = buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }.trim()

                if (text.isBlank()) {
                    throw IllegalStateException("Gemini AI returned an empty response.")
                }
                text
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        }
    }

    private fun isTransientFailure(e: Exception): Boolean = when (e) {
        is SocketTimeoutException, is IOException -> true
        is GeminiHttpException -> e.statusCode in setOf(408, 429, 500, 502, 503, 504)
        else -> false
    }

    private suspend fun runWithFallback(
        apiKey: String,
        prompt: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int
    ): Pair<String, String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                callGeminiGenerateContent(apiKey, PRIMARY_MODEL, prompt, responseSchema, maxOutputTokens)
            }
            return text to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; failing over to $FALLBACK_MODEL", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            callGeminiGenerateContent(apiKey, FALLBACK_MODEL, prompt, responseSchema, maxOutputTokens)
        }
        return fallbackText to FALLBACK_MODEL
    }

    suspend fun analyzeFeedback(
        subject: String,
        description: String,
        category: String,
        rating: Int,
        uiLanguage: String
    ): Result<SentimentAnalysisResult> {
        return try {
            val apiKey = requireApiKey()
            val detectedScriptLang = BilingualNlpUtils.detectLanguage("$subject $description")
            val normalizedAmharic = if (detectedScriptLang != "en") {
                BilingualNlpUtils.normalizeAmharic("$subject $description")
            } else {
                ""
            }

            val prompt = buildString {
                appendLine("Analyze this University of Gondar student feedback item:")
                appendLine("Category: $category")
                appendLine("Rating: $rating / 5")
                appendLine("Detected Script Hint: $detectedScriptLang")
                appendLine("Preferred Output Language: $uiLanguage")
                appendLine("Subject: $subject")
                appendLine("Description: $description")
                if (normalizedAmharic.isNotBlank()) {
                    appendLine("Normalized Amharic Text: $normalizedAmharic")
                }
            }

            val (jsonStr, modelUsed) = runWithFallback(
                apiKey = apiKey,
                prompt = prompt,
                responseSchema = buildSentimentResponseSchema(),
                maxOutputTokens = 2048
            )

            val json = JSONObject(jsonStr)
            val sentiment = SentimentLabel.safeValueOf(json.optString("sentiment", "NEUTRAL"))
            val confidence = json.optDouble("confidence", 0.75).coerceIn(0.0, 1.0)
            val detectedLang = json.optString("detectedLanguage", detectedScriptLang)
            val keywordsArr = json.optJSONArray("keywords")
            val keywords = if (keywordsArr != null) {
                (0 until keywordsArr.length()).mapNotNull { idx ->
                    keywordsArr.optString(idx).takeIf { it.isNotBlank() }
                }
            } else {
                BilingualNlpUtils.extractCandidateKeywords("$subject $description")
            }
            val topic = json.optString("topic", category)
            val urgency = UrgencyLevel.safeValueOf(json.optString("urgency", "MEDIUM"))
            val summary = json.optString("summary", subject)

            Result.success(
                SentimentAnalysisResult(
                    sentiment = sentiment,
                    confidence = confidence,
                    detectedLanguage = detectedLang,
                    keywords = keywords,
                    topic = topic,
                    summary = summary,
                    urgency = urgency,
                    modelUsed = modelUsed
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Sentiment analysis timed out", e)
            Result.failure(Exception("AI sentiment analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Sentiment analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateDecisionRecommendations(
        feedbackEntries: List<FeedbackEntry>,
        scopeFilterLabel: String,
        outputLanguage: String
    ): Result<List<GeneratedRecommendationDraft>> {
        if (feedbackEntries.isEmpty()) {
            return Result.failure(IllegalArgumentException("No feedback records available to analyze."))
        }

        return try {
            val apiKey = requireApiKey()
            val sampleSlice = feedbackEntries.take(35)
            val prompt = buildString {
                appendLine("Analyze the following University of Gondar student feedback entries for scope: $scopeFilterLabel.")
                appendLine("Generate 1 to 4 evidence-based management recommendations strictly grounded in these records.")
                appendLine("Write problemSummary, aiFindings, and recommendationText in ${if (outputLanguage == "am") "Amharic (አማርኛ)" else "English"}.")
                appendLine()
                sampleSlice.forEachIndexed { index, item ->
                    appendLine(
                        "${index + 1}. [Dept: ${item.departmentName}] [Cat: ${item.category}] " +
                            "[Sentiment: ${item.sentiment}] [Rating: ${item.rating}/5] " +
                            "[Lang: ${item.language}] Subject: ${item.subject} | Detail: ${item.description.take(220)}"
                    )
                }
            }

            val (jsonStr, _) = runWithFallback(
                apiKey = apiKey,
                prompt = prompt,
                responseSchema = buildRecommendationResponseSchema(),
                maxOutputTokens = 4096
            )

            val json = JSONObject(jsonStr)
            val arr = json.optJSONArray("recommendations")
                ?: return Result.failure(IllegalStateException("Missing recommendations array in AI output."))

            val drafts = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                GeneratedRecommendationDraft(
                    problemSummary = obj.optString("problemSummary").takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                    aiFindings = obj.optString("aiFindings", "Observed in submitted student feedback."),
                    recommendationText = obj.optString("recommendationText", "Investigate and address reported concern."),
                    priority = UrgencyLevel.safeValueOf(obj.optString("priority", "HIGH")),
                    category = obj.optString("category", "General"),
                    departmentName = obj.optString("departmentName", scopeFilterLabel),
                    evidenceCount = obj.optInt("evidenceCount", 1).coerceAtLeast(1)
                )
            }

            Result.success(drafts)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Decision support AI timed out", e)
            Result.failure(Exception("Decision support analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Decision support AI failed", e)
            Result.failure(e)
        }
    }

    private fun buildAssistantResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put("properties", JSONObject().apply {
            put("answer", JSONObject().apply {
                put("type", "STRING")
                put("description", "Clear, evidence-grounded answer to the staff member's question")
            })
            put("citedTopics", JSONObject().apply {
                put("type", "ARRAY")
                put("items", JSONObject().put("type", "STRING"))
                put("description", "Up to 4 feedback topics or departments referenced in the answer")
            })
            put("recommendedNextStep", JSONObject().apply {
                put("type", "STRING")
                put("description", "One practical next action university leadership can take")
            })
        })
        put("required", JSONArray(listOf("answer", "citedTopics", "recommendedNextStep")))
    }

    suspend fun askInstitutionalAi(
        question: String,
        feedbackEntries: List<FeedbackEntry>,
        mlBundle: MlAnalyticsBundle,
        outputLanguage: String
    ): Result<AiAssistantResponse> {
        val cleanQuestion = question.trim()
        if (cleanQuestion.length < 3) {
            return Result.failure(IllegalArgumentException("Please enter a specific question (at least 3 characters)."))
        }
        if (feedbackEntries.isEmpty()) {
            return Result.failure(IllegalArgumentException("No feedback records are available to ground the AI assistant."))
        }

        return try {
            val apiKey = requireApiKey()
            val sampleEntries = feedbackEntries.take(30)
            val prompt = buildString {
                appendLine("You are answering a University of Gondar faculty/management question.")
                appendLine("Respond in ${if (outputLanguage == "am") "Amharic (አማርኛ)" else "English"}.")
                appendLine("Ground your answer strictly in the ML analytics and student feedback records below. Do not invent numbers.")
                appendLine()
                appendLine("Question: $cleanQuestion")
                appendLine()
                appendLine("=== ON-DEVICE ML SUMMARY ===")
                appendLine(
                    "Total records: ${feedbackEntries.size} | Naive Bayes agreement with Gemini: " +
                        "${(mlBundle.stats.agreementWithAi * 100).toInt()}%"
                )
                if (mlBundle.forecasts.isNotEmpty()) {
                    appendLine("Department Risk Forecasts (Linear Regression):")
                    mlBundle.forecasts.take(6).forEach { f ->
                        appendLine(
                            "- ${f.departmentName}: avg ${"%.2f".format(f.currentAvgRating)}/5, " +
                                "predicted next ${"%.2f".format(f.predictedNextRating)}/5, " +
                                "trend=${f.trend.name}, riskScore=${f.riskScore}/100"
                        )
                    }
                }
                if (mlBundle.clusters.isNotEmpty()) {
                    appendLine("Top TF-IDF Issue Clusters:")
                    mlBundle.clusters.take(5).forEach { c ->
                        appendLine(
                            "- ${c.label}: ${c.itemCount} items (${c.negativeCount} negative, " +
                                "keywords: ${c.topKeywords.joinToString(", ")})"
                        )
                    }
                }
                appendLine()
                appendLine("=== STUDENT FEEDBACK RECORDS (SAMPLE) ===")
                sampleEntries.forEachIndexed { idx, item ->
                    appendLine(
                        "${idx + 1}. [Dept: ${item.departmentName}] [Cat: ${item.category}] " +
                            "[Sentiment: ${item.sentiment}] [Rating: ${item.rating}/5] " +
                            "Subject: ${item.subject} | Detail: ${item.description.take(180)}"
                    )
                }
            }

            val (jsonStr, modelUsed) = runWithFallback(
                apiKey = apiKey,
                prompt = prompt,
                responseSchema = buildAssistantResponseSchema(),
                maxOutputTokens = 2048
            )

            val json = JSONObject(jsonStr)
            val answer = json.optString("answer").trim()
            if (answer.isBlank()) {
                return Result.failure(IllegalStateException("Gemini AI returned an empty answer."))
            }
            val topicsArr = json.optJSONArray("citedTopics")
            val topics = if (topicsArr != null) {
                (0 until topicsArr.length()).mapNotNull { idx ->
                    topicsArr.optString(idx).takeIf { it.isNotBlank() }
                }
            } else {
                emptyList()
            }
            val nextStep = json.optString("recommendedNextStep").trim()

            Result.success(
                AiAssistantResponse(
                    answer = answer,
                    citedTopics = topics,
                    recommendedNextStep = nextStep,
                    groundedRecordsCount = sampleEntries.size,
                    modelUsed = modelUsed
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Institutional AI assistant timed out", e)
            Result.failure(Exception("AI assistant timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Institutional AI assistant failed", e)
            Result.failure(e)
        }
    }
}
