package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.NocturneConstants
import com.example.data.model.UserPersona
import com.example.data.model.countWords
import com.example.data.model.newId
import com.example.ui.components.AvatarView
import com.example.ui.components.TagPill
import com.example.ui.components.WordCountedTextField
import com.example.ui.theme.NocturneAccent
import com.example.ui.theme.NocturneBackground
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneError
import com.example.ui.theme.NocturneOnAccent
import com.example.ui.theme.NocturneSurface
import com.example.ui.theme.NocturneTextPrimary
import com.example.ui.theme.NocturneTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonaEditorScreen(
    personas: List<UserPersona>,
    activePersonaId: String?,
    onCompressPhoto: suspend (Uri, String) -> String?,
    onSavePersona: (UserPersona, Boolean) -> Unit,
    onSetActivePersona: (String) -> Unit,
    onDeletePersona: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    var editingId by remember { mutableStateOf(activePersonaId ?: personas.firstOrNull()?.id ?: newId("persona")) }
    var isCreatingNew by remember { mutableStateOf(false) }

    val editingPersona = remember(personas, editingId, isCreatingNew) {
        if (isCreatingNew) null else personas.firstOrNull { it.id == editingId }
    }

    var name by remember(editingId, isCreatingNew) { mutableStateOf(editingPersona?.name.orEmpty()) }
    var photoPath by remember(editingId, isCreatingNew) { mutableStateOf(editingPersona?.photoPath) }
    var selectedTags by remember(editingId, isCreatingNew) {
        mutableStateOf(editingPersona?.tags?.toSet() ?: emptySet())
    }
    var personality by remember(editingId, isCreatingNew) {
        mutableStateOf(editingPersona?.personality.orEmpty())
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(personas, activePersonaId) {
        if (!isCreatingNew && personas.none { it.id == editingId }) {
            val fallback = personas.firstOrNull { it.id == activePersonaId } ?: personas.firstOrNull()
            if (fallback != null) {
                editingId = fallback.id
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = onCompressPhoto(uri, editingId)
                if (savedPath != null) photoPath = savedPath
            }
        }
    }

    val isOverLimit = countWords(personality) > NocturneConstants.USER_PERSONALITY_MAX_WORDS

    fun saveCurrent(setActive: Boolean) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            errorMessage = "Profil ismini kiriting."
            return
        }
        if (isOverLimit) {
            errorMessage = "Shaxsiyat tavsifi ${NocturneConstants.USER_PERSONALITY_MAX_WORDS} so‘zdan oshmasligi kerak."
            return
        }
        errorMessage = null
        val saved = UserPersona(
            id = editingId,
            name = trimmedName,
            photoPath = photoPath,
            tags = NocturneConstants.PERSONA_TAGS.filter { it in selectedTags },
            personality = personality.trim(),
            createdAtMillis = editingPersona?.createdAtMillis ?: System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        onSavePersona(saved, setActive)
        isCreatingNew = false
        statusMessage = "Profil saqlandi."
    }

    Scaffold(
        containerColor = NocturneBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NocturneBackground,
                    titleContentColor = NocturneTextPrimary,
                    navigationIconContentColor = NocturneTextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("persona_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                },
                title = {
                    Text(
                        text = "User Persona",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    TextButton(
                        onClick = { saveCurrent(setActive = true) },
                        modifier = Modifier.testTag("save_persona_button")
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = NocturneAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Saqlash", color = NocturneAccent, fontWeight = FontWeight.SemiBold)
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
            // Multiple Profile Switcher Row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(personas, key = { it.id }) { persona ->
                    val selected = !isCreatingNew && editingId == persona.id
                    val isActive = persona.id == activePersonaId
                    FilterChip(
                        selected = selected,
                        onClick = {
                            isCreatingNew = false
                            editingId = persona.id
                            statusMessage = null
                            errorMessage = null
                        },
                        label = {
                            Text(
                                text = if (isActive) "${persona.name} • Faol" else persona.name,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = NocturneSurface,
                            labelColor = NocturneTextSecondary,
                            selectedContainerColor = NocturneAccent,
                            selectedLabelColor = NocturneOnAccent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NocturneBorder,
                            selectedBorderColor = NocturneAccent
                        )
                    )
                }
                item(key = "add_new_persona") {
                    FilterChip(
                        selected = isCreatingNew,
                        onClick = {
                            isCreatingNew = true
                            editingId = newId("persona")
                            name = ""
                            photoPath = null
                            selectedTags = emptySet()
                            personality = ""
                            statusMessage = null
                            errorMessage = null
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Yangi profil", maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = NocturneSurface,
                            labelColor = NocturneAccent,
                            selectedContainerColor = NocturneAccent,
                            selectedLabelColor = NocturneOnAccent,
                            selectedLeadingIconColor = NocturneOnAccent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isCreatingNew,
                            borderColor = NocturneBorder,
                            selectedBorderColor = NocturneAccent
                        ),
                        modifier = Modifier.testTag("new_persona_chip")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (errorMessage != null) {
                    item(key = "persona_error") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = NocturneError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                if (statusMessage != null) {
                    item(key = "persona_status") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = NocturneAccent,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Photo card
                item(key = "persona_photo") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NocturneSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NocturneBorder, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarView(
                                name = name.ifBlank { "U" },
                                photoPath = photoPath,
                                size = 68.dp
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NocturneAccent)
                                ) {
                                    Icon(
                                        Icons.Default.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Rasm tanlash")
                                }
                                if (!photoPath.isNullOrBlank()) {
                                    TextButton(
                                        onClick = { photoPath = null },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Rasmni olib tashlash", color = NocturneTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Name field
                item(key = "persona_name") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Profil ismi *",
                            style = MaterialTheme.typography.labelLarge,
                            color = NocturneTextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                errorMessage = null
                                statusMessage = null
                            },
                            placeholder = {
                                Text("Masalan: Javohir", color = NocturneTextSecondary.copy(alpha = 0.7f))
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = NocturneTextPrimary),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NocturneSurface,
                                unfocusedContainerColor = NocturneSurface,
                                focusedBorderColor = NocturneAccent,
                                unfocusedBorderColor = NocturneBorder,
                                cursorColor = NocturneAccent,
                                focusedTextColor = NocturneTextPrimary,
                                unfocusedTextColor = NocturneTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("persona_name_input")
                        )
                    }
                }

                // 9 Tags
                item(key = "persona_tags") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Teglar (${selectedTags.size} / ${NocturneConstants.PERSONA_TAGS.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = NocturneTextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NocturneConstants.PERSONA_TAGS.forEach { tag ->
                                val isSelected = tag in selectedTags
                                TagPill(
                                    label = tag,
                                    selected = isSelected,
                                    onClick = {
                                        selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                                    }
                                )
                            }
                        }
                    }
                }

                // User's Character personality (6000 words)
                item(key = "persona_personality") {
                    WordCountedTextField(
                        value = personality,
                        onValueChange = {
                            personality = it
                            statusMessage = null
                        },
                        label = "User's Character personality",
                        maxWords = NocturneConstants.USER_PERSONALITY_MAX_WORDS,
                        placeholder = "O‘z xarakteringiz, tashqi ko‘rinishingiz va suhbatdagi rolingizni yozing...",
                        minLines = 6,
                        maxLines = 16
                    )
                }

                // Actions
                item(key = "persona_actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { saveCurrent(setActive = true) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NocturneAccent,
                                contentColor = NocturneOnAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Saqlash va faollashtirish", style = MaterialTheme.typography.labelLarge)
                        }

                        if (!isCreatingNew && editingPersona != null && editingPersona.id != activePersonaId) {
                            OutlinedButton(
                                onClick = {
                                    onSetActivePersona(editingPersona.id)
                                    statusMessage = "Ushbu profil faol etib belgilandi."
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NocturneAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Faol sifatida tanlash")
                            }
                        }

                        if (!isCreatingNew && editingPersona != null && personas.size > 1) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NocturneError),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Profilni o‘chirish")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && editingPersona != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = NocturneSurface,
            titleContentColor = NocturneTextPrimary,
            textContentColor = NocturneTextSecondary,
            title = { Text("Profilni o‘chirish") },
            text = { Text("\"${editingPersona.name}\" profili o‘chiriladi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePersona(editingPersona.id)
                    }
                ) {
                    Text("O‘chirish", color = NocturneError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Bekor qilish", color = NocturneTextSecondary)
                }
            }
        )
    }
}
