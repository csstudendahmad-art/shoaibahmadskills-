package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ApiKeyBottomSheet
import com.example.ui.screens.AiLabHubScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DeepResearchScreen
import com.example.ui.screens.FilterLabScreen
import com.example.ui.screens.ImageGenerationScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LiveTranslateScreen
import com.example.ui.screens.PrismArcadeGameScreen
import com.example.ui.screens.TranscribeScreen
import com.example.ui.screens.VideoHubScreen
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldVerified
import com.example.viewmodel.AiLabViewModel
import com.example.viewmodel.StudioEvent
import com.example.viewmodel.StudioViewModel

const val ROUTE_CREATE = "create"
const val ROUTE_FILTERS = "filter_lab"
const val ROUTE_VIDEO = "video_hub"
const val ROUTE_AI_LAB = "ai_lab"
const val ROUTE_LIBRARY = "library"

const val ROUTE_CHAT = "ai_lab_chat"
const val ROUTE_LIVE_TRANSLATE = "ai_lab_live_translate"
const val ROUTE_TRANSCRIBE = "ai_lab_transcribe"
const val ROUTE_RESEARCH = "ai_lab_research"
const val ROUTE_GAME = "ai_lab_game"

private data class StudioDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val STUDIO_DESTINATIONS = listOf(
    StudioDestination(
        route = ROUTE_CREATE,
        labelRes = R.string.nav_create,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_create"
    ),
    StudioDestination(
        route = ROUTE_FILTERS,
        labelRes = R.string.nav_filters,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_filters"
    ),
    StudioDestination(
        route = ROUTE_VIDEO,
        labelRes = R.string.nav_video,
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_tab_video"
    ),
    StudioDestination(
        route = ROUTE_AI_LAB,
        labelRes = R.string.nav_ai_lab,
        selectedIcon = Icons.Filled.Hub,
        unselectedIcon = Icons.Outlined.Hub,
        testTag = "nav_tab_ai_lab"
    ),
    StudioDestination(
        route = ROUTE_LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.Collections,
        unselectedIcon = Icons.Outlined.Collections,
        testTag = "nav_tab_library"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioApp(
    viewModel: StudioViewModel = viewModel(),
    aiLabViewModel: AiLabViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val isKeyVerified by viewModel.isKeyVerified.collectAsStateWithLifecycle()
    val selectedImageModel by viewModel.selectedImageModel.collectAsStateWithLifecycle()
    val showApiKeySheet by viewModel.showApiKeySheet.collectAsStateWithLifecycle()
    val keyVerificationState by viewModel.keyVerificationState.collectAsStateWithLifecycle()

    val filterSourceBitmap by viewModel.filterSourceBitmap.collectAsStateWithLifecycle()
    val filterSourceLabel by viewModel.filterSourceLabel.collectAsStateWithLifecycle()
    val activeFilterConfig by viewModel.activeFilterConfig.collectAsStateWithLifecycle()
    val selectedPresetId by viewModel.selectedPresetId.collectAsStateWithLifecycle()
    val allPresets by viewModel.allFilterPresets.collectAsStateWithLifecycle()
    val isFilterBusy by viewModel.isFilterBusy.collectAsStateWithLifecycle()

    val selectedVideo by viewModel.selectedVideo.collectAsStateWithLifecycle()
    val videoMode by viewModel.videoMode.collectAsStateWithLifecycle()
    val videoQuestion by viewModel.videoQuestion.collectAsStateWithLifecycle()
    val videoAnalysisState by viewModel.videoAnalysisState.collectAsStateWithLifecycle()
    val followUpAnswer by viewModel.followUpAnswer.collectAsStateWithLifecycle()
    val isFollowUpLoading by viewModel.isFollowUpLoading.collectAsStateWithLifecycle()

    val savedCreations by viewModel.savedCreations.collectAsStateWithLifecycle()
    val videoInsights by viewModel.videoInsights.collectAsStateWithLifecycle()
    val generatedVideos by viewModel.generatedVideos.collectAsStateWithLifecycle()
    val researchReports by viewModel.researchReports.collectAsStateWithLifecycle()

    // AI Lab states
    val chatMessages by aiLabViewModel.chatMessages.collectAsStateWithLifecycle()
    val selectedChatModel by aiLabViewModel.selectedChatModel.collectAsStateWithLifecycle()
    val selectedRole by aiLabViewModel.selectedRole.collectAsStateWithLifecycle()
    val systemInstruction by aiLabViewModel.systemInstruction.collectAsStateWithLifecycle()
    val isChatSending by aiLabViewModel.isChatSending.collectAsStateWithLifecycle()
    val chatError by aiLabViewModel.chatError.collectAsStateWithLifecycle()

    val liveStatus by aiLabViewModel.liveStatus.collectAsStateWithLifecycle()
    val targetLanguage by aiLabViewModel.targetLanguage.collectAsStateWithLifecycle()
    val selectedVoice by aiLabViewModel.selectedVoice.collectAsStateWithLifecycle()
    val echoTarget by aiLabViewModel.echoTargetLanguage.collectAsStateWithLifecycle()
    val micLevel by aiLabViewModel.micLevel.collectAsStateWithLifecycle()
    val liveTranscripts by aiLabViewModel.liveTranscripts.collectAsStateWithLifecycle()

    val audioState by aiLabViewModel.audioState.collectAsStateWithLifecycle()
    val recordingSeconds by aiLabViewModel.recordingSeconds.collectAsStateWithLifecycle()
    val researchState by aiLabViewModel.researchState.collectAsStateWithLifecycle()
    val gameHighScore by aiLabViewModel.gameHighScore.collectAsStateWithLifecycle()

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is StudioEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is StudioEvent.ShareImageUri -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share artwork"))
                    }
                }
                is StudioEvent.ShareVideoUri -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share video"))
                    }
                }
                StudioEvent.NavigateToFilterLab -> navigateToTab(ROUTE_FILTERS)
                StudioEvent.NavigateToCreate -> navigateToTab(ROUTE_CREATE)
            }
        }
    }

    LaunchedEffect(Unit) {
        aiLabViewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val hasApiKey = apiKey.isNotBlank()

    LaunchedEffect(currentRoute) {
        if (currentRoute != ROUTE_LIVE_TRANSLATE) {
            aiLabViewModel.stopLiveTranslation()
        }
    }

    val isGameScreen = currentRoute == ROUTE_GAME
    val subScreenTitle = when (currentRoute) {
        ROUTE_CHAT -> "Gemini Chatbot"
        ROUTE_LIVE_TRANSLATE -> "Live Translation"
        ROUTE_TRANSCRIBE -> "Audio Transcription"
        ROUTE_RESEARCH -> "Deep Research"
        else -> null
    }
    val isAiLabRoute = currentRoute == ROUTE_AI_LAB || subScreenTitle != null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isGameScreen) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            if (subScreenTitle != null) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("top_bar_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to AI Lab"
                                    )
                                }
                            }
                        },
                        title = {
                            if (subScreenTitle != null) {
                                Text(
                                    text = subScreenTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_studio_mark_1797341818991),
                                        contentDescription = "Lumen Studio logo",
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            }
                        },
                        actions = {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (hasApiKey) EmeraldVerified.copy(alpha = 0.6f)
                                    else AmberWarning.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .clickable { viewModel.openApiKeySheet() }
                                    .testTag("top_bar_api_key_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (hasApiKey) EmeraldVerified else AmberWarning)
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = "Manage Gemini API key",
                                        modifier = Modifier.size(15.dp),
                                        tint = if (hasApiKey) EmeraldVerified else AmberWarning
                                    )
                                    Text(
                                        text = if (hasApiKey) {
                                            stringResource(R.string.api_key_active)
                                        } else {
                                            stringResource(R.string.api_key_missing)
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!isGameScreen && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        STUDIO_DESTINATIONS.forEach { dest ->
                            val selected = if (dest.route == ROUTE_AI_LAB) {
                                isAiLabRoute
                            } else {
                                currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!isGameScreen && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.15f))
                        STUDIO_DESTINATIONS.forEach { dest ->
                            val selected = if (dest.route == ROUTE_AI_LAB) {
                                isAiLabRoute
                            } else {
                                currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CREATE,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_CREATE) {
                        ImageGenerationScreen(
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onOpenInFilterLab = viewModel::openBitmapInFilterLab,
                            onShowMessage = viewModel::showMessage,
                            onShareUri = { uri ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share artwork")
                                    )
                                }
                            }
                        )
                    }

                    composable(ROUTE_FILTERS) {
                        FilterLabScreen(
                            sourceBitmap = filterSourceBitmap,
                            sourceLabel = filterSourceLabel,
                            activeConfig = activeFilterConfig,
                            selectedPresetId = selectedPresetId,
                            presets = allPresets,
                            isBusy = isFilterBusy,
                            onPickPhotoUri = viewModel::loadFilterImageFromUri,
                            onApplyPreset = viewModel::applyFilterPreset,
                            onUpdateConfig = viewModel::updateFilterConfig,
                            onResetFilter = viewModel::resetFilter,
                            onSaveCustomPreset = viewModel::saveCustomFilterPreset,
                            onDeleteCustomPreset = viewModel::deleteCustomFilterPreset,
                            onSaveFiltered = viewModel::saveFilteredCreation,
                            onShareFiltered = viewModel::shareFilteredImage,
                            onAiEditImage = viewModel::aiEditFilteredImage
                        )
                    }

                    composable(ROUTE_VIDEO) {
                        VideoHubScreen(
                            hasApiKey = hasApiKey,
                            selectedVideo = selectedVideo,
                            videoMode = videoMode,
                            videoQuestion = videoQuestion,
                            videoAnalysisState = videoAnalysisState,
                            followUpAnswer = followUpAnswer,
                            isFollowUpLoading = isFollowUpLoading,
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onPickVideoUri = viewModel::selectVideoFromUri,
                            onSelectVideoMode = viewModel::updateVideoMode,
                            onVideoQuestionChange = viewModel::updateVideoQuestion,
                            onAnalyzeVideo = viewModel::analyzeSelectedVideo,
                            onAskFollowUp = viewModel::askFollowUpAboutVideo
                        )
                    }

                    composable(ROUTE_AI_LAB) {
                        AiLabHubScreen(
                            hasApiKey = hasApiKey,
                            gameHighScore = gameHighScore,
                            chatMessageCount = chatMessages.size,
                            savedResearchCount = researchReports.size,
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onOpenChat = { navController.navigate(ROUTE_CHAT) },
                            onOpenLiveTranslate = { navController.navigate(ROUTE_LIVE_TRANSLATE) },
                            onOpenTranscribe = { navController.navigate(ROUTE_TRANSCRIBE) },
                            onOpenResearch = { navController.navigate(ROUTE_RESEARCH) },
                            onOpenGame = { navController.navigate(ROUTE_GAME) }
                        )
                    }

                    composable(ROUTE_CHAT) {
                        ChatScreen(
                            hasApiKey = hasApiKey,
                            messages = chatMessages,
                            selectedModel = selectedChatModel,
                            selectedRole = selectedRole,
                            systemInstruction = systemInstruction,
                            isSending = isChatSending,
                            error = chatError,
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onSelectModel = aiLabViewModel::selectChatModel,
                            onSelectRole = aiLabViewModel::selectChatRole,
                            onSystemInstructionChange = aiLabViewModel::updateSystemInstruction,
                            onSendMessage = aiLabViewModel::sendChatMessage,
                            onClearHistory = aiLabViewModel::clearChatHistory
                        )
                    }

                    composable(ROUTE_LIVE_TRANSLATE) {
                        LiveTranslateScreen(
                            hasApiKey = hasApiKey,
                            status = liveStatus,
                            targetLanguage = targetLanguage,
                            selectedVoice = selectedVoice,
                            echoTargetLanguage = echoTarget,
                            micLevel = micLevel,
                            transcripts = liveTranscripts,
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onSelectLanguage = aiLabViewModel::selectTargetLanguage,
                            onSelectVoice = aiLabViewModel::selectVoice,
                            onEchoChange = aiLabViewModel::setEchoTargetLanguage,
                            onStartLive = aiLabViewModel::startLiveTranslation,
                            onStopLive = aiLabViewModel::stopLiveTranslation
                        )
                    }

                    composable(ROUTE_TRANSCRIBE) {
                        TranscribeScreen(
                            hasApiKey = hasApiKey,
                            audioState = audioState,
                            recordingSeconds = recordingSeconds,
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onStartRecording = aiLabViewModel::startAudioRecording,
                            onStopAndTranscribe = aiLabViewModel::stopRecordingAndTranscribe,
                            onPickAudioUri = aiLabViewModel::transcribePickedAudioUri,
                            onShowMessage = viewModel::showMessage
                        )
                    }

                    composable(ROUTE_RESEARCH) {
                        DeepResearchScreen(
                            hasApiKey = hasApiKey,
                            researchState = researchState,
                            savedReports = researchReports,
                            onOpenApiKeySheet = viewModel::openApiKeySheet,
                            onRunResearch = aiLabViewModel::runDeepResearch,
                            onCancelResearch = aiLabViewModel::cancelDeepResearch,
                            onOpenSavedReport = aiLabViewModel::openSavedResearch,
                            onDeleteSavedReport = aiLabViewModel::deleteResearchReport,
                            onShowMessage = viewModel::showMessage
                        )
                    }

                    composable(ROUTE_GAME) {
                        PrismArcadeGameScreen(
                            highScore = gameHighScore,
                            onScoreSubmitted = aiLabViewModel::recordGameScore,
                            onExitGame = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_LIBRARY) {
                        LibraryScreen(
                            creations = savedCreations,
                            generatedVideos = generatedVideos,
                            videoInsights = videoInsights,
                            researchReports = researchReports,
                            onOpenCreationInFilters = viewModel::openCreationInFilterLab,
                            onExportCreation = viewModel::exportSavedCreation,
                            onShareCreation = viewModel::shareSavedCreation,
                            onDeleteCreation = viewModel::deleteCreation,
                            onShareGeneratedVideo = viewModel::shareGeneratedVideo,
                            onDeleteGeneratedVideo = viewModel::deleteGeneratedVideo,
                            onDeleteVideoInsight = viewModel::deleteVideoInsight,
                            onDeleteResearchReport = viewModel::deleteResearchReport
                        )
                    }
                }
            }
        }
    }

    if (showApiKeySheet) {
        ApiKeyBottomSheet(
            currentKey = apiKey,
            isKeyVerified = isKeyVerified,
            selectedModel = selectedImageModel,
            verificationState = keyVerificationState,
            onVerifyAndSave = viewModel::verifyAndSaveApiKey,
            onSaveWithoutVerify = viewModel::saveApiKeyDirectly,
            onClearKey = viewModel::clearApiKey,
            onSelectModel = viewModel::selectImageModel,
            onDismiss = viewModel::closeApiKeySheet
        )
    }
}
