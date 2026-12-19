package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.NocturneAiEngine
import com.example.data.ai.PromptSection
import com.example.data.model.ActiveAuthUser
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.data.model.MessageStatus
import com.example.data.model.RecentChatPreview
import com.example.data.model.RpCharacter
import com.example.data.model.StreamEvent
import com.example.data.model.UserPersona
import com.example.data.model.newId
import com.example.data.repository.NocturneRepository
import com.example.data.util.ImageStorageUtil
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NocturneVM"

data class ChatStreamUiState(
    val isStreaming: Boolean = false,
    val statusLabel: String = "",
    val streamingMessageId: String? = null,
    val streamingText: String = "",
    val charsCount: Int = 0,
    val lastDoneInfo: String? = null,
    val errorMessage: String? = null,
    val keepAliveTick: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class NocturneViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: NocturneRepository = NocturneRepository(application),
    private val aiEngine: NocturneAiEngine = NocturneAiEngine()
) : AndroidViewModel(application) {

    val characters: StateFlow<List<RpCharacter>> = repository.characters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personas: StateFlow<List<UserPersona>> = repository.personas
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePersona: StateFlow<UserPersona?> = repository.activePersona
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentChats: StateFlow<List<RecentChatPreview>> = repository.recentChats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeCharacterId = MutableStateFlow<String?>(null)
    val activeCharacterId: StateFlow<String?> = _activeCharacterId.asStateFlow()

    val currentMessages: StateFlow<List<ChatMessage>> = _activeCharacterId
        .flatMapLatest { charId ->
            if (charId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(charId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _streamState = MutableStateFlow(ChatStreamUiState())
    val streamState: StateFlow<ChatStreamUiState> = _streamState.asStateFlow()

    private val _authUser = MutableStateFlow<ActiveAuthUser?>(null)
    val authUser: StateFlow<ActiveAuthUser?> = _authUser.asStateFlow()

    private val _syncMessage = MutableStateFlow("Lokal rejim")
    val syncMessage: StateFlow<String> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private var activeStreamJob: Job? = null
    private var authListener: FirebaseAuth.AuthStateListener? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultPersonaIfEmpty()
        }
        try {
            val auth = Firebase.auth
            _authUser.value = auth.currentUser?.toActiveAuthUser()
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser?.toActiveAuthUser()
                val previousUid = _authUser.value?.uid
                _authUser.value = user
                if (user != null) {
                    if (previousUid != user.uid) {
                        syncFromCloud()
                    }
                } else {
                    _syncMessage.value = "Lokal rejim"
                }
            }
            authListener = listener
            auth.addAuthStateListener(listener)
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseAuth listener skipped", e)
        }
    }

    private fun com.google.firebase.auth.FirebaseUser.toActiveAuthUser() = ActiveAuthUser(
        uid = uid,
        displayName = displayName?.takeIf { it.isNotBlank() } ?: email ?: "Foydalanuvchi",
        email = email.orEmpty(),
        photoUrl = photoUrl?.toString()
    )

    fun syncFromCloud() {
        if (_authUser.value == null || _isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = "Sinxronlanmoqda..."
            val result = repository.pullFromCloud()
            _isSyncing.value = false
            _syncMessage.value = if (result.isSuccess) {
                "Bulut bilan sinxronlangan"
            } else {
                "Bulutga ulanishda xato"
            }
        }
    }

    fun openChat(character: RpCharacter) {
        _activeCharacterId.value = character.id
        _streamState.value = ChatStreamUiState()
        viewModelScope.launch {
            repository.ensureGreetingMessage(character)
            if (_authUser.value != null) {
                repository.pullChatMessagesFromCloud(character.id)
            }
        }
    }

    fun closeChat() {
        stopStreaming()
        _activeCharacterId.value = null
        _streamState.value = ChatStreamUiState()
    }

    fun getPromptSections(character: RpCharacter): List<PromptSection> {
        return aiEngine.buildPromptSections(character, activePersona.value)
    }

    suspend fun saveCompressedAvatar(uri: Uri, ownerId: String): String? {
        return ImageStorageUtil.saveCompressedAvatar(getApplication(), uri, ownerId)
    }

    fun saveCharacter(character: RpCharacter, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCharacter(character)
            onSaved()
        }
    }

    fun deleteCharacter(characterId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            if (_activeCharacterId.value == characterId) {
                closeChat()
            }
            val existing = repository.getCharacterById(characterId)
            ImageStorageUtil.deleteAvatar(existing?.photoPath)
            repository.deleteCharacter(characterId)
            onDeleted()
        }
    }

    fun savePersona(persona: UserPersona, setActive: Boolean = true, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.savePersona(persona, setActive)
            onSaved()
        }
    }

    fun setActivePersona(personaId: String) {
        viewModelScope.launch {
            repository.setActivePersona(personaId)
        }
    }

    fun deletePersona(personaId: String) {
        viewModelScope.launch {
            val target = personas.value.firstOrNull { it.id == personaId }
            ImageStorageUtil.deleteAvatar(target?.photoPath)
            repository.deletePersona(personaId)
        }
    }

    fun sendMessage(character: RpCharacter, userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _streamState.value.isStreaming) return

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val userMsg = ChatMessage(
                id = newId("msg"),
                characterId = character.id,
                personaId = activePersona.value?.id,
                role = MessageRole.USER,
                content = trimmed,
                status = MessageStatus.COMPLETED,
                greeting = false,
                timestampMillis = now
            )
            repository.saveMessage(userMsg)
            val history = repository.getMessagesSnapshot(character.id)
            startStreamingReply(
                character = character,
                history = history,
                targetMessageId = newId("msg"),
                initialExistingText = "",
                isManualContinue = false
            )
        }
    }

    fun continueLastMessage(character: RpCharacter) {
        if (_streamState.value.isStreaming) return
        viewModelScope.launch {
            val history = repository.getMessagesSnapshot(character.id)
            val lastModel = history.lastOrNull { it.role == MessageRole.MODEL } ?: return@launch
            startStreamingReply(
                character = character,
                history = history,
                targetMessageId = lastModel.id,
                initialExistingText = lastModel.content,
                isManualContinue = true
            )
        }
    }

    fun regenerateLastMessage(character: RpCharacter) {
        if (_streamState.value.isStreaming) return
        viewModelScope.launch {
            val history = repository.getMessagesSnapshot(character.id)
            val lastModel = history.lastOrNull { it.role == MessageRole.MODEL && !it.greeting }
                ?: return@launch
            repository.deleteMessage(character.id, lastModel.id)
            val trimmedHistory = repository.getMessagesSnapshot(character.id)
            startStreamingReply(
                character = character,
                history = trimmedHistory,
                targetMessageId = newId("msg"),
                initialExistingText = "",
                isManualContinue = false
            )
        }
    }

    private fun startStreamingReply(
        character: RpCharacter,
        history: List<ChatMessage>,
        targetMessageId: String,
        initialExistingText: String,
        isManualContinue: Boolean
    ) {
        activeStreamJob?.cancel()
        val persona = activePersona.value
        val placeholderTimestamp = if (isManualContinue) {
            history.firstOrNull { it.id == targetMessageId }?.timestampMillis
                ?: System.currentTimeMillis()
        } else {
            System.currentTimeMillis() + 1L
        }

        _streamState.value = ChatStreamUiState(
            isStreaming = true,
            statusLabel = if (isManualContinue) "Davom ettirilmoqda..." else "Javob yozilmoqda...",
            streamingMessageId = targetMessageId,
            streamingText = initialExistingText,
            charsCount = initialExistingText.length,
            lastDoneInfo = null,
            errorMessage = null
        )

        activeStreamJob = viewModelScope.launch {
            var latestText = initialExistingText
            var lastUiEmitAt = 0L
            var lastDiskSaveAt = 0L
            try {
                val baseMsg = ChatMessage(
                    id = targetMessageId,
                    characterId = character.id,
                    personaId = persona?.id,
                    role = MessageRole.MODEL,
                    content = latestText,
                    status = MessageStatus.INCOMPLETE,
                    greeting = false,
                    timestampMillis = placeholderTimestamp
                )

                aiEngine.streamReply(
                    character = character,
                    persona = persona,
                    historyMessages = history,
                    initialExistingText = initialExistingText,
                    isManualContinue = isManualContinue
                ).collect { event ->
                    when (event) {
                        is StreamEvent.KeepAlive -> {
                            // Keepalive signalini UI qayta chizishsiz yengil qayta ishlash
                        }
                        is StreamEvent.Status -> {
                            _streamState.value = _streamState.value.copy(
                                statusLabel = event.label
                            )
                        }
                        is StreamEvent.Delta -> {
                            latestText = event.accumulatedText
                            val nowMs = System.currentTimeMillis()
                            // Har 120ms da maksimal 1 marta UI yangilash — 1-2 GB RAM telefonlarda qotish bo'lmaydi
                            if (nowMs - lastUiEmitAt >= 120L || lastUiEmitAt == 0L) {
                                lastUiEmitAt = nowMs
                                _streamState.value = _streamState.value.copy(
                                    streamingText = event.accumulatedText,
                                    charsCount = event.chars
                                )
                            }
                            if (nowMs - lastDiskSaveAt >= 5000L) {
                                lastDiskSaveAt = nowMs
                                repository.saveMessageLocalOnly(baseMsg.copy(content = latestText))
                            }
                        }
                        is StreamEvent.Done -> {
                            latestText = event.text
                            val finalMsg = baseMsg.copy(
                                content = event.text,
                                status = event.status
                            )
                            repository.saveMessage(finalMsg)
                            _streamState.value = ChatStreamUiState(
                                isStreaming = false,
                                statusLabel = "",
                                lastDoneInfo = "status: ${event.status.raw} • ${event.chars} belgi"
                            )
                        }
                        is StreamEvent.Error -> {
                            if (event.partialText.isNotBlank()) {
                                latestText = event.partialText
                                repository.saveMessage(
                                    baseMsg.copy(
                                        content = event.partialText,
                                        status = MessageStatus.ERROR
                                    )
                                )
                            }
                            _streamState.value = ChatStreamUiState(
                                isStreaming = false,
                                errorMessage = event.message
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                if (latestText.isNotBlank()) {
                    val stoppedMsg = ChatMessage(
                        id = targetMessageId,
                        characterId = character.id,
                        personaId = persona?.id,
                        role = MessageRole.MODEL,
                        content = latestText,
                        status = MessageStatus.STOPPED,
                        greeting = false,
                        timestampMillis = placeholderTimestamp
                    )
                    viewModelScope.launch {
                        repository.saveMessage(stoppedMsg)
                    }
                }
                _streamState.value = ChatStreamUiState(
                    isStreaming = false,
                    lastDoneInfo = if (latestText.isNotBlank()) {
                        "status: stopped • ${latestText.length} belgi"
                    } else null
                )
                throw e
            }
        }
    }

    fun stopStreaming() {
        activeStreamJob?.cancel()
        activeStreamJob = null
    }

    fun dismissError() {
        _streamState.value = _streamState.value.copy(errorMessage = null)
    }

    fun editMessage(message: ChatMessage, newContent: String) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.saveMessage(message.copy(content = trimmed, status = MessageStatus.COMPLETED))
        }
    }

    fun deleteMessage(characterId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(characterId, messageId)
        }
    }

    fun clearChat(character: RpCharacter) {
        stopStreaming()
        viewModelScope.launch {
            repository.clearChat(character)
            _streamState.value = ChatStreamUiState()
        }
    }

    override fun onCleared() {
        super.onCleared()
        authListener?.let { listener ->
            try {
                Firebase.auth.removeAuthStateListener(listener)
            } catch (_: Exception) {
            }
        }
    }
}
