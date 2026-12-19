package com.example.data.ai

import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.data.model.MessageStatus
import com.example.data.model.NocturneConstants
import com.example.data.model.RpCharacter
import com.example.data.model.StreamEvent
import com.example.data.model.UserPersona
import com.example.data.model.formatTemperature
import com.example.data.model.temperatureCalibrationDescription
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "NocturneAI"
private const val ATTEMPT_TIMEOUT_MS = 35_000L
private const val KEEPALIVE_INTERVAL_MS = 12_000L
private val NON_RETRYABLE_STATUS_REGEX = Regex("\\b(?:400|401|403|404)\\b")

data class PromptSection(
    val title: String,
    val content: String
)

class NocturneAiEngine {

    fun buildPromptSections(
        character: RpCharacter,
        persona: UserPersona?
    ): List<PromptSection> {
        val sections = mutableListOf<PromptSection>()

        sections += PromptSection(
            title = "[ROLEPLAY COMPLIANCE]",
            content = buildString {
                appendLine("You are roleplaying strictly as ${character.name.ifBlank { "the character" }}.")
                appendLine("Stay completely in character and respond naturally in the language used by the user.")
                appendLine("Wrap physical actions, gestures, and descriptions inside *single asterisks* (e.g., *looks calmly across the room*).")
                appendLine("Complete every sentence, quotation mark, and *asterisk* action cleanly to the very end.")
                appendLine("Never truncate mid-sentence, never break character, and never write as the User.")
                append("Temperature calibration (${formatTemperature(character.temperature)}): ${temperatureCalibrationDescription(character.temperature)}.")
            }
        )

        if (character.systemPrompt.isNotBlank()) {
            sections += PromptSection(
                title = "[STRICT SYSTEM PROMPT]",
                content = character.systemPrompt.trim()
            )
        }

        sections += PromptSection(
            title = "[CHARACTER PROFILE]",
            content = buildString {
                appendLine("Name: ${character.name.trim()}")
                if (character.bio.isNotBlank()) appendLine("Bio: ${character.bio.trim()}")
                if (character.tags.isNotEmpty()) appendLine("Tags: ${character.tags.joinToString(", ")}")
                if (character.speakingStyle.isNotBlank()) appendLine("Speaking Style: ${character.speakingStyle.trim()}")
                if (character.tone.isNotBlank()) appendLine("Tone: ${character.tone.trim()}")
                append("Temperature: ${formatTemperature(character.temperature)}")
            }
        )

        if (character.personality.isNotBlank()) {
            sections += PromptSection(
                title = "[CHARACTER PERSONALITY]",
                content = character.personality.trim()
            )
        }

        if (character.scenario.isNotBlank()) {
            sections += PromptSection(
                title = "[SCENARIO]",
                content = character.scenario.trim()
            )
        }

        if (persona != null && (persona.name.isNotBlank() || persona.tags.isNotEmpty() || persona.personality.isNotBlank())) {
            sections += PromptSection(
                title = "[USER PERSONA]",
                content = buildString {
                    if (persona.name.isNotBlank()) appendLine("User Name: ${persona.name.trim()}")
                    if (persona.tags.isNotEmpty()) appendLine("User Tags: ${persona.tags.joinToString(", ")}")
                    if (persona.personality.isNotBlank()) append(persona.personality.trim())
                }.trim()
            )
        }

        if (character.exampleDialogues.isNotBlank()) {
            sections += PromptSection(
                title = "[EXAMPLE DIALOGUES]",
                content = character.exampleDialogues.trim()
            )
        }

        return sections
    }

    fun buildSystemInstructionText(
        character: RpCharacter,
        persona: UserPersona?
    ): String {
        return buildPromptSections(character, persona)
            .joinToString(separator = "\n\n") { section ->
                "${section.title}\n${section.content}"
            }
    }

    /**
     * Birinchi salomlashish + oxirgi 30 ta xabar olinadi.
     * Ketma-ket bir xil roldagi xabarlar bitta Content ichiga birlashtiriladi.
     */
    fun buildMergedHistory(messages: List<ChatMessage>): List<Content> {
        val valid = messages.filter { it.content.isNotBlank() }
        if (valid.isEmpty()) return emptyList()

        val firstGreeting = valid.firstOrNull { it.greeting }
        val nonGreetings = valid.filterNot { it.greeting }.takeLast(NocturneConstants.MAX_HISTORY_MESSAGES)

        val selected = buildList {
            if (firstGreeting != null) add(firstGreeting)
            addAll(nonGreetings)
        }

        val merged = mutableListOf<Pair<String, StringBuilder>>()
        for (msg in selected) {
            val role = if (msg.role == MessageRole.MODEL) "model" else "user"
            if (merged.isNotEmpty() && merged.last().first == role) {
                merged.last().second.append("\n\n").append(msg.content.trim())
            } else {
                merged.add(role to StringBuilder(msg.content.trim()))
            }
        }

        return merged.map { (role, sb) ->
            content(role) { text(sb.toString()) }
        }
    }

    private fun createModel(
        character: RpCharacter,
        persona: UserPersona?
    ): GenerativeModel {
        val systemText = buildSystemInstructionText(character, persona)
        return Firebase.ai.generativeModel(
            modelName = NocturneConstants.MODEL_NAME,
            generationConfig = generationConfig {
                temperature = character.temperature.coerceIn(
                    NocturneConstants.TEMP_MIN,
                    NocturneConstants.TEMP_MAX
                )
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content { text(systemText) }
        )
    }

    /**
     * Uzilmaydigan streaming oqim:
     * - keepalive signallari bilan
     * - bo'sh javob yoki tarmoq xatosida 3 martagacha avtomatik qayta urinish
     * - to'liq tugamagan javobda oxirgi 80 belgi asosida 2 martagacha avtomatik davom ettirish
     */
    fun streamReply(
        character: RpCharacter,
        persona: UserPersona?,
        historyMessages: List<ChatMessage>,
        initialExistingText: String = "",
        isManualContinue: Boolean = false
    ): Flow<StreamEvent> = channelFlow {
        val keepAliveJob = launch {
            while (isActive) {
                delay(KEEPALIVE_INTERVAL_MS)
                trySend(StreamEvent.KeepAlive)
            }
        }

        val accumulated = StringBuilder(initialExistingText)
        try {
            val model = createModel(character, persona)
            val baseHistory = buildMergedHistory(historyMessages)

            // 1-bosqich: Dastlabki javob (yoki qo'lda davom ettirish) — 3 martagacha qayta urinish
            var attempt = 0
            var initialFinishReason: FinishReason? = null
            var initialSucceeded = false
            var lastError: Exception? = null
            val startLen = accumulated.length

            while (attempt < NocturneConstants.MAX_RETRY_ATTEMPTS && !initialSucceeded) {
                attempt++
                if (attempt > 1) {
                    send(StreamEvent.Status("Qayta urinilmoqda ($attempt/${NocturneConstants.MAX_RETRY_ATTEMPTS})..."))
                    delay(700L * attempt)
                }

                try {
                    val promptContents = if (isManualContinue && accumulated.isNotBlank()) {
                        val anchor = accumulated.toString().takeLast(NocturneConstants.CONTINUATION_ANCHOR_CHARS)
                        buildContinuationContents(baseHistory, accumulated.toString(), anchor)
                    } else {
                        ensureStartsWithUser(baseHistory)
                    }

                    val chunkBuilder = StringBuilder()
                    var finishReason: FinishReason? = null
                    withTimeout(ATTEMPT_TIMEOUT_MS) {
                        model.generateContentStream(promptContents).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                chunkBuilder.append(delta)
                                val combined = if (isManualContinue && accumulated.isNotEmpty()) {
                                    mergeContinuation(accumulated.toString(), chunkBuilder.toString())
                                } else {
                                    chunkBuilder.toString()
                                }
                                send(StreamEvent.Delta(combined, combined.length))
                            }
                            chunk.candidates.firstOrNull()?.finishReason?.let { finishReason = it }
                        }
                    }

                    val generated = chunkBuilder.toString()
                    if (generated.isNotBlank()) {
                        if (isManualContinue && accumulated.isNotEmpty()) {
                            val merged = mergeContinuation(accumulated.toString(), generated)
                            accumulated.clear()
                            accumulated.append(merged)
                        } else {
                            accumulated.clear()
                            accumulated.append(generated)
                        }
                        initialFinishReason = finishReason
                        initialSucceeded = true
                    } else {
                        lastError = IllegalStateException("Model bo'sh javob qaytardi.")
                        Log.w(TAG, "Empty response on attempt $attempt")
                    }
                } catch (e: TimeoutCancellationException) {
                    lastError = e
                    Log.w(TAG, "Attempt $attempt timed out", e)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isRetryable(e)) {
                        Log.e(TAG, "Non-retryable AI error", e)
                        val partial = accumulated.toString()
                        send(
                            StreamEvent.Error(
                                message = formatFriendlyError(e),
                                partialText = partial
                            )
                        )
                        return@channelFlow
                    }
                    lastError = e
                    Log.w(TAG, "Retryable AI error on attempt $attempt", e)
                }
            }

            if (!initialSucceeded || accumulated.length == startLen) {
                val msg = lastError?.let { formatFriendlyError(it) }
                    ?: "Javob olinmadi. Qayta urinib ko‘ring."
                send(StreamEvent.Error(msg, accumulated.toString()))
                return@channelFlow
            }

            // 2-bosqich: Agar javob to'liq tugamagan bo'lsa, oxirgi 80 belgi asosida 2 martagacha avtomatik davom ettirish
            var continueAttempt = 0
            var currentFinishReason = initialFinishReason
            var finalStatus = MessageStatus.COMPLETED

            while (
                continueAttempt < NocturneConstants.MAX_AUTO_CONTINUE_ATTEMPTS &&
                isResponseIncomplete(accumulated.toString(), currentFinishReason)
            ) {
                continueAttempt++
                send(StreamEvent.Status("Davom ettirilmoqda ($continueAttempt/${NocturneConstants.MAX_AUTO_CONTINUE_ATTEMPTS})..."))
                val anchor = accumulated.toString().takeLast(NocturneConstants.CONTINUATION_ANCHOR_CHARS)
                val contContents = buildContinuationContents(baseHistory, accumulated.toString(), anchor)

                try {
                    val contBuffer = StringBuilder()
                    var nextFinishReason: FinishReason? = null
                    withTimeout(ATTEMPT_TIMEOUT_MS) {
                        model.generateContentStream(contContents).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                contBuffer.append(delta)
                                val merged = mergeContinuation(accumulated.toString(), contBuffer.toString())
                                send(StreamEvent.Delta(merged, merged.length))
                            }
                            chunk.candidates.firstOrNull()?.finishReason?.let { nextFinishReason = it }
                        }
                    }

                    val contText = contBuffer.toString()
                    if (contText.isNotBlank()) {
                        val merged = mergeContinuation(accumulated.toString(), contText)
                        if (merged.length == accumulated.length) {
                            break
                        }
                        accumulated.clear()
                        accumulated.append(merged)
                        currentFinishReason = nextFinishReason
                    } else {
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Auto-continue attempt $continueAttempt failed", e)
                    finalStatus = MessageStatus.INCOMPLETE
                    break
                }
            }

            val finalText = accumulated.toString()
            if (isResponseIncomplete(finalText, currentFinishReason) && continueAttempt >= NocturneConstants.MAX_AUTO_CONTINUE_ATTEMPTS) {
                finalStatus = MessageStatus.INCOMPLETE
            }
            send(
                StreamEvent.Done(
                    text = finalText,
                    chars = finalText.length,
                    status = finalStatus
                )
            )
        } catch (e: CancellationException) {
            throw e
        } finally {
            keepAliveJob.cancel()
        }
    }

    private fun ensureStartsWithUser(history: List<Content>): List<Content> {
        if (history.isEmpty()) {
            return listOf(content("user") { text("Suhbatni boshlaymiz.") })
        }
        return if (history.first().role == "model") {
            listOf(content("user") { text("[Suhbat konteksti]") }) + history
        } else {
            history
        }
    }

    private fun buildContinuationContents(
        baseHistory: List<Content>,
        fullExisting: String,
        anchorLast80: String
    ): List<Content> {
        val cleaned = ensureStartsWithUser(baseHistory).toMutableList()
        // If baseHistory ended with model message, replace or append continuation directive
        if (cleaned.isNotEmpty() && cleaned.last().role == "model") {
            cleaned[cleaned.lastIndex] = content("model") { text(fullExisting) }
        } else {
            cleaned += content("model") { text(fullExisting) }
        }
        cleaned += content("user") {
            text(
                "Oldingi javobing quyidagi joyda to‘xtab qoldi: \"$anchorLast80\". " +
                    "Aynan shu joydan uzluksiz davom et. Takrorlama, yangi salomlashish yozma va " +
                    "barcha gap, qo‘shtirnoq hamda *yulduzcha* harakatlarni oxirigacha tugat."
            )
        }
        return cleaned
    }

    private fun mergeContinuation(existing: String, addition: String): String {
        val cleanAddition = addition.trimStart('\n', ' ')
        if (cleanAddition.isEmpty()) return existing
        val maxOverlap = minOf(100, existing.length, cleanAddition.length)
        var overlap = 0
        for (len in maxOverlap downTo 8) {
            if (existing.endsWith(cleanAddition.substring(0, len))) {
                overlap = len
                break
            }
        }
        if (overlap > 0) {
            return existing + cleanAddition.substring(overlap)
        }
        val needsSpace = existing.isNotEmpty() &&
            !existing.last().isWhitespace() &&
            !cleanAddition.first().isWhitespace() &&
            cleanAddition.first() !in listOf('.', ',', '!', '?', ';', ':', '*', '"', '”', '’', ')')
        return if (needsSpace) "$existing $cleanAddition" else "$existing$cleanAddition"
    }

    private fun isResponseIncomplete(text: String, finishReason: FinishReason?): Boolean {
        if (finishReason == FinishReason.MAX_TOKENS) return true
        val trimmed = text.trim()
        if (trimmed.length < 20) return false
        // Check unclosed single asterisks (ignoring **)
        val singleStars = trimmed.replace("**", "").count { it == '*' }
        if (singleStars % 2 != 0) return true
        // Check unclosed double quotes
        val quotes = trimmed.count { it == '"' }
        if (quotes % 2 != 0 && quotes > 0) return true
        return false
    }

    private fun isRetryable(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is TimeoutCancellationException) {
            return true
        }
        val msg = e.message.orEmpty().lowercase()
        if ("api key" in msg || "app check" in msg || NON_RETRYABLE_STATUS_REGEX.containsMatchIn(msg)) {
            return false
        }
        if (e is ServerException) {
            return true
        }
        return "network" in msg ||
            "timeout" in msg ||
            "unavailable" in msg ||
            "overloaded" in msg ||
            "connection" in msg ||
            "unknownhost" in msg ||
            "429" in msg ||
            "503" in msg ||
            "504" in msg
    }

    private fun formatFriendlyError(e: Exception): String {
        val raw = e.message.orEmpty()
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException ->
                "Javob olish vaqti tugadi. Tarmoqni tekshirib, qayta urinib ko‘ring."
            "app check" in raw.lowercase() || "403" in raw ->
                "Firebase App Check ruxsati xatosi (HTTP 403): $raw"
            "400" in raw ->
                "So‘rov formatida xatolik (HTTP 400): $raw"
            "404" in raw ->
                "Model yoki manzil topilmadi (HTTP 404): $raw"
            e is QuotaExceededException || "429" in raw ->
                "So‘rovlar limiti vaqtincha tugadi (429). Biroz kutib qayta urining."
            else -> raw.ifBlank { "AI javobini olishda xatolik yuz berdi." }
        }
    }
}
