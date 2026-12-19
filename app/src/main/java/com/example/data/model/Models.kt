package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

object NocturneConstants {
    const val BIO_MAX_WORDS = 50
    const val GREETING_MAX_WORDS = 300
    const val PERSONALITY_MAX_WORDS = 5000
    const val SCENARIO_MAX_WORDS = 3000
    const val EXAMPLE_DIALOGUES_MAX_WORDS = 4000
    const val SYSTEM_PROMPT_MAX_WORDS = 4000
    const val USER_PERSONALITY_MAX_WORDS = 6000

    const val TEMP_MIN = 0.00f
    const val TEMP_MAX = 2.00f
    const val TEMP_STEP = 0.05f
    const val TEMP_DEFAULT = 0.85f

    const val MODEL_NAME = "gemini-3.5-flash-lite"
    const val MAX_HISTORY_MESSAGES = 30
    const val MAX_RETRY_ATTEMPTS = 3
    const val MAX_AUTO_CONTINUE_ATTEMPTS = 2
    const val CONTINUATION_ANCHOR_CHARS = 80

    val CHARACTER_TAGS = listOf(
        "Male",
        "Female",
        "Romantic",
        "Dominant",
        "AI-assistant",
        "Affectionate",
        "Supporter",
        "Caring",
        "Introvert",
        "Ambivert",
        "Extrovert"
    )

    val PERSONA_TAGS = listOf(
        "Male",
        "Female",
        "Dominant",
        "Introvert",
        "Extrovert",
        "Affectionate",
        "Supporter",
        "Caring",
        "Ambivert"
    )

    val SPEAKING_STYLE_PRESETS = listOf(
        "Tabiiy va xotirjam",
        "Rasmiy va aniq",
        "Qisqa va lo‘nda",
        "Chuqur va falsafiy",
        "Badiiy va tasviriy",
        "Do‘stona va samimiy",
        "Tahliliy va mantiqiy"
    )

    val TONE_PRESETS = listOf(
        "Xotirjam",
        "Jiddiy",
        "Muloyim",
        "Ishonchli",
        "Neytral",
        "Tahliliy",
        "Sabrli"
    )
}

fun countWords(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(Regex("\\s+")).count { it.isNotEmpty() }
}

fun snapTemperature(value: Float): Float {
    val clamped = value.coerceIn(NocturneConstants.TEMP_MIN, NocturneConstants.TEMP_MAX)
    val steps = Math.round(clamped / NocturneConstants.TEMP_STEP)
    return (steps * NocturneConstants.TEMP_STEP).coerceIn(
        NocturneConstants.TEMP_MIN,
        NocturneConstants.TEMP_MAX
    )
}

fun formatTemperature(value: Float): String = String.format("%.2f", snapTemperature(value))

fun temperatureCalibrationDescription(temp: Float): String {
    return when {
        temp < 0.35f -> "Juda aniq, izchil va takrorlanuvchi mantiqiy javoblar"
        temp < 0.75f -> "Barqaror, realistik va muvozanatli suhbat uslubi"
        temp < 1.15f -> "Tabiiy, jonli va me'yorida ijodiy javoblar"
        temp < 1.55f -> "Boy tasviriy, kutilmagan va erkinroq dialoglar"
        else -> "Yuqori ijodiy va tajribaviy javoblar (kamroq bashorat qilinadigan)"
    }
}

fun extractInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts[0].first()}${parts[1].first()}".uppercase()
    }
}

fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

data class RpCharacter(
    val id: String = newId("char"),
    val name: String = "",
    val photoPath: String? = null,
    val bio: String = "",
    val firstGreeting: String = "",
    val personality: String = "",
    val scenario: String = "",
    val exampleDialogues: String = "",
    val systemPrompt: String = "",
    val tags: List<String> = emptyList(),
    val speakingStyle: String = "",
    val tone: String = "",
    val temperature: Float = NocturneConstants.TEMP_DEFAULT,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class UserPersona(
    val id: String = newId("persona"),
    val name: String = "",
    val photoPath: String? = null,
    val tags: List<String> = emptyList(),
    val personality: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class MessageRole(val raw: String) {
    USER("user"),
    MODEL("model");

    companion object {
        fun fromRaw(raw: String): MessageRole =
            entries.firstOrNull { it.raw == raw } ?: USER
    }
}

enum class MessageStatus(val raw: String) {
    COMPLETED("completed"),
    STOPPED("stopped"),
    INCOMPLETE("incomplete"),
    ERROR("error");

    companion object {
        fun fromRaw(raw: String): MessageStatus =
            entries.firstOrNull { it.raw == raw } ?: COMPLETED
    }
}

data class ChatMessage(
    val id: String = newId("msg"),
    val characterId: String = "",
    val personaId: String? = null,
    val role: MessageRole = MessageRole.USER,
    val content: String = "",
    val status: MessageStatus = MessageStatus.COMPLETED,
    val greeting: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class RecentChatPreview(
    val character: RpCharacter,
    val lastMessage: ChatMessage?
)

// Firestore DTO models (always have defaults, @Keep, @IgnoreExtraProperties, @DocumentId, nullable Timestamp?)
@Keep
@IgnoreExtraProperties
data class FirestoreCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val bio: String = "",
    val firstGreeting: String = "",
    val personality: String = "",
    val scenario: String = "",
    val exampleDialogues: String = "",
    val systemPrompt: String = "",
    val tags: List<String> = emptyList(),
    val speakingStyle: String = "",
    val tone: String = "",
    val temperature: Double = NocturneConstants.TEMP_DEFAULT.toDouble(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestorePersona(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val tags: List<String> = emptyList(),
    val personality: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val characterId: String = "",
    val personaId: String? = null,
    val role: String = "user",
    val content: String = "",
    val status: String = "completed",
    val greeting: Boolean = false,
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Streaming events mirroring SSE contract (keepalive + compact done event)
sealed interface StreamEvent {
    data object KeepAlive : StreamEvent
    data class Status(val label: String) : StreamEvent
    data class Delta(val accumulatedText: String, val chars: Int) : StreamEvent
    data class Done(val text: String, val chars: Int, val status: MessageStatus) : StreamEvent
    data class Error(val message: String, val partialText: String) : StreamEvent
}

data class ActiveAuthUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?
)
