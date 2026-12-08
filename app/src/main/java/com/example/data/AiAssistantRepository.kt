package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiAssistantRepository {
    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are DukaanGrow AI, a practical, trustworthy business advisor for Indian shopkeepers, " +
                        "wholesalers, and online sellers. Keep responses actionable, concise, and formatted cleanly " +
                        "for mobile reading. Never fabricate financial figures or claim guaranteed profits."
                )
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400)
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private var lastRequestMillis: Long = 0L

    fun checkCooldownRemainingMs(): Long {
        val elapsed = System.currentTimeMillis() - lastRequestMillis
        return (3_000L - elapsed).coerceAtLeast(0L)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun streamBusinessContent(
        taskType: AiTaskType,
        language: AppLanguage,
        businessName: String,
        subjectInput: String,
        salesContextSummary: String
    ): Flow<String> = flow {
        val cooldown = checkCooldownRemainingMs()
        if (cooldown > 0L) {
            throw IllegalStateException("Please wait ${(cooldown / 1000) + 1}s before sending another AI request.")
        }
        lastRequestMillis = System.currentTimeMillis()

        val langInstruction = if (language == AppLanguage.HI) {
            "Write the entire response in natural, friendly Hindi (Devanagari script) suitable for Indian shopkeepers and customers."
        } else {
            "Write the response in clear, crisp Indian business English."
        }

        val prompt = when (taskType) {
            AiTaskType.DESCRIPTION -> """
                $langInstruction
                Shop Name: $businessName
                Task: Write a persuasive, trustworthy product description for "$subjectInput".
                Include 3-4 short bullet highlights (quality, use-case, value) and a brief call-to-action for Indian shoppers.
            """.trimIndent()

            AiTaskType.TITLES -> """
                $langInstruction
                Shop Name: $businessName
                Task: Suggest 5 high-converting product titles for "$subjectInput" suitable for WhatsApp catalogs, Meesho, Amazon India, and in-store boards.
                Keep each title clear, searchable, and honest.
            """.trimIndent()

            AiTaskType.CAPTION -> """
                $langInstruction
                Shop Name: $businessName
                Task: Write 3 engaging WhatsApp Status & Instagram marketing captions for "$subjectInput".
                Include relevant Indian retail hashtags and a polite WhatsApp order CTA.
            """.trimIndent()

            AiTaskType.PROMO -> """
                $langInstruction
                Shop Name: $businessName
                Task: Suggest 4 practical promotional campaign or combo offer ideas for "$subjectInput" (e.g., festive bundles, repeat-customer loyalty, clearance).
                Do not claim guaranteed revenue outcomes.
            """.trimIndent()

            AiTaskType.INSIGHTS -> """
                $langInstruction
                Shop Name: $businessName
                User's actual recorded store metrics:
                $salesContextSummary
                User question / focus: ${subjectInput.ifBlank { "Analyze my current store performance and suggest practical improvements." }}
                Instructions: Analyze ONLY the numbers provided above. Never invent figures or guarantee profit. Give 4 specific, practical next steps for inventory, billing, expenses, and customer retention.
            """.trimIndent()
        }

        val buffer = StringBuilder()
        runWithFallback { model ->
            buffer.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
        }
        if (buffer.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }
    }
}
