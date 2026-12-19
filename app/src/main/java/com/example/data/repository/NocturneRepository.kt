package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.NocturneDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.ChatMessage
import com.example.data.model.FirestoreCharacter
import com.example.data.model.FirestoreChatMessage
import com.example.data.model.FirestorePersona
import com.example.data.model.MessageRole
import com.example.data.model.MessageStatus
import com.example.data.model.NocturneConstants
import com.example.data.model.RecentChatPreview
import com.example.data.model.RpCharacter
import com.example.data.model.UserPersona
import com.example.data.model.newId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "NocturneRepo"

class NocturneRepository(
    private val context: Context,
    private val database: NocturneDatabase,
    private val prefs: PreferencesManager,
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        database = NocturneDatabase.getInstance(context.applicationContext),
        prefs = PreferencesManager(context.applicationContext),
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val characterDao = database.characterDao()
    private val personaDao = database.personaDao()
    private val messageDao = database.chatMessageDao()

    val characters: Flow<List<RpCharacter>> =
        characterDao.observeAll().map { list -> list.map { it.toDomain() } }

    val personas: Flow<List<UserPersona>> =
        personaDao.observeAll().map { list -> list.map { it.toDomain() } }

    val activePersonaId: Flow<String?> = prefs.activePersonaId

    val activePersona: Flow<UserPersona?> =
        combine(personas, activePersonaId) { list, activeId ->
            list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
        }

    val recentChats: Flow<List<RecentChatPreview>> =
        combine(characters, messageDao.observeAllMessages()) { charList, msgEntities ->
            val latestByChar = msgEntities
                .groupBy { it.characterId }
                .mapValues { (_, msgs) -> msgs.maxByOrNull { it.timestampMillis }?.toDomain() }
            charList.mapNotNull { char ->
                val last = latestByChar[char.id]
                if (last != null) RecentChatPreview(char, last) else null
            }.sortedByDescending { it.lastMessage?.timestampMillis ?: 0L }
        }

    fun observeMessages(characterId: String): Flow<List<ChatMessage>> =
        messageDao.observeForCharacter(characterId).map { list -> list.map { it.toDomain() } }

    suspend fun getCharacterById(id: String): RpCharacter? =
        characterDao.getById(id)?.toDomain()

    suspend fun getMessagesSnapshot(characterId: String): List<ChatMessage> =
        messageDao.getForCharacter(characterId).map { it.toDomain() }

    suspend fun ensureDefaultPersonaIfEmpty() {
        if (personaDao.count() == 0) {
            val defaultPersona = UserPersona(
                id = newId("persona"),
                name = "Foydalanuvchi",
                tags = emptyList(),
                personality = ""
            )
            personaDao.upsert(defaultPersona.toEntity())
            prefs.setActivePersonaId(defaultPersona.id)
        } else {
            val currentActive = prefs.activePersonaId.firstOrNull()
            if (currentActive == null || personaDao.getById(currentActive) == null) {
                val first = personaDao.observeAll().firstOrNull()?.firstOrNull()
                if (first != null) prefs.setActivePersonaId(first.id)
            }
        }
    }

    suspend fun saveCharacter(character: RpCharacter) {
        val now = System.currentTimeMillis()
        val existing = characterDao.getById(character.id)
        val sanitized = character.copy(
            id = sanitizeDocId(character.id, "char"),
            name = character.name.trim().take(120),
            temperature = character.temperature.coerceIn(NocturneConstants.TEMP_MIN, NocturneConstants.TEMP_MAX),
            tags = character.tags.distinct().take(11),
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        characterDao.upsert(sanitized.toEntity())

        // Agar yangi personaj bo'lsa va firstGreeting mavjud bo'lsa, suhbatni salomlashish bilan boshlaymiz
        if (sanitized.firstGreeting.isNotBlank()) {
            val existingMessages = messageDao.getForCharacter(sanitized.id)
            if (existingMessages.isEmpty()) {
                val greetingMsg = ChatMessage(
                    id = newId("msg"),
                    characterId = sanitized.id,
                    personaId = prefs.activePersonaId.firstOrNull(),
                    role = MessageRole.MODEL,
                    content = sanitized.firstGreeting.trim(),
                    status = MessageStatus.COMPLETED,
                    greeting = true,
                    timestampMillis = now
                )
                messageDao.upsert(greetingMsg.toEntity())
                syncMessageInBackground(greetingMsg, isCreate = true)
            }
        }

        // Bulutga fon rejimida yozish (UI yoki AI ni kutib turmaydi)
        syncCharacterInBackground(sanitized, isCreate = existing == null)
    }

    suspend fun deleteCharacter(characterId: String) {
        characterDao.deleteById(characterId)
        messageDao.deleteAllForCharacter(characterId)
        val uid = currentUidOrNull() ?: return
        syncScope.launch {
            try {
                val msgsRef = db.collection("users").document(uid)
                    .collection("chats").document(characterId)
                    .collection("messages")
                val snap = msgsRef.get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
                db.collection("users").document(uid)
                    .collection("characters").document(characterId)
                    .delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "users/$uid/characters/$characterId")
            }
        }
    }

    suspend fun savePersona(persona: UserPersona, setActive: Boolean = true) {
        val now = System.currentTimeMillis()
        val existing = personaDao.getById(persona.id)
        val sanitized = persona.copy(
            id = sanitizeDocId(persona.id, "persona"),
            name = persona.name.trim().take(120),
            tags = persona.tags.distinct().take(9),
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        personaDao.upsert(sanitized.toEntity())
        if (setActive) {
            prefs.setActivePersonaId(sanitized.id)
        }
        syncPersonaInBackground(sanitized, isCreate = existing == null)
    }

    suspend fun setActivePersona(personaId: String) {
        prefs.setActivePersonaId(personaId)
    }

    suspend fun deletePersona(personaId: String) {
        personaDao.deleteById(personaId)
        val remaining = personaDao.observeAll().firstOrNull().orEmpty()
        if (prefs.activePersonaId.firstOrNull() == personaId) {
            prefs.setActivePersonaId(remaining.firstOrNull()?.id)
        }
        val uid = currentUidOrNull() ?: return
        syncScope.launch {
            try {
                db.collection("users").document(uid)
                    .collection("personas").document(personaId)
                    .delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "users/$uid/personas/$personaId")
            }
        }
    }

    suspend fun ensureGreetingMessage(character: RpCharacter) {
        if (character.firstGreeting.isBlank()) return
        val existing = messageDao.getForCharacter(character.id)
        if (existing.isEmpty()) {
            val greetingMsg = ChatMessage(
                id = newId("msg"),
                characterId = character.id,
                personaId = prefs.activePersonaId.firstOrNull(),
                role = MessageRole.MODEL,
                content = character.firstGreeting.trim(),
                status = MessageStatus.COMPLETED,
                greeting = true,
                timestampMillis = System.currentTimeMillis()
            )
            messageDao.upsert(greetingMsg.toEntity())
            syncMessageInBackground(greetingMsg, isCreate = true)
        }
    }

    suspend fun saveMessage(message: ChatMessage) {
        val existing = messageDao.getById(message.id)
        val sanitized = message.copy(
            id = sanitizeDocId(message.id, "msg"),
            characterId = sanitizeDocId(message.characterId, "char"),
            personaId = message.personaId?.takeIf { it.isNotBlank() }?.take(128)
        )
        messageDao.upsert(sanitized.toEntity())
        // Bulutga fon rejimida yuborish
        syncMessageInBackground(sanitized, isCreate = existing == null)
    }

    suspend fun saveMessageLocalOnly(message: ChatMessage) {
        messageDao.upsert(message.toEntity())
    }

    suspend fun deleteMessage(characterId: String, messageId: String) {
        messageDao.deleteById(messageId)
        val uid = currentUidOrNull() ?: return
        syncScope.launch {
            try {
                db.collection("users").document(uid)
                    .collection("chats").document(characterId)
                    .collection("messages").document(messageId)
                    .delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(
                    e,
                    OperationType.DELETE,
                    "users/$uid/chats/$characterId/messages/$messageId"
                )
            }
        }
    }

    suspend fun clearChat(character: RpCharacter) {
        messageDao.deleteAllForCharacter(character.id)
        val uid = currentUidOrNull()
        if (uid != null) {
            syncScope.launch {
                try {
                    val col = db.collection("users").document(uid)
                        .collection("chats").document(character.id)
                        .collection("messages")
                    val snap = col.get().await()
                    for (doc in snap.documents) {
                        doc.reference.delete().await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(
                        e,
                        OperationType.DELETE,
                        "users/$uid/chats/${character.id}/messages"
                    )
                }
            }
        }
        if (character.firstGreeting.isNotBlank()) {
            ensureGreetingMessage(character)
        }
    }

    /**
     * Google bilan tizimga kirgandan so'ng bulutdan mavjud personaj va personalarni
     * lokal bazaga sinxronlash (mavjud lokal rasmlar yo'qolmaydi).
     */
    suspend fun pullFromCloud(): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.success(Unit)
        return try {
            val charSnap = db.collection("users").document(uid)
                .collection("characters").get().await()
            val remoteChars = charSnap.toObjects(
                FirestoreCharacter::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            for (rc in remoteChars) {
                if (rc.id.isBlank() || rc.name.isBlank()) continue
                val local = characterDao.getById(rc.id)
                val remoteUpdated = rc.updatedAt?.toDate()?.time ?: 0L
                if (local == null || remoteUpdated > local.updatedAtMillis) {
                    val merged = RpCharacter(
                        id = rc.id,
                        name = rc.name,
                        photoPath = local?.photoPath,
                        bio = rc.bio,
                        firstGreeting = rc.firstGreeting,
                        personality = rc.personality,
                        scenario = rc.scenario,
                        exampleDialogues = rc.exampleDialogues,
                        systemPrompt = rc.systemPrompt,
                        tags = rc.tags.take(11),
                        speakingStyle = rc.speakingStyle,
                        tone = rc.tone,
                        temperature = rc.temperature.toFloat()
                            .coerceIn(NocturneConstants.TEMP_MIN, NocturneConstants.TEMP_MAX),
                        createdAtMillis = rc.createdAt?.toDate()?.time ?: local?.createdAtMillis ?: System.currentTimeMillis(),
                        updatedAtMillis = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                    characterDao.upsert(merged.toEntity())
                }
            }

            val personaSnap = db.collection("users").document(uid)
                .collection("personas").get().await()
            val remotePersonas = personaSnap.toObjects(
                FirestorePersona::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            for (rp in remotePersonas) {
                if (rp.id.isBlank() || rp.name.isBlank()) continue
                val local = personaDao.getById(rp.id)
                val remoteUpdated = rp.updatedAt?.toDate()?.time ?: 0L
                if (local == null || remoteUpdated > local.updatedAtMillis) {
                    val merged = UserPersona(
                        id = rp.id,
                        name = rp.name,
                        photoPath = local?.photoPath,
                        tags = rp.tags.take(9),
                        personality = rp.personality,
                        createdAtMillis = rp.createdAt?.toDate()?.time ?: local?.createdAtMillis ?: System.currentTimeMillis(),
                        updatedAtMillis = remoteUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                    personaDao.upsert(merged.toEntity())
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun pullChatMessagesFromCloud(characterId: String) {
        val uid = currentUidOrNull() ?: return
        try {
            val snap = db.collection("users").document(uid)
                .collection("chats").document(characterId)
                .collection("messages")
                .get().await()
            val remoteMessages = snap.toObjects(
                FirestoreChatMessage::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            for (rm in remoteMessages) {
                if (rm.id.isBlank()) continue
                val local = messageDao.getById(rm.id)
                if (local == null) {
                    messageDao.upsert(
                        ChatMessage(
                            id = rm.id,
                            characterId = characterId,
                            personaId = rm.personaId,
                            role = MessageRole.fromRaw(rm.role),
                            content = rm.content,
                            status = MessageStatus.fromRaw(rm.status),
                            greeting = rm.greeting,
                            timestampMillis = rm.timestampMillis
                        ).toEntity()
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/chats/$characterId/messages")
        }
    }

    private fun syncCharacterInBackground(character: RpCharacter, isCreate: Boolean) {
        val uid = currentUidOrNull() ?: return
        val path = "users/$uid/characters/${character.id}"
        syncScope.launch {
            try {
                val docRef = db.collection("users").document(uid)
                    .collection("characters").document(character.id)
                val existingSnap = if (isCreate) null else docRef.get().await()
                if (existingSnap != null && existingSnap.exists()) {
                    docRef.update(
                        mapOf(
                            "name" to character.name.take(120),
                            "bio" to character.bio.take(1500),
                            "firstGreeting" to character.firstGreeting.take(10000),
                            "personality" to character.personality.take(100000),
                            "scenario" to character.scenario.take(60000),
                            "exampleDialogues" to character.exampleDialogues.take(80000),
                            "systemPrompt" to character.systemPrompt.take(80000),
                            "tags" to character.tags.take(11),
                            "speakingStyle" to character.speakingStyle.take(500),
                            "tone" to character.tone.take(500),
                            "temperature" to character.temperature.toDouble(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "name" to character.name.take(120),
                            "bio" to character.bio.take(1500),
                            "firstGreeting" to character.firstGreeting.take(10000),
                            "personality" to character.personality.take(100000),
                            "scenario" to character.scenario.take(60000),
                            "exampleDialogues" to character.exampleDialogues.take(80000),
                            "systemPrompt" to character.systemPrompt.take(80000),
                            "tags" to character.tags.take(11),
                            "speakingStyle" to character.speakingStyle.take(500),
                            "tone" to character.tone.take(500),
                            "temperature" to character.temperature.toDouble(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Background character sync failed", e)
                handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            }
        }
    }

    private fun syncPersonaInBackground(persona: UserPersona, isCreate: Boolean) {
        val uid = currentUidOrNull() ?: return
        val path = "users/$uid/personas/${persona.id}"
        syncScope.launch {
            try {
                val docRef = db.collection("users").document(uid)
                    .collection("personas").document(persona.id)
                val existingSnap = if (isCreate) null else docRef.get().await()
                if (existingSnap != null && existingSnap.exists()) {
                    docRef.update(
                        mapOf(
                            "name" to persona.name.take(120),
                            "tags" to persona.tags.take(9),
                            "personality" to persona.personality.take(120000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "name" to persona.name.take(120),
                            "tags" to persona.tags.take(9),
                            "personality" to persona.personality.take(120000),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Background persona sync failed", e)
                handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            }
        }
    }

    private fun syncMessageInBackground(message: ChatMessage, isCreate: Boolean) {
        val uid = currentUidOrNull() ?: return
        val path = "users/$uid/chats/${message.characterId}/messages/${message.id}"
        syncScope.launch {
            try {
                val docRef = db.collection("users").document(uid)
                    .collection("chats").document(message.characterId)
                    .collection("messages").document(message.id)
                val existingSnap = if (isCreate) null else docRef.get().await()
                if (existingSnap != null && existingSnap.exists()) {
                    val updateMap = mutableMapOf<String, Any>(
                        "content" to message.content.take(120000),
                        "status" to message.status.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    message.personaId?.takeIf { it.isNotBlank() }?.let {
                        updateMap["personaId"] = it.take(128)
                    }
                    docRef.update(updateMap).await()
                } else {
                    val payload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "characterId" to message.characterId,
                        "role" to message.role.raw,
                        "content" to message.content.take(120000),
                        "status" to message.status.raw,
                        "greeting" to message.greeting,
                        "timestampMillis" to message.timestampMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    message.personaId?.takeIf { it.isNotBlank() }?.let {
                        payload["personaId"] = it.take(128)
                    }
                    docRef.set(payload).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Background message sync failed", e)
                handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            }
        }
    }

    private fun currentUidOrNull(): String? = try {
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    private fun sanitizeDocId(raw: String, prefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return if (cleaned.isNotBlank()) cleaned else newId(prefix)
    }
}
