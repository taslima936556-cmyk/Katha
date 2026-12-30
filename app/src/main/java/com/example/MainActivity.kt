package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import com.example.data.FirestoreProjectRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CinemaPlayerScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VoicesLabScreen
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.KathaTheme
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted
import com.example.viewmodel.KathaViewModel
import com.example.viewmodel.MainTab
import com.example.viewmodel.ProjectsUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or AI calls.
        configureAppCheck(this, intent)

        // STEP 2: Enable full-bleed dark edge-to-edge display.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSurface.toArgb())
        )

        setContent {
            KathaTheme {
                AppNavigation()
            }
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        key(user.uid) {
            AuthenticatedKathaApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Creator",
                userPhotoUrl = user.photoUrl?.toString()
            )
        }
    }
}

@Composable
private fun AuthenticatedKathaApp(
    currentUserId: String,
    userDisplayName: String,
    userPhotoUrl: String?
) {
    val viewModel: KathaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repository = FirestoreProjectRepository(db)
                KathaViewModel(
                    appContext = app.applicationContext,
                    projectRepository = repository,
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userPhotoUrl = userPhotoUrl
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val isPlayerOpen by viewModel.isPlayerOpen.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    LaunchedEffect(syncError) {
        val msg = syncError
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncError()
        }
    }

    val handleSignOut: () -> Unit = {
        viewModel.stopAllAudio()
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    if (!isPlayerOpen && activeTab != MainTab.STUDIO) {
        BackHandler { viewModel.selectTab(MainTab.STUDIO) }
    }

    AnimatedContent(
        targetState = isPlayerOpen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "playerOverlay"
    ) { playerVisible ->
        if (playerVisible && playerState.project != null) {
            CinemaPlayerScreen(
                playerState = playerState,
                exportState = exportState,
                onBack = viewModel::closePlayer,
                onTogglePlay = viewModel::togglePlayPause,
                onPrevScene = viewModel::prevScene,
                onNextScene = viewModel::nextScene,
                onJumpToScene = viewModel::jumpToScene,
                onMusicVolumeChange = viewModel::setMusicVolume,
                onSfxVolumeChange = viewModel::setSfxVolume,
                onVoiceVolumeChange = viewModel::setVoiceVolume,
                onMoodChange = viewModel::updateProjectMusicMood,
                onUpdateScene = viewModel::updateScene,
                onExportMp4 = viewModel::exportCurrentProject
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight)
            ) {
                val useRail = maxWidth >= 600.dp

                if (useRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        NavigationRail(
                            containerColor = ObsidianSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            NavItemSpec.entries.forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ObsidianNight,
                                        selectedTextColor = CinemaAmber,
                                        indicatorColor = CinemaAmber,
                                        unselectedIconColor = SlateMuted,
                                        unselectedTextColor = SlateMuted
                                    ),
                                    modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            TabContent(
                                activeTab = activeTab,
                                viewModel = viewModel,
                                draft = draft,
                                generationState = generationState,
                                projectsState = projectsState,
                                userDisplayName = userDisplayName,
                                onSignOut = handleSignOut
                            )
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = ObsidianNight,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar(
                                containerColor = ObsidianSurface,
                                tonalElevation = 0.dp
                            ) {
                                NavItemSpec.entries.forEach { item ->
                                    val selected = activeTab == item.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(item.labelRes),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ObsidianNight,
                                            selectedTextColor = CinemaAmber,
                                            indicatorColor = CinemaAmber,
                                            unselectedIconColor = SlateMuted,
                                            unselectedTextColor = SlateMuted
                                        ),
                                        modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            TabContent(
                                activeTab = activeTab,
                                viewModel = viewModel,
                                draft = draft,
                                generationState = generationState,
                                projectsState = projectsState,
                                userDisplayName = userDisplayName,
                                onSignOut = handleSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    activeTab: MainTab,
    viewModel: KathaViewModel,
    draft: com.example.viewmodel.StudioDraftState,
    generationState: com.example.viewmodel.GenerationUiState,
    projectsState: ProjectsUiState,
    userDisplayName: String,
    onSignOut: () -> Unit
) {
    AnimatedContent(
        targetState = activeTab,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "tabSwitch"
    ) { tab ->
        when (tab) {
            MainTab.STUDIO -> StudioScreen(
                draft = draft,
                generationState = generationState,
                onTitleChange = viewModel::updateDraftTitle,
                onScriptChange = viewModel::updateDraftScript,
                onStageSelect = viewModel::updateDraftStage,
                onMoodSelect = viewModel::updateDraftMood,
                onLanguageSelect = viewModel::updateDraftLanguage,
                onApplyTemplate = viewModel::applyQuickTemplate,
                onGenerateClick = viewModel::generate3DVideo,
                onDismissError = viewModel::clearGenerationError
            )
            MainTab.PROJECTS -> ProjectsScreen(
                projectsState = projectsState,
                userDisplayName = userDisplayName,
                onOpenProject = { project -> viewModel.openProjectPlayer(project, autoPlay = true) },
                onDeleteProject = viewModel::deleteProject,
                onSignOut = onSignOut
            )
            MainTab.VOICES -> VoicesLabScreen(
                onPreviewEmotion = viewModel::previewEmotionVoice,
                onPreviewMusic = viewModel::previewMusicMood,
                onPreviewSfx = viewModel::previewSfx,
                onStopAll = viewModel::stopAllAudio
            )
        }
    }
}

private enum class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    STUDIO(MainTab.STUDIO, R.string.nav_studio, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROJECTS(MainTab.PROJECTS, R.string.nav_projects, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    VOICES(MainTab.VOICES, R.string.nav_voices, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq)
}
