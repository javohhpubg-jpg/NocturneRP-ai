package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.model.RpCharacter
import com.example.data.model.countWords
import com.example.data.model.formatTemperature
import com.example.data.model.newId
import com.example.data.model.snapTemperature
import com.example.data.model.temperatureCalibrationDescription
import com.example.ui.components.AvatarView
import com.example.ui.components.TagPill
import com.example.ui.components.WordCountedTextField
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

private enum class EditorFilter(val label: String) {
    ALL("Barchasi"),
    BASIC("Asosiy"),
    CHARACTER("Xarakter"),
    DIALOGUE("Muloqot"),
    AI("AI")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CharacterEditorScreen(
    existingCharacter: RpCharacter?,
    onCompressPhoto: suspend (Uri, String) -> String?,
    onSave: (RpCharacter) -> Unit,
    onDelete: ((String) -> Unit)?,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    val characterId = remember(existingCharacter?.id) { existingCharacter?.id ?: newId("char") }

    var name by remember(characterId) { mutableStateOf(existingCharacter?.name.orEmpty()) }
    var photoPath by remember(characterId) { mutableStateOf(existingCharacter?.photoPath) }
    var bio by remember(characterId) { mutableStateOf(existingCharacter?.bio.orEmpty()) }
    var firstGreeting by remember(characterId) { mutableStateOf(existingCharacter?.firstGreeting.orEmpty()) }
    var personality by remember(characterId) { mutableStateOf(existingCharacter?.personality.orEmpty()) }
    var scenario by remember(characterId) { mutableStateOf(existingCharacter?.scenario.orEmpty()) }
    var exampleDialogues by remember(characterId) { mutableStateOf(existingCharacter?.exampleDialogues.orEmpty()) }
    var systemPrompt by remember(characterId) { mutableStateOf(existingCharacter?.systemPrompt.orEmpty()) }
    var selectedTags by remember(characterId) { mutableStateOf(existingCharacter?.tags?.toSet() ?: emptySet()) }
    var speakingStyle by remember(characterId) { mutableStateOf(existingCharacter?.speakingStyle.orEmpty()) }
    var tone by remember(characterId) { mutableStateOf(existingCharacter?.tone.orEmpty()) }
    var temperature by remember(characterId) {
        mutableFloatStateOf(existingCharacter?.temperature ?: NocturneConstants.TEMP_DEFAULT)
    }

    var selectedFilter by remember { mutableStateOf(EditorFilter.ALL) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = onCompressPhoto(uri, characterId)
                if (savedPath != null) photoPath = savedPath
            }
        }
    }

    val isOverAnyLimit = countWords(bio) > NocturneConstants.BIO_MAX_WORDS ||
        countWords(firstGreeting) > NocturneConstants.GREETING_MAX_WORDS ||
        countWords(personality) > NocturneConstants.PERSONALITY_MAX_WORDS ||
        countWords(scenario) > NocturneConstants.SCENARIO_MAX_WORDS ||
        countWords(exampleDialogues) > NocturneConstants.EXAMPLE_DIALOGUES_MAX_WORDS ||
        countWords(systemPrompt) > NocturneConstants.SYSTEM_PROMPT_MAX_WORDS

    fun submitSave() {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            validationError = "Personaj ismini kiritish majburiy."
            selectedFilter = EditorFilter.BASIC
            return
        }
        if (isOverAnyLimit) {
            validationError = "Ba'zi maydonlarda so‘z limiti oshib ketdi. Qizil maydonlarni qisqartiring."
            return
        }
        validationError = null
        onSave(
            RpCharacter(
                id = characterId,
                name = trimmedName,
                photoPath = photoPath,
                bio = bio.trim(),
                firstGreeting = firstGreeting.trim(),
                personality = personality.trim(),
                scenario = scenario.trim(),
                exampleDialogues = exampleDialogues.trim(),
                systemPrompt = systemPrompt.trim(),
                tags = NocturneConstants.CHARACTER_TAGS.filter { it in selectedTags },
                speakingStyle = speakingStyle.trim(),
                tone = tone.trim(),
                temperature = snapTemperature(temperature),
                createdAtMillis = existingCharacter?.createdAtMillis ?: System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                },
                title = {
                    Text(
                        text = if (existingCharacter == null) "Yangi personaj" else "Personajni tahrirlash",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    TextButton(
                        onClick = { submitSave() },
                        modifier = Modifier.testTag("save_character_button")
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
            // Section Filter Row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(EditorFilter.entries) { filter ->
                    val selected = selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label, maxLines = 1, softWrap = false) },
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
                        ),
                        modifier = Modifier.testTag("editor_filter_${filter.name.lowercase()}")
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
                if (validationError != null) {
                    item(key = "validation_error") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = NocturneError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // BASIC SECTION
                if (selectedFilter == EditorFilter.ALL || selectedFilter == EditorFilter.BASIC) {
                    item(key = "photo_section") {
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
                                    name = name.ifBlank { "P" },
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
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NocturneAccent),
                                        modifier = Modifier.testTag("pick_character_photo_button")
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

                    item(key = "name_field") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Character Name *",
                                style = MaterialTheme.typography.labelLarge,
                                color = NocturneTextPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = name,
                                onValueChange = {
                                    name = it
                                    if (validationError != null) validationError = null
                                },
                                placeholder = {
                                    Text("Masalan: Aziz", color = NocturneTextSecondary.copy(alpha = 0.7f))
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
                                    .testTag("character_name_input")
                            )
                        }
                    }

                    item(key = "bio_field") {
                        WordCountedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = "Bio",
                            maxWords = NocturneConstants.BIO_MAX_WORDS,
                            placeholder = "Personaj haqida qisqa ma'lumot...",
                            minLines = 2,
                            maxLines = 4
                        )
                    }

                    item(key = "greeting_field") {
                        WordCountedTextField(
                            value = firstGreeting,
                            onValueChange = { firstGreeting = it },
                            label = "First Greeting message",
                            maxWords = NocturneConstants.GREETING_MAX_WORDS,
                            placeholder = "*Xonaga xotirjam kirib keladi.* Salom, suhbatga tayyormisiz?",
                            minLines = 3,
                            maxLines = 8
                        )
                    }

                    item(key = "tags_section") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Teglar (${selectedTags.size} / ${NocturneConstants.CHARACTER_TAGS.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = NocturneTextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NocturneConstants.CHARACTER_TAGS.forEach { tag ->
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
                }

                // CHARACTER SECTION
                if (selectedFilter == EditorFilter.ALL || selectedFilter == EditorFilter.CHARACTER) {
                    item(key = "personality_field") {
                        WordCountedTextField(
                            value = personality,
                            onValueChange = { personality = it },
                            label = "Character personality",
                            maxWords = NocturneConstants.PERSONALITY_MAX_WORDS,
                            placeholder = "Xarakter, odatlar, dunyoqarash, fe'l-atvor...",
                            minLines = 5,
                            maxLines = 14
                        )
                    }

                    item(key = "scenario_field") {
                        WordCountedTextField(
                            value = scenario,
                            onValueChange = { scenario = it },
                            label = "Scenario",
                            maxWords = NocturneConstants.SCENARIO_MAX_WORDS,
                            placeholder = "Suhbat muhiti, joyi, vaqti va boshlang‘ich vaziyat...",
                            minLines = 4,
                            maxLines = 10
                        )
                    }
                }

                // DIALOGUE SECTION
                if (selectedFilter == EditorFilter.ALL || selectedFilter == EditorFilter.DIALOGUE) {
                    item(key = "speaking_style_section") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Speaking Style",
                                style = MaterialTheme.typography.labelLarge,
                                color = NocturneTextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NocturneConstants.SPEAKING_STYLE_PRESETS.forEach { preset ->
                                    TagPill(
                                        label = preset,
                                        selected = speakingStyle == preset,
                                        onClick = { speakingStyle = preset }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = speakingStyle,
                                onValueChange = { speakingStyle = it },
                                placeholder = {
                                    Text("Yoki o‘zingiz yozing...", color = NocturneTextSecondary.copy(alpha = 0.7f))
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = NocturneTextPrimary),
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
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item(key = "tone_section") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Tone",
                                style = MaterialTheme.typography.labelLarge,
                                color = NocturneTextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NocturneConstants.TONE_PRESETS.forEach { preset ->
                                    TagPill(
                                        label = preset,
                                        selected = tone == preset,
                                        onClick = { tone = preset }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = tone,
                                onValueChange = { tone = it },
                                placeholder = {
                                    Text("Yoki o‘zingiz yozing...", color = NocturneTextSecondary.copy(alpha = 0.7f))
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = NocturneTextPrimary),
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
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item(key = "example_dialogues_field") {
                        WordCountedTextField(
                            value = exampleDialogues,
                            onValueChange = { exampleDialogues = it },
                            label = "Example dialogues",
                            maxWords = NocturneConstants.EXAMPLE_DIALOGUES_MAX_WORDS,
                            placeholder = "User: ...\nCharacter: *...* ...",
                            minLines = 4,
                            maxLines = 12
                        )
                    }
                }

                // AI SECTION
                if (selectedFilter == EditorFilter.ALL || selectedFilter == EditorFilter.AI) {
                    item(key = "system_prompt_field") {
                        WordCountedTextField(
                            value = systemPrompt,
                            onValueChange = { systemPrompt = it },
                            label = "Gemini AI uchun qat'iy ko‘rsatmalar (System Prompt)",
                            maxWords = NocturneConstants.SYSTEM_PROMPT_MAX_WORDS,
                            placeholder = "Personaj hech qachon buzmashi kerak bo‘lgan qat'iy qoidalar...",
                            minLines = 4,
                            maxLines = 12
                        )
                    }

                    item(key = "temperature_slider") {
                        val snapped = snapTemperature(temperature)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = NocturneSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NocturneBorder, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Temperature",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NocturneTextPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = NocturneSurfaceVariant,
                                        modifier = Modifier.border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            text = formatTemperature(snapped),
                                            style = NocturneCounterTextStyle,
                                            color = NocturneAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Slider(
                                    value = snapped,
                                    onValueChange = { temperature = snapTemperature(it) },
                                    valueRange = NocturneConstants.TEMP_MIN..NocturneConstants.TEMP_MAX,
                                    steps = 39, // 0.00 to 2.00 step 0.05 -> 40 intervals -> 39 steps
                                    colors = SliderDefaults.colors(
                                        thumbColor = NocturneAccent,
                                        activeTrackColor = NocturneAccent,
                                        inactiveTrackColor = NocturneSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("temperature_slider")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("0.00", style = NocturneCounterTextStyle, color = NocturneTextSecondary)
                                    Text("1.00", style = NocturneCounterTextStyle, color = NocturneTextSecondary)
                                    Text("2.00", style = NocturneCounterTextStyle, color = NocturneTextSecondary)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = temperatureCalibrationDescription(snapped),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NocturneTextSecondary
                                )
                            }
                        }
                    }
                }

                // Bottom Save / Delete actions
                item(key = "bottom_actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { submitSave() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NocturneAccent,
                                contentColor = NocturneOnAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_character_bottom_button")
                        ) {
                            Text("Saqlash", style = MaterialTheme.typography.labelLarge)
                        }
                        if (existingCharacter != null && onDelete != null) {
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
                                Text("Personajni o‘chirish")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && existingCharacter != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = NocturneSurface,
            titleContentColor = NocturneTextPrimary,
            textContentColor = NocturneTextSecondary,
            title = { Text("Personajni o‘chirish") },
            text = { Text("\"${existingCharacter.name}\" va barcha bog‘liq xabarlar o‘chiriladi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingCharacter.id)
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
