package com.example.data.ai

import android.util.Log
import com.example.core.AppLanguage
import com.example.core.LocalizationCatalog
import com.example.data.model.PropertyUnit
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

sealed interface AiStreamChunk {
    data object Loading : AiStreamChunk
    data class Partial(val text: String, val mode: String) : AiStreamChunk
    data class Complete(val text: String, val mode: String) : AiStreamChunk
    data class Error(val message: String) : AiStreamChunk
}

class GeminiHospitalityService {

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            maxOutputTokens = 2048
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private val primaryTranslatorModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are the multilingual luxury hotel & serviced residence concierge translator for VanguardStay OS. Translate accurately, naturally, and politely. Output ONLY the translated message without commentary."
        )
    }

    private val fallbackTranslatorModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "You are the multilingual luxury hotel & serviced residence concierge translator for VanguardStay OS. Translate accurately, naturally, and politely. Output ONLY the translated message without commentary."
        )
    }

    private val primaryYieldModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are the AI Revenue & Operations Analyst for VanguardStay OS. Provide concise, actionable dynamic pricing and occupancy recommendations in 3 short bullet points."
        )
    }

    private val fallbackYieldModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "You are the AI Revenue & Operations Analyst for VanguardStay OS. Provide concise, actionable dynamic pricing and occupancy recommendations in 3 short bullet points."
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun translateMessage(
        sourceText: String,
        targetLang: AppLanguage,
        isOffline: Boolean
    ): Flow<AiStreamChunk> = flow {
        val trimmed = sourceText.trim()
        if (trimmed.isBlank()) {
            emit(AiStreamChunk.Error("Enter a message to translate."))
            return@flow
        }

        // 1. Instant Offline Hospitality Phrasebook
        val dictMatch = LocalizationCatalog.offlineHospitalityPhrasebook[trimmed]?.get(targetLang.code)
        if (dictMatch != null) {
            emit(AiStreamChunk.Complete(dictMatch, "OFFLINE_DICTIONARY"))
            return@flow
        }

        if (isOffline) {
            emit(
                AiStreamChunk.Error(
                    "Offline Mode: Custom free-form AI translation requires connectivity. Use a preset hospitality phrase or switch online."
                )
            )
            return@flow
        }

        // 2. Cloud Gemini AI Logic Streaming with automatic fallback
        emit(AiStreamChunk.Loading)
        try {
            val prompt = "Translate the following hospitality message into ${targetLang.displayName} (${targetLang.code}):\n\n$trimmed"
            val fullText = runWithFallback(primaryTranslatorModel, fallbackTranslatorModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        emit(AiStreamChunk.Partial(sb.toString(), "GEMINI_AI"))
                    }
                }
                sb.toString().trim()
            }
            if (fullText.isNotBlank()) {
                emit(AiStreamChunk.Complete(fullText, "GEMINI_AI"))
            } else {
                emit(AiStreamChunk.Error("Translator returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            emit(AiStreamChunk.Error("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            emit(AiStreamChunk.Error(e.localizedMessage ?: "AI translation failed."))
        }
    }

    fun generateYieldAndConciergeAdvice(
        units: List<PropertyUnit>,
        customQuestion: String,
        isOffline: Boolean
    ): Flow<AiStreamChunk> = flow {
        if (isOffline) {
            emit(AiStreamChunk.Error("Offline Mode: Live Gemini AI Yield & Concierge analysis requires internet connectivity."))
            return@flow
        }
        emit(AiStreamChunk.Loading)
        try {
            val inventorySummary = units.joinToString("\n") { u ->
                "- Unit ${u.unitNumber} (${u.stayMode}, ${u.category}): occupancy=${u.occupancyStatus}, housekeeping=${u.housekeepingStatus}, base=${u.baseRate}, currentAI=${u.dynamicAiRate} ${u.currency}"
            }
            val prompt = if (customQuestion.isBlank()) {
                "Analyze this live hotel & serviced residence inventory and recommend dynamic yield adjustments and operational priorities:\n$inventorySummary"
            } else {
                "Context inventory:\n$inventorySummary\n\nOperator question: $customQuestion"
            }

            val fullText = runWithFallback(primaryYieldModel, fallbackYieldModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        emit(AiStreamChunk.Partial(sb.toString(), "GEMINI_AI"))
                    }
                }
                sb.toString().trim()
            }
            if (fullText.isNotBlank()) {
                emit(AiStreamChunk.Complete(fullText, "GEMINI_AI"))
            } else {
                emit(AiStreamChunk.Error("AI analyst returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI analyst timed out", e)
            emit(AiStreamChunk.Error("AI request timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI analyst failed", e)
            emit(AiStreamChunk.Error(e.localizedMessage ?: "AI request failed."))
        }
    }

    private companion object {
        const val TAG = "GeminiHospitality"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
