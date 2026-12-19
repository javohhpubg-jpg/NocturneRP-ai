package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutGoogle
import com.example.ui.NocturneViewModel
import com.example.ui.screens.CharacterEditorScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NocturneDrawerContent
import com.example.ui.screens.PersonaEditorScreen
import com.example.ui.theme.NocturneBackground
import com.example.ui.theme.NocturneDrawer
import com.example.ui.theme.NocturneRPTheme
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_PERSONAS = "personas"
const val ROUTE_EDITOR_NEW = "editor/new"
const val ROUTE_EDITOR_EDIT = "editor/{characterId}"
const val ROUTE_CHAT = "chat/{characterId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge dark bars matching #121212
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(NocturneBackground.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )

        setContent {
            NocturneRPTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = NocturneBackground
                ) {
                    NocturneApp()
                }
            }
        }
    }
}

@Composable
fun NocturneApp(
    viewModel: NocturneViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val characters by viewModel.characters.collectAsStateWithLifecycle()
    val personas by viewModel.personas.collectAsStateWithLifecycle()
    val activePersona by viewModel.activePersona.collectAsStateWithLifecycle()
    val recentChats by viewModel.recentChats.collectAsStateWithLifecycle()
    val messages by viewModel.currentMessages.collectAsStateWithLifecycle()
    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()

    var isAuthLoading by remember { mutableStateOf(false) }
    var isDrawerOpen by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { viewModel.syncFromCloud() },
            onUnauthenticated = { }
        )
    }

    // Yopish uchun tezkor back handler (animatsiyasiz)
    BackHandler(enabled = isDrawerOpen) {
        isDrawerOpen = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = NocturneBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { ExitTransition.None }
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            characters = characters,
                            activePersona = activePersona,
                            onOpenDrawer = { isDrawerOpen = true },
                            onCreateCharacter = { navController.navigate(ROUTE_EDITOR_NEW) },
                            onEditCharacter = { char -> navController.navigate("editor/${char.id}") },
                            onDeleteCharacter = { char -> viewModel.deleteCharacter(char.id) },
                            onOpenChat = { char ->
                                viewModel.openChat(char)
                                navController.navigate("chat/${char.id}")
                            },
                            onOpenPersonas = { navController.navigate(ROUTE_PERSONAS) }
                        )
                    }

                    composable(ROUTE_EDITOR_NEW) {
                        CharacterEditorScreen(
                            existingCharacter = null,
                            onCompressPhoto = { uri, id -> viewModel.saveCompressedAvatar(uri, id) },
                            onSave = { character ->
                                viewModel.saveCharacter(character) {
                                    navController.popBackStack()
                                }
                            },
                            onDelete = null,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = ROUTE_EDITOR_EDIT,
                        arguments = listOf(navArgument("characterId") { type = NavType.StringType })
                    ) { entry ->
                        val charId = entry.arguments?.getString("characterId").orEmpty()
                        val existing = remember(characters, charId) {
                            characters.firstOrNull { it.id == charId }
                        }
                        CharacterEditorScreen(
                            existingCharacter = existing,
                            onCompressPhoto = { uri, id -> viewModel.saveCompressedAvatar(uri, id) },
                            onSave = { character ->
                                viewModel.saveCharacter(character) {
                                    navController.popBackStack()
                                }
                            },
                            onDelete = { id ->
                                viewModel.deleteCharacter(id) {
                                    navController.popBackStack(ROUTE_HOME, inclusive = false)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_PERSONAS) {
                        PersonaEditorScreen(
                            personas = personas,
                            activePersonaId = activePersona?.id,
                            onCompressPhoto = { uri, id -> viewModel.saveCompressedAvatar(uri, id) },
                            onSavePersona = { persona, setActive ->
                                viewModel.savePersona(persona, setActive)
                            },
                            onSetActivePersona = { id -> viewModel.setActivePersona(id) },
                            onDeletePersona = { id -> viewModel.deletePersona(id) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = ROUTE_CHAT,
                        arguments = listOf(navArgument("characterId") { type = NavType.StringType })
                    ) { entry ->
                        val charId = entry.arguments?.getString("characterId").orEmpty()
                        val character = remember(characters, charId) {
                            characters.firstOrNull { it.id == charId }
                        }
                        LaunchedEffect(charId, character?.id) {
                            if (character != null) {
                                viewModel.openChat(character)
                            }
                        }
                        if (character != null) {
                            val promptSections = remember(character, activePersona) {
                                viewModel.getPromptSections(character)
                            }
                            ChatScreen(
                                character = character,
                                messages = messages,
                                streamState = streamState,
                                promptSections = promptSections,
                                onSendMessage = { text -> viewModel.sendMessage(character, text) },
                                onStopStreaming = { viewModel.stopStreaming() },
                                onContinueLast = { viewModel.continueLastMessage(character) },
                                onRegenerateLast = { viewModel.regenerateLastMessage(character) },
                                onEditMessage = { msg, content -> viewModel.editMessage(msg, content) },
                                onDeleteMessage = { msg -> viewModel.deleteMessage(character.id, msg.id) },
                                onClearChat = { viewModel.clearChat(character) },
                                onEditCharacter = { navController.navigate("editor/${character.id}") },
                                onDismissError = { viewModel.dismissError() },
                                onBack = {
                                    viewModel.closeChat()
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Ultra-yengil 2019 uslubidagi statik yon menyu (0 drag/scrim/animation yuklama)
        if (isDrawerOpen) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight()
                        .background(NocturneDrawer)
                ) {
                    NocturneDrawerContent(
                        currentRoute = currentRoute,
                        recentChats = recentChats,
                        activePersona = activePersona,
                        authUser = authUser,
                        syncMessage = syncMessage,
                        isSyncing = isSyncing,
                        isAuthLoading = isAuthLoading,
                        onSelectCharacters = {
                            isDrawerOpen = false
                            navController.navigate(ROUTE_HOME) {
                                popUpTo(ROUTE_HOME) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onSelectPersonas = {
                            isDrawerOpen = false
                            navController.navigate(ROUTE_PERSONAS) {
                                launchSingleTop = true
                            }
                        },
                        onSelectRecentChat = { char ->
                            isDrawerOpen = false
                            viewModel.openChat(char)
                            navController.navigate("chat/${char.id}") {
                                launchSingleTop = true
                            }
                        },
                        onGoogleSignIn = {
                            isAuthLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isAuthLoading = false
                                    viewModel.syncFromCloud()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Google hisobiga muvaffaqiyatli kirildi.")
                                    }
                                },
                                onAuthError = { msg ->
                                    isAuthLoading = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onAuthCancelled = {
                                    isAuthLoading = false
                                }
                            )
                        },
                        onSignOut = {
                            signOutGoogle(
                                credentialManager = credentialManager,
                                scope = scope,
                                onComplete = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Hisobdan chiqildi (lokal rejim).")
                                    }
                                }
                            )
                        },
                        onSyncNow = { viewModel.syncFromCloud() }
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isDrawerOpen = false }
                )
            }
        }
    }
}
