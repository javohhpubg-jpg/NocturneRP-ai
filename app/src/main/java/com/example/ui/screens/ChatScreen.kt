package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ai.PromptSection
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.data.model.NocturneConstants
import com.example.data.model.RpCharacter
import com.example.data.model.formatTemperature
import com.example.data.util.formatRoleplayText
import com.example.ui.ChatStreamUiState
import com.example.ui.components.AvatarView
import com.example.ui.theme.NocturneAccent
import com.example.ui.theme.NocturneBackground
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCounterTextStyle
import com.example.ui.theme.NocturneError
import com.example.ui.theme.NocturneOnAccent
import com.example.ui.theme.NocturneSurface
import com.example.ui.theme.NocturneSurfaceVariant
import com.example.ui.theme.NocturneTextPrimary
import com.example.ui.theme.NocturneTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    character: RpCharacter,
    messages: List<ChatMessage>,
    streamState: ChatStreamUiState,
    promptSections: List<PromptSection>,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onContinueLast: () -> Unit,
    onRegenerateLast: () -> Unit,
    onEditMessage: (ChatMessage, String) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onClearChat: () -> Unit,
    onEditCharacter: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showInstructionsSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingDraft by remember { mutableStateOf("") }

    val lastModelMessageIndex = remember(messages) {
        messages.indexOfLast { it.role == MessageRole.MODEL }
    }

    LaunchedEffect(messages.size, streamState.charsCount, streamState.isStreaming) {
        val totalItems = messages.size + (if (streamState.isStreaming && messages.none { it.id == streamState.streamingMessageId }) 1 else 0)
        if (totalItems > 0) {
            // Animatsiyasiz tezkor skroll — past RAM li telefonlarda qotish bo'lmaydi
            listState.scrollToItem(totalItems - 1)
        }
    }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Nocturne RP", text))
        scope.launch {
            snackbarHostState.showSnackbar("Matn nusxalandi")
        }
    }

    Scaffold(
        containerColor = NocturneBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NocturneBackground,
                    titleContentColor = NocturneTextPrimary,
                    navigationIconContentColor = NocturneTextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(
                            name = character.name,
                            photoPath = character.photoPath,
                            size = 36.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = character.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = NocturneTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${NocturneConstants.MODEL_NAME} • T: ${formatTemperature(character.temperature)}",
                                style = NocturneCounterTextStyle,
                                color = NocturneTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showInstructionsSheet = true },
                        modifier = Modifier.testTag("instructions_button")
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            tint = NocturneAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Ko‘rsatmalar",
                            style = MaterialTheme.typography.labelMedium,
                            color = NocturneAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Ko‘proq amallar",
                                tint = NocturneTextSecondary
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = NocturneSurfaceVariant
                        ) {
                            DropdownMenuItem(
                                text = { Text("Personajni tahrirlash", color = NocturneTextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = NocturneAccent)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onEditCharacter()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Suhbatni tozalash", color = NocturneTextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = NocturneTextSecondary)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showClearConfirm = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Static streaming status bar (no spinner/AnimatedVisibility overhead)
            if (streamState.isStreaming) {
                Surface(
                    color = NocturneSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 0.5.dp, color = NocturneBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = streamState.statusLabel.ifBlank { "Javob yozilmoqda..." },
                            style = MaterialTheme.typography.labelMedium,
                            color = NocturneAccent
                        )
                        Text(
                            text = "${streamState.charsCount} belgi",
                            style = NocturneCounterTextStyle,
                            color = NocturneTextSecondary
                        )
                    }
                }
            }

            // Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(
                    items = messages,
                    key = { _, m -> m.id },
                    contentType = { _, m -> m.role.raw }
                ) { index, message ->
                    val isLastModel = index == lastModelMessageIndex && !streamState.isStreaming
                    val isCurrentlyStreamingThis =
                        streamState.isStreaming && message.id == streamState.streamingMessageId
                    val displayedContent = if (isCurrentlyStreamingThis && streamState.streamingText.isNotEmpty()) {
                        streamState.streamingText
                    } else {
                        message.content
                    }
                    MessageBubbleItem(
                        character = character,
                        message = message.copy(content = displayedContent),
                        isLastModel = isLastModel,
                        isStreamingThis = isCurrentlyStreamingThis,
                        doneInfo = if (isLastModel) streamState.lastDoneInfo else null,
                        onCopy = { copyToClipboard(displayedContent) },
                        onEdit = {
                            editingMessage = message
                            editingDraft = message.content
                        },
                        onDelete = { onDeleteMessage(message) },
                        onContinue = onContinueLast,
                        onRegenerate = onRegenerateLast
                    )
                }

                // Static streaming placeholder before first chunk arrives
                if (streamState.isStreaming && messages.none { it.id == streamState.streamingMessageId }) {
                    item(key = "streaming_placeholder", contentType = "streaming") {
                        val formattedStreaming = remember(streamState.streamingText) {
                            formatRoleplayText(
                                text = streamState.streamingText,
                                baseColor = NocturneTextPrimary,
                                actionColor = NocturneTextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            AvatarView(
                                name = character.name,
                                photoPath = character.photoPath,
                                size = 32.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NocturneSurface,
                                modifier = Modifier
                                    .widthIn(max = 540.dp)
                                    .border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
                            ) {
                                if (streamState.streamingText.isBlank()) {
                                    Text(
                                        text = streamState.statusLabel.ifBlank { "Javob tayyorlanmoqda..." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NocturneTextSecondary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                } else {
                                    Text(
                                        text = formattedStreaming,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Static Error Banner (no AnimatedVisibility overhead)
            if (streamState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NocturneSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, NocturneAccent, RoundedCornerShape(8.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = streamState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = NocturneTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Yopish",
                                tint = NocturneAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Composer Bar (flat monochrome white/gray-dark)
            Surface(
                color = NocturneSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .border(1.dp, NocturneBorder, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Xabar yozing...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = NocturneTextSecondary
                            )
                        },
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = NocturneTextPrimary),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = NocturneAccent,
                            focusedTextColor = NocturneTextPrimary,
                            unfocusedTextColor = NocturneTextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )
                    Spacer(Modifier.width(4.dp))
                    if (streamState.isStreaming) {
                        IconButton(
                            onClick = onStopStreaming,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .testTag("stop_streaming_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NocturneAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "To‘xtatish",
                                    tint = NocturneOnAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        val canSend = inputText.isNotBlank()
                        IconButton(
                            onClick = {
                                if (canSend) {
                                    val msg = inputText
                                    inputText = ""
                                    onSendMessage(msg)
                                }
                            },
                            enabled = canSend,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .testTag("send_message_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (canSend) NocturneAccent else NocturneSurfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Yuborish",
                                    tint = if (canSend) NocturneOnAccent else NocturneTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Instructions Dialog ("Ko‘rsatmalar") — zero-animation lightweight dialog
    if (showInstructionsSheet) {
        Dialog(
            onDismissRequest = { showInstructionsSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .widthIn(max = 640.dp)
                    .background(NocturneSurface, RoundedCornerShape(8.dp))
                    .border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Faol ko‘rsatmalar",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = NocturneTextPrimary
                        )
                        TextButton(
                            onClick = { showInstructionsSheet = false },
                            modifier = Modifier.testTag("close_instructions_button")
                        ) {
                            Text("Yopish", color = NocturneAccent)
                        }
                    }
                    Text(
                        text = "Model: ${NocturneConstants.MODEL_NAME} • Thinking: minimal • Temperature: ${formatTemperature(character.temperature)}",
                        style = NocturneCounterTextStyle,
                        color = NocturneTextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(400.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        itemsIndexed(promptSections, key = { i, s -> "${i}_${s.title}" }) { _, section ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(NocturneBackground, RoundedCornerShape(6.dp))
                                    .border(1.dp, NocturneBorder, RoundedCornerShape(6.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = section.title,
                                    style = NocturneCounterTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                    color = NocturneAccent
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = section.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NocturneTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Message Dialog
    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = NocturneSurface,
            titleContentColor = NocturneTextPrimary,
            title = { Text("Xabarni tahrirlash") },
            text = {
                OutlinedTextField(
                    value = editingDraft,
                    onValueChange = { editingDraft = it },
                    minLines = 3,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = NocturneTextPrimary),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = NocturneBackground,
                        unfocusedContainerColor = NocturneBackground,
                        focusedBorderColor = NocturneAccent,
                        unfocusedBorderColor = NocturneBorder,
                        cursorColor = NocturneAccent,
                        focusedTextColor = NocturneTextPrimary,
                        unfocusedTextColor = NocturneTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditMessage(msg, editingDraft)
                        editingMessage = null
                    }
                ) {
                    Text("Saqlash", color = NocturneAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Bekor qilish", color = NocturneTextSecondary)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = NocturneSurface,
            titleContentColor = NocturneTextPrimary,
            textContentColor = NocturneTextSecondary,
            title = { Text("Suhbatni tozalash") },
            text = { Text("Barcha xabarlar o‘chiriladi va birinchi salomlashish qayta tiklanadi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearChat()
                    }
                ) {
                    Text("Tozalash", color = NocturneError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Bekor qilish", color = NocturneTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun MessageBubbleItem(
    character: RpCharacter,
    message: ChatMessage,
    isLastModel: Boolean,
    isStreamingThis: Boolean,
    doneInfo: String?,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onContinue: () -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = message.role == MessageRole.USER
    val formattedText = remember(message.content) {
        formatRoleplayText(
            text = message.content,
            baseColor = NocturneTextPrimary,
            actionColor = NocturneTextSecondary
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isUser) {
                AvatarView(
                    name = character.name,
                    photoPath = character.photoPath,
                    size = 32.dp
                )
                Spacer(Modifier.width(10.dp))
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isUser) NocturneSurfaceVariant else NocturneSurface,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .border(
                        width = 1.dp,
                        color = NocturneBorder,
                        shape = RoundedCornerShape(8.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (!isUser) {
                        Text(
                            text = character.name,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = NocturneAccent
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = formattedText,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        // Action row (Copy, Edit, Delete, and on last AI message: Continue & Regenerate)
        if (!isStreamingThis) {
            Row(
                modifier = Modifier.padding(
                    start = if (isUser) 0.dp else 40.dp,
                    top = 2.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Nusxa olish",
                        tint = NocturneTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Tahrirlash",
                        tint = NocturneTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "O‘chirish",
                        tint = NocturneTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (isLastModel) {
                    TextButton(
                        onClick = onContinue,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("continue_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = NocturneAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "Davom ettirish",
                            style = MaterialTheme.typography.labelSmall,
                            color = NocturneAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (!message.greeting) {
                        TextButton(
                            onClick = onRegenerate,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("regenerate_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = NocturneAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "Qayta",
                                style = MaterialTheme.typography.labelSmall,
                                color = NocturneAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            if (doneInfo != null) {
                Text(
                    text = doneInfo,
                    style = NocturneCounterTextStyle,
                    color = NocturneTextSecondary.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 48.dp)
                )
            }
        }
    }
}
