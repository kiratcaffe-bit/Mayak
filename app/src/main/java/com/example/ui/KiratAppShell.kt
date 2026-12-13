package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.KiratAiService
import com.example.data.KiratRepository
import com.example.data.UserCompanionProfile
import com.example.voice.KiratVoiceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

const val ROUTE_CHAT = "chat"
const val ROUTE_VOICE = "voice"
const val ROUTE_CARE = "care"

private data class NavDestinationItem(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val NAV_ITEMS = listOf(
  NavDestinationItem(
    route = ROUTE_CHAT,
    labelRes = R.string.nav_chat,
    selectedIcon = Icons.Filled.ChatBubble,
    unselectedIcon = Icons.Outlined.ChatBubbleOutline,
    testTag = "nav_chat_tab",
  ),
  NavDestinationItem(
    route = ROUTE_VOICE,
    labelRes = R.string.nav_voice,
    selectedIcon = Icons.Filled.GraphicEq,
    unselectedIcon = Icons.Outlined.GraphicEq,
    testTag = "nav_voice_tab",
  ),
  NavDestinationItem(
    route = ROUTE_CARE,
    labelRes = R.string.nav_care,
    selectedIcon = Icons.Filled.Favorite,
    unselectedIcon = Icons.Outlined.FavoriteBorder,
    testTag = "nav_care_tab",
  ),
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth ->
    trySend(auth.currentUser)
  }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun KiratAppRoot(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    key(user.uid) {
      KiratMainShell(currentUserId = user.uid)
    }
  }
}

@Composable
fun KiratMainShell(currentUserId: String) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val voiceManager = remember(context) { KiratVoiceManager(context) }
  DisposableEffect(voiceManager) {
    onDispose {
      voiceManager.release()
    }
  }

  val viewModel: KiratViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        KiratViewModel(
          repository = KiratRepository(db),
          aiService = KiratAiService(),
          currentUserId = currentUserId,
        )
      }
    },
  )

  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
  val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
  val replyState by viewModel.replyState.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

  val currentProfile = (profileState as? DataState.Success)?.data
    ?: UserCompanionProfile(userId = currentUserId)

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination

  val navigateToRoute: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    if (useRail) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing),
      ) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          NAV_ITEMS.forEach { item ->
            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
            NavigationRailItem(
              selected = selected,
              onClick = { navigateToRoute(item.route) },
              icon = {
                Icon(
                  imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                  contentDescription = stringResource(item.labelRes),
                )
              },
              label = { Text(stringResource(item.labelRes)) },
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }

        KiratNavHost(
          navController = navController,
          currentProfile = currentProfile,
          messagesState = messagesState,
          memoriesState = memoriesState,
          replyState = replyState,
          statusBanner = statusBanner,
          voiceManager = voiceManager,
          viewModel = viewModel,
          onNavigateToRoute = navigateToRoute,
          onSignOut = {
            voiceManager.stopSpeaking()
            voiceManager.stopListening()
            signOut(credentialManager, scope)
          },
          modifier = Modifier.weight(1f),
        )
      }
    } else {
      Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            NAV_ITEMS.forEach { item ->
              val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToRoute(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = stringResource(item.labelRes),
                  )
                },
                label = { Text(stringResource(item.labelRes)) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        },
      ) { innerPadding ->
        KiratNavHost(
          navController = navController,
          currentProfile = currentProfile,
          messagesState = messagesState,
          memoriesState = memoriesState,
          replyState = replyState,
          statusBanner = statusBanner,
          voiceManager = voiceManager,
          viewModel = viewModel,
          onNavigateToRoute = navigateToRoute,
          onSignOut = {
            voiceManager.stopSpeaking()
            voiceManager.stopListening()
            signOut(credentialManager, scope)
          },
          modifier = Modifier.padding(innerPadding),
        )
      }
    }
  }
}

@Composable
private fun KiratNavHost(
  navController: androidx.navigation.NavHostController,
  currentProfile: UserCompanionProfile,
  messagesState: DataState<List<com.example.data.ChatMessage>>,
  memoriesState: DataState<List<com.example.data.MemoryItem>>,
  replyState: ReplyState,
  statusBanner: String?,
  voiceManager: KiratVoiceManager,
  viewModel: KiratViewModel,
  onNavigateToRoute: (String) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  NavHost(
    navController = navController,
    startDestination = ROUTE_CHAT,
    modifier = modifier.fillMaxSize(),
  ) {
    composable(ROUTE_CHAT) {
      ChatScreen(
        messagesState = messagesState,
        replyState = replyState,
        statusBanner = statusBanner,
        voiceManager = voiceManager,
        onSendMessage = { text -> viewModel.sendMessage(text) },
        onOpenVoiceMode = { onNavigateToRoute(ROUTE_VOICE) },
        onDismissError = { viewModel.dismissReplyError() },
        onDismissBanner = { viewModel.dismissStatusBanner() },
      )
    }

    composable(ROUTE_VOICE) {
      VoiceCallScreen(
        profile = currentProfile,
        messagesState = messagesState,
        replyState = replyState,
        voiceManager = voiceManager,
        onSendVoiceTurn = { spoken, onReplied ->
          viewModel.sendMessage(
            rawText = spoken,
            isVoiceConversation = true,
            onKiratReplied = onReplied,
          )
        },
        onToggleAutoSpeak = { enabled ->
          viewModel.updatePreferences(
            nickname = currentProfile.nickname,
            languageStyle = com.example.data.LanguageStyle.fromRaw(currentProfile.languageStyle),
            autoSpeakVoice = enabled,
          )
        },
      )
    }

    composable(ROUTE_CARE) {
      MemoriesCareScreen(
        profile = currentProfile,
        memoriesState = memoriesState,
        onIncrementWater = { viewModel.incrementWater() },
        onDecrementWater = { viewModel.decrementWater() },
        onToggleMeal = { meal -> viewModel.toggleMeal(meal) },
        onSelectMood = { mood -> viewModel.setMood(mood) },
        onTalkAboutMood = { mood ->
          onNavigateToRoute(ROUTE_CHAT)
          viewModel.sendMessage("Main abhi thoda $mood feel kar raha hoon.")
        },
        onUpdatePreferences = { nick, style, autoSpeak ->
          viewModel.updatePreferences(nick, style, autoSpeak)
        },
        onAddMemory = { title, detail, cat -> viewModel.addMemory(title, detail, cat) },
        onUpdateMemory = { id, title, detail, cat -> viewModel.updateMemory(id, title, detail, cat) },
        onDeleteMemory = { id -> viewModel.deleteMemory(id) },
        onClearChat = { viewModel.clearChat() },
        onSignOut = onSignOut,
      )
    }
  }
}
