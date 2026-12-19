package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.ActiveAuthUser
import com.example.data.model.RecentChatPreview
import com.example.data.model.RpCharacter
import com.example.data.model.UserPersona
import com.example.data.model.formatTemperature
import com.example.ui.components.AvatarView
import com.example.ui.theme.NocturneAccent
import com.example.ui.theme.NocturneBackground
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCounterTextStyle
import com.example.ui.theme.NocturneDrawer
import com.example.ui.theme.NocturneError
import com.example.ui.theme.NocturneOnAccent
import com.example.ui.theme.NocturneSuccess
import com.example.ui.theme.NocturneSurface
import com.example.ui.theme.NocturneSurfaceVariant
import com.example.ui.theme.NocturneTextPrimary
import com.example.ui.theme.NocturneTextSecondary

@Composable
fun NocturneDrawerContent(
    currentRoute: String,
    recentChats: List<RecentChatPreview>,
    activePersona: UserPersona?,
    authUser: ActiveAuthUser?,
    syncMessage: String,
    isSyncing: Boolean,
    isAuthLoading: Boolean,
    onSelectCharacters: () -> Unit,
    onSelectPersonas: () -> Unit,
    onSelectRecentChat: (RpCharacter) -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NocturneDrawer)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        // Drawer Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(NocturneSurfaceVariant, RoundedCornerShape(6.dp))
                    .border(1.dp, NocturneBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "N",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = NocturneAccent
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Nocturne RP",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = NocturneTextPrimary
                )
                Text(
                    text = "Minimalist AI Roleplay",
                    style = MaterialTheme.typography.bodySmall,
                    color = NocturneTextSecondary
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Primary navigation items (lightweight flat rows)
        DrawerMenuRow(
            label = "Personajlar",
            subtitle = null,
            selected = currentRoute == "home",
            icon = Icons.Default.Group,
            onClick = onSelectCharacters,
            testTag = "drawer_characters_item"
        )

        Spacer(Modifier.height(4.dp))

        DrawerMenuRow(
            label = "User profili",
            subtitle = activePersona?.name,
            selected = currentRoute == "personas",
            icon = Icons.Default.Person,
            onClick = onSelectPersonas,
            testTag = "drawer_persona_item"
        )

        Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = NocturneBorder)
            Spacer(Modifier.height(14.dp))

            // Recent Chats section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint = NocturneTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "So‘nggi suhbatlar",
                    style = MaterialTheme.typography.labelLarge,
                    color = NocturneTextSecondary
                )
            }

            Spacer(Modifier.height(6.dp))

            if (recentChats.isEmpty()) {
                Text(
                    text = "Hozircha suhbatlar yo‘q",
                    style = MaterialTheme.typography.bodySmall,
                    color = NocturneTextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(recentChats, key = { it.character.id }, contentType = { "recent_chat" }) { preview ->
                        Surface(
                            onClick = { onSelectRecentChat(preview.character) },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarView(
                                    name = preview.character.name,
                                    photoPath = preview.character.photoPath,
                                    size = 34.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preview.character.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = NocturneTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val snippet = preview.lastMessage?.content
                                        ?.replace(Regex("\\s+"), " ")
                                        ?.trim()
                                        .orEmpty()
                                    if (snippet.isNotEmpty()) {
                                        Text(
                                            text = snippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NocturneTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (recentChats.isEmpty()) {
                Spacer(Modifier.weight(1f))
            }

            HorizontalDivider(color = NocturneBorder)
            Spacer(Modifier.height(10.dp))

            // Account / Google Sign-In Card
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = NocturneSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
            ) {
                if (authUser == null) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = NocturneTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Lokal rejim",
                                style = MaterialTheme.typography.bodySmall,
                                color = NocturneTextSecondary
                            )
                        }
                        Button(
                            onClick = onGoogleSignIn,
                            enabled = !isAuthLoading,
                            shape = RoundedCornerShape(6.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NocturneAccent,
                                contentColor = NocturneOnAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_sign_in_button")
                        ) {
                            if (isAuthLoading) {
                                Text("Kirilmoqda...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Google bilan kirish")
                            }
                        }
                    }
                } else {
                    val context = LocalContext.current
                    val photoRequest = remember(authUser.photoUrl) {
                        authUser.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            ImageRequest.Builder(context)
                                .data(url)
                                .crossfade(false)
                                .build()
                        }
                    }
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (photoRequest != null) {
                                AsyncImage(
                                    model = photoRequest,
                                    contentDescription = authUser.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                AvatarView(name = authUser.displayName, photoPath = null, size = 36.dp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = authUser.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = NocturneTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (authUser.email.isNotBlank()) {
                                    Text(
                                        text = authUser.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NocturneTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isSyncing) Icons.Default.Sync else Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = NocturneSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = syncMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NocturneTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = onSyncNow, enabled = !isSyncing) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sinxronlash",
                                    tint = NocturneAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = onSignOut) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Chiqish",
                                    tint = NocturneTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun DrawerMenuRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor = if (selected) NocturneAccent else Color.Transparent
    val fgColor = if (selected) NocturneOnAccent else NocturneTextPrimary
    val iconColor = if (selected) NocturneOnAccent else NocturneTextSecondary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) NocturneOnAccent.copy(alpha = 0.75f) else NocturneTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    characters: List<RpCharacter>,
    activePersona: UserPersona?,
    onOpenDrawer: () -> Unit,
    onCreateCharacter: () -> Unit,
    onEditCharacter: (RpCharacter) -> Unit,
    onDeleteCharacter: (RpCharacter) -> Unit,
    onOpenChat: (RpCharacter) -> Unit,
    onOpenPersonas: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var characterToDelete by remember { mutableStateOf<RpCharacter?>(null) }

    val filteredCharacters = remember(characters, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) characters
        else characters.filter {
            it.name.lowercase().contains(q) ||
                it.bio.lowercase().contains(q) ||
                it.tags.any { tag -> tag.lowercase().contains(q) }
        }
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
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("open_drawer_button")
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Menyuni ochish")
                    }
                },
                title = {
                    Text(
                        text = "Nocturne RP",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Surface(
                        onClick = onOpenPersonas,
                        shape = RoundedCornerShape(6.dp),
                        color = NocturneSurface,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .border(1.dp, NocturneBorder, RoundedCornerShape(6.dp))
                            .testTag("header_persona_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarView(
                                name = activePersona?.name ?: "User",
                                photoPath = activePersona?.photoPath,
                                size = 24.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = activePersona?.name?.take(12) ?: "User",
                                style = MaterialTheme.typography.labelMedium,
                                color = NocturneTextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Button(
                onClick = onCreateCharacter,
                shape = RoundedCornerShape(6.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NocturneAccent,
                    contentColor = NocturneOnAccent
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("new_character_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Yangi personaj")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 100.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Active User Persona Card
                item(key = "user_persona_card") {
                    Surface(
                        onClick = onOpenPersonas,
                        shape = RoundedCornerShape(8.dp),
                        color = NocturneSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
                            .testTag("user_persona_section_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarView(
                                name = activePersona?.name ?: "Foydalanuvchi",
                                photoPath = activePersona?.photoPath,
                                size = 48.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Faol User Persona",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NocturneAccent
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = activePersona?.name ?: "Foydalanuvchi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NocturneTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (activePersona != null && activePersona.tags.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = activePersona.tags.take(4).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NocturneTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "Boshqarish",
                                style = MaterialTheme.typography.labelLarge,
                                color = NocturneAccent,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }

                // Search Bar
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Personajlarni qidirish...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NocturneTextSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = NocturneTextSecondary
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Qidiruvni tozalash",
                                        tint = NocturneTextSecondary
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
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
                            .testTag("search_characters_input")
                    )
                }

                // Section header
                item(key = "chars_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Personajlar",
                            style = MaterialTheme.typography.titleSmall,
                            color = NocturneTextSecondary
                        )
                        Text(
                            text = "${filteredCharacters.size} ta",
                            style = NocturneCounterTextStyle,
                            color = NocturneTextSecondary
                        )
                    }
                }

                if (filteredCharacters.isEmpty()) {
                    item(key = "empty_state") {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NocturneSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(NocturneSurfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = NocturneAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) "Personajlar hali qo‘shilmagan"
                                    else "Hech narsa topilmadi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NocturneTextPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (searchQuery.isBlank())
                                        "Yangi roleplay personaj yarating va AI bilan suhbatni boshlang."
                                    else "Qidiruv so‘zini o‘zgartirib ko‘ring.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NocturneTextSecondary
                                )
                                if (searchQuery.isBlank()) {
                                    Spacer(Modifier.height(18.dp))
                                    Button(
                                        onClick = onCreateCharacter,
                                        shape = RoundedCornerShape(6.dp),
                                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NocturneAccent,
                                            contentColor = NocturneOnAccent
                                        )
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Yangi personaj")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredCharacters,
                        key = { it.id },
                        contentType = { "character_card" }
                    ) { character ->
                        CharacterCard(
                            character = character,
                            onClick = { onOpenChat(character) },
                            onEdit = { onEditCharacter(character) },
                            onDelete = { characterToDelete = character }
                        )
                    }
                }
            }
        }
    }

    characterToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { characterToDelete = null },
            containerColor = NocturneSurface,
            titleContentColor = NocturneTextPrimary,
            textContentColor = NocturneTextSecondary,
            title = { Text("Personajni o‘chirish") },
            text = { Text("\"${target.name}\" personaji va uning barcha suhbatlari o‘chiriladi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        characterToDelete = null
                        onDeleteCharacter(target)
                    }
                ) {
                    Text("O‘chirish", color = NocturneError)
                }
            },
            dismissButton = {
                TextButton(onClick = { characterToDelete = null }) {
                    Text("Bekor qilish", color = NocturneTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CharacterCard(
    character: RpCharacter,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = NocturneSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NocturneBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("character_card_${character.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                AvatarView(
                    name = character.name,
                    photoPath = character.photoPath,
                    size = 52.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = character.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = NocturneTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(NocturneSurfaceVariant)
                                .border(1.dp, NocturneBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "T ${formatTemperature(character.temperature)}",
                                style = NocturneCounterTextStyle,
                                color = NocturneAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (character.bio.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = character.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = NocturneTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (character.speakingStyle.isNotBlank() || character.tone.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = listOf(character.speakingStyle, character.tone)
                                .filter { it.isNotBlank() }
                                .joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = NocturneTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Ko‘proq amallar",
                            tint = NocturneTextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = NocturneSurfaceVariant
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tahrirlash", color = NocturneTextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = NocturneAccent)
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("O‘chirish", color = NocturneError) },
                            leadingIcon = {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = NocturneError)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (character.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                val tagsLine = remember(character.tags) {
                    val base = character.tags.take(5).joinToString(" · ")
                    if (character.tags.size > 5) "$base · +${character.tags.size - 5}" else base
                }
                Text(
                    text = tagsLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = NocturneTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
