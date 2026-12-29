package com.example.multiagent.master

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.multiagent.ActionGuard
import com.example.multiagent.AgentAccessibilityService
import com.example.multiagent.AgentPersona
import com.example.multiagent.FirebaseAiAssistant
import com.example.multiagent.SafeAction
import com.example.multiagent.SafeActionResult
import com.example.multiagent.architecture.RishaArchitectureCard
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.RihadOrRishaStage
import com.example.multiagent.character.RihadRishaWakeMatcher
import com.example.multiagent.control.CommandExecutionResult
import com.example.multiagent.control.LoopAndKillGuard
import com.example.multiagent.control.VoiceCommandController
import com.example.multiagent.core.ActionOutcome
import com.example.multiagent.core.CoreSafetyGuard
import com.example.multiagent.core.PhaseOneActionExecutor
import com.example.multiagent.flow.FlowStageGuard
import com.example.multiagent.guard.CommandSafetyVerdict
import com.example.multiagent.guard.NoiseAndTargetGuard
import com.example.multiagent.network.AiNetworkClient
import com.example.multiagent.network.AiProviderOption
import com.example.multiagent.network.SecureKeyRepository
import com.example.multiagent.outside.DualOutsideControlService
import com.example.multiagent.outside.OutsideActionHub
import com.example.multiagent.outside.OutsideControlBus
import com.example.multiagent.outside.OutsideControlForegroundService
import com.example.multiagent.outside.OutsidePermissionHelper
import com.example.multiagent.permissions.FeaturePermissionController
import com.example.multiagent.permissions.RisaPermissionGuideCard
import com.example.multiagent.permissions.PermissionItemStatus
import com.example.multiagent.service.ContinuousVoiceForegroundService
import com.example.multiagent.settings.AppPreferences
import com.example.multiagent.step1.Step1Command
import com.example.multiagent.step1.Step1Controller
import com.example.multiagent.step1.Step1Guard
import com.example.multiagent.step1.Step1Intent
import com.example.multiagent.step1.Step1Parser
import com.example.multiagent.step1.StepExecutionResult
import com.example.multiagent.step1.StepIntent
import com.example.multiagent.step1.StepOneActionRunner
import com.example.multiagent.step1.StepOneCommandParser
import com.example.multiagent.step1.StepOneGuard
import com.example.multiagent.step1.SystemUtilityActions
import com.example.multiagent.step2.AvatarState
import com.example.multiagent.step2.Step2TtsManager
import com.example.multiagent.step2.VoiceMoodConfig
import com.example.multiagent.step2.VoiceProfile
import com.example.multiagent.step3.OutsideSignalBus
import com.example.multiagent.step3.RiskyActionConfirmDialog
import com.example.multiagent.call.CallControlSpecCard
import com.example.multiagent.call.CallIntentType
import com.example.multiagent.call.OutboundCallConfirmDialog
import com.example.multiagent.call.PendingCallConfirmation
import com.example.multiagent.call.VoiceCallControlManager
import com.example.multiagent.control.FourBridgeControlCard
import com.example.multiagent.messaging.MessagePlatform
import com.example.multiagent.messaging.MessagingSpecCard
import com.example.multiagent.messaging.OutboundMessageConfirmDialog
import com.example.multiagent.messaging.PendingMessageConfirmation
import com.example.multiagent.messaging.SmartMessagingManager
import com.example.multiagent.messaging.SmartReplyBottomSheet
import com.example.multiagent.emotion.EmotionEngineCard
import com.example.multiagent.emotion.RisaEmotion
import com.example.multiagent.emotion.RisaEmotionEngine
import com.example.multiagent.pipeline.MultiIntentPipelineEngine
import com.example.multiagent.pipeline.PipelineTraceCard
import com.example.multiagent.pipeline.PipelineTraceStep
import com.example.multiagent.mode.AssistantMode
import com.example.multiagent.mode.HangoutModeGate
import com.example.multiagent.security.OwnerVoiceAndSelfUpdateCard
import com.example.multiagent.support.CustomerSupportFlowCard
import com.example.multiagent.support.CustomerSupportManager
import com.example.multiagent.system.SystemControlActions
import com.example.multiagent.today.TodayRishaSpecCard
import com.example.multiagent.ui.RishaLiveAssistantLogic
import com.example.multiagent.ui.RishaLiveAssistantScreen
import com.example.multiagent.ui.RishaOrbLayout
import com.example.multiagent.firebase.CloudAccountCard
import com.example.multiagent.firebase.CloudSyncViewModel
import com.example.multiagent.firebase.CloudUiState
import com.example.multiagent.firebase.VerificationSyncStatus
import com.example.multiagent.firebase.VoiceBiometricEnrollmentCard
import com.example.multiagent.firebase.VoiceLockVerificationDialog
import com.example.multiagent.voice.ProtectedAction
import com.example.multiagent.voice.VoiceActionLockGate
import com.example.multiagent.voice.VoiceLockDecision
import com.example.multiagent.firebase.CloudSettingsRestoredBanner
import com.example.multiagent.firebase.CloudSettingsSyncHelper
import com.example.multiagent.firebase.SettingsRestoreResult
import com.example.multiagent.firebase.SettingsSnapshot
import com.example.multiagent.ui.CollapsibleSpecsSection
import com.example.multiagent.ui.PaginatedNotesCard
import com.example.multiagent.ui.PersonaAndSecuritySettingsScreen
import com.example.multiagent.ui.VoiceLockTimeoutPickerCard
import com.example.multiagent.ui.PersonaSecuritySettingsState
import com.example.multiagent.ui.RishaRealCapabilitiesCard
import com.example.multiagent.ui.ScreenModeBadge
import com.example.multiagent.ui.ShortActionEntry
import com.example.multiagent.ui.SupportedAppsDirectoryCard
import com.example.multiagent.ui.SystemDoorsStatusCard
import com.example.multiagent.ui.SystemOverviewPanel
import com.example.multiagent.ui.SystemOverviewState
import com.example.multiagent.ui.TopToBottomAssistantScreen
import com.example.multiagent.ui.buttons.VoiceButtonUiState
import com.example.multiagent.ui.status.StatusClarityMapper
import com.example.multiagent.vision.VisionCapabilityGate
import com.example.multiagent.vision.VisionPolicyResult
import com.example.multiagent.patch.PatchProposal
import com.example.multiagent.patch.SelfPatchPlanner
import com.example.multiagent.scan.DeviceScannerAndOrganizer
import com.example.multiagent.voice.ActionRisk
import com.example.multiagent.voice.AmbienceMode
import com.example.multiagent.voice.AssistantTurnUi
import com.example.multiagent.voice.AssistantVoiceCycleManager
import com.example.multiagent.voice.AutoActionState
import com.example.multiagent.voice.AutoFlowController
import com.example.multiagent.voice.AutoFlowSafetyCard
import com.example.multiagent.voice.CommandIntentParser
import com.example.multiagent.voice.GeminiOnlyVoiceEngine
import com.example.multiagent.voice.LiveConversationSessionController
import com.example.multiagent.voice.LiveSessionPhase
import com.example.multiagent.voice.LiveTurnUiState
import com.example.multiagent.voice.NoCodeVoiceSetupCard
import com.example.multiagent.voice.ParsedIntentType
import com.example.multiagent.voice.RealisticVoiceEngine
import com.example.multiagent.voice.SafeVoiceExecutor
import com.example.multiagent.voice.ServerSessionGuard
import com.example.multiagent.voice.TalkMode
import com.example.multiagent.voice.TurnStatus
import com.example.multiagent.voice.VoiceAmbiencePlayer
import com.example.multiagent.voice.VoiceCustomizationControls
import com.example.multiagent.voice.VoiceEnrollmentStore
import com.example.multiagent.voice.VoicePersona
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppTab(val title: String, val icon: ImageVector, val testTag: String) {
  HANDS_FREE("Hands-Free", Icons.Filled.Hearing, "nav_tab_hands_free"),
  LIVE("Live", Icons.Filled.RecordVoiceOver, "nav_tab_live"),
  CHAT("Chat", Icons.Filled.ChatBubbleOutline, "nav_tab_chat"),
  DASHBOARD("Dashboard", Icons.Filled.Dashboard, "nav_tab_dashboard"),
  SETTINGS("Settings", Icons.Filled.Settings, "nav_tab_settings"),
}

@Composable
fun RishaMasterApp(
  isDarkTheme: Boolean = true,
  onToggleDarkTheme: (Boolean) -> Unit = {},
  cloudSyncViewModel: CloudSyncViewModel? = null,
  currentUserEmail: String = "",
  currentUserDisplayName: String = "",
  onSignOut: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val appPrefs = remember { AppPreferences(context) }
  var selectedLanguageTag by remember { mutableStateOf(appPrefs.getLanguageTag()) }
  var savedNotes by remember { mutableStateOf(appPrefs.getSavedNotes()) }
  val cloudSyncMessage =
    cloudSyncViewModel?.syncMessage?.collectAsStateWithLifecycle()?.value
      ?: "Cloud Sync চালু নেই"
  val isCloudSyncing =
    cloudSyncViewModel?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false
  val cloudNotesState =
    cloudSyncViewModel?.notesState?.collectAsStateWithLifecycle()?.value
  val cloudSettingsState =
    cloudSyncViewModel?.settingsState?.collectAsStateWithLifecycle()?.value
  var hasAutoRestoredSettings by remember(cloudSyncViewModel?.currentUserId) {
    mutableStateOf(false)
  }
  var pendingRestoreBanner by remember(cloudSyncViewModel?.currentUserId) {
    mutableStateOf<SettingsRestoreResult?>(null)
  }
  val olderCloudNotes =
    cloudSyncViewModel?.olderNotes?.collectAsStateWithLifecycle()?.value.orEmpty()
  val isLoadingOlderNotes =
    cloudSyncViewModel?.isLoadingOlderNotes?.collectAsStateWithLifecycle()?.value ?: false
  val hasMoreCloudNotes =
    cloudSyncViewModel?.hasMoreNotes?.collectAsStateWithLifecycle()?.value ?: false
  val cloudAuditEventsState =
    cloudSyncViewModel?.auditEventsState?.collectAsStateWithLifecycle()?.value
  val voiceEnrollmentState =
    cloudSyncViewModel?.voiceEnrollmentState?.collectAsStateWithLifecycle()?.value
      ?: CloudUiState.Loading
  val biometricStatusMessage =
    cloudSyncViewModel?.biometricStatus?.collectAsStateWithLifecycle()?.value
  val verificationSyncStatus =
    cloudSyncViewModel?.verificationSyncStatus?.collectAsStateWithLifecycle()?.value
      ?: VerificationSyncStatus.NotSynced
  var voiceLockTtlMinutes by remember { mutableStateOf(appPrefs.getVoiceLockTtlMinutes()) }
  var pendingVoiceLock by remember {
    mutableStateOf<Pair<VoiceLockDecision.RequireVerification, () -> Unit>?>(null)
  }
  LaunchedEffect(cloudNotesState) {
    if (cloudNotesState is CloudUiState.Success) {
      val remoteContents = cloudNotesState.data.map { it.content.trim() }.filter { it.isNotEmpty() }
      if (remoteContents.isNotEmpty()) {
        val merged = (remoteContents + savedNotes).distinct().takeLast(30)
        if (merged != savedNotes) {
          savedNotes = merged
          appPrefs.saveNotes(merged)
        }
      }
    }
  }
  val keyRepo = remember { SecureKeyRepository(context) }
  val actionGuard = remember { MasterActionGuard() }
  val loopAndKillGuard = remember { LoopAndKillGuard() }
  val coreSafetyGuard = remember { CoreSafetyGuard() }
  val voiceCommandController = remember {
    VoiceCommandController(
      context = context,
      guard = loopAndKillGuard,
      accessibilityServiceProvider = { AgentAccessibilityService.getInstance() },
    )
  }
  val phaseOneExecutor = remember {
    PhaseOneActionExecutor(
      context = context,
      guard = coreSafetyGuard,
      serviceProvider = { AgentAccessibilityService.getInstance() },
    )
  }
  val stepOneGuard = remember { StepOneGuard() }
  val stepOneRunner = remember {
    StepOneActionRunner(
      context = context,
      guard = stepOneGuard,
      serviceProvider = { AgentAccessibilityService.getInstance() },
    )
  }
  val step1Guard = remember { Step1Guard() }
  val step1Controller = remember { Step1Controller(context.applicationContext, step1Guard) }
  val step2TtsManager = remember { Step2TtsManager(context.applicationContext) }
  val ambiencePlayer = remember { VoiceAmbiencePlayer() }
  val voiceGuard = remember { OwnerVoiceGuard(context) }
  val firebaseAiAssistant = remember { FirebaseAiAssistant() }
  val voiceEnrollmentStore = remember { VoiceEnrollmentStore(context.applicationContext) }
  val deviceScanner = remember { DeviceScannerAndOrganizer(context.applicationContext) }
  var commandTimeoutSec by remember { mutableStateOf(appPrefs.getCommandTimeoutSec()) }
  var hangoutTimeoutSec by remember { mutableStateOf(appPrefs.getHangoutTimeoutSec()) }
  var liveCallTimeoutSec by remember { mutableStateOf(appPrefs.getLiveCallTimeoutSec()) }
  var mediumTrustThreshold by remember { mutableStateOf(appPrefs.getMediumTrustThreshold()) }
  var highTrustThreshold by remember { mutableStateOf(appPrefs.getHighTrustThreshold()) }
  val safeVoiceExecutor = remember {
    SafeVoiceExecutor(
      highTrustThreshold = highTrustThreshold,
      mediumTrustThreshold = mediumTrustThreshold,
    )
  }
  val autoFlowController = remember {
    AutoFlowController(voiceEnrollmentStore, deviceScanner, safeVoiceExecutor)
  }
  val serverSessionGuard = remember { ServerSessionGuard() }
  val selfPatchPlanner = remember { SelfPatchPlanner() }
  var autoFlowState by remember { mutableStateOf<AutoActionState>(AutoActionState.Idle) }
  var lastAutoFlowNote by remember { mutableStateOf<String?>(null) }
  var lastPatchProposal by remember { mutableStateOf<PatchProposal?>(null) }
  var pendingAutoCommandId by remember { mutableStateOf<String?>(null) }
  var ttsProxyUrl by remember { mutableStateOf(appPrefs.getTtsProxyUrl()) }
  var showPersonaSecuritySettings by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    autoFlowState = autoFlowController.onScreenOpened()
  }

  val serviceConnected by AgentAccessibilityService.isConnected.collectAsStateWithLifecycle()
  val bgVoiceServiceRunning by
    ContinuousVoiceForegroundService.isRunning.collectAsStateWithLifecycle()
  val outsideControlState by OutsideControlBus.state.collectAsStateWithLifecycle()
  val outsideStep3State by OutsideSignalBus.state.collectAsStateWithLifecycle()
  val dualOutsideState by OutsideActionHub.state.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableStateOf(AppTab.HANDS_FREE) }
  var showSystemOverview by remember { mutableStateOf(false) }
  var useOrbLayout by remember { mutableStateOf(true) }
  var permissionItems by remember {
    mutableStateOf(FeaturePermissionController.getAllStatuses(context))
  }
  var hasNotifPermissionLive by remember {
    mutableStateOf(OutsidePermissionHelper.hasNotificationPermission(context))
  }
  var canDrawOverlayLive by remember {
    mutableStateOf(OutsidePermissionHelper.canDrawOverlay(context))
  }
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        permissionItems = FeaturePermissionController.getAllStatuses(context)
        hasNotifPermissionLive = OutsidePermissionHelper.hasNotificationPermission(context)
        canDrawOverlayLive = OutsidePermissionHelper.canDrawOverlay(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  var activeProvider by remember { mutableStateOf(keyRepo.getActiveProvider()) }
  val apiKeys = remember {
    mutableStateMapOf<AiProviderOption, String>().apply { putAll(keyRepo.getAllKeys()) }
  }

  val initialVoiceProfile =
    remember {
      if (appPrefs.getVoiceProfileName() == VoiceProfile.MALE.name) VoiceProfile.MALE
      else VoiceProfile.FEMALE
    }
  var activeRole by remember {
    mutableStateOf(
      if (initialVoiceProfile == VoiceProfile.MALE) CharacterRole.RIHAD else CharacterRole.RISHA
    )
  }
  var currentMood by remember { mutableStateOf(EmotionalMood.CALM) }
  var isTerminated by remember { mutableStateOf(false) }
  var isSpeaking by remember { mutableStateOf(false) }

  var handsFreeOn by remember { mutableStateOf(false) }
  var handsFreeStatus by remember {
    mutableStateOf("OFF — বন্ধ আছে। চালু করতে মাইক বাটনে ট্যাপ করুন।")
  }
  var latestTranscript by remember { mutableStateOf("") }

  var overviewConfirmEnabled by remember { mutableStateOf(true) }
  var messageOption by remember { mutableStateOf(true) }
  var notificationPerm by remember {
    mutableStateOf(
      NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    )
  }
  var voiceScore by remember { mutableFloatStateOf(voiceGuard.currentMatchScore) }
  var ownerPhrase by remember { mutableStateOf(voiceGuard.enrolledPhrase) }

  var commandText by remember { mutableStateOf("") }
  var pendingConfirm by remember { mutableStateOf<MasterAgentActionRequest?>(null) }
  var isConfirmSubmitting by remember { mutableStateOf(false) }

  val logs = remember {
    mutableStateListOf(
      MasterChatEntry(
        tag = "READY",
        sender = if (initialVoiceProfile == VoiceProfile.MALE) "Ethan" else "Elena",
        message = "Elena ও Ethan প্রস্তুত। নাম পরিবর্তন করলে স্বয়ংক্রিয়ভাবে মেল/ফিমেল ভয়েস পরিবর্তন হবে।",
      )
    )
  }

  var voiceTurnUi by remember { mutableStateOf(AssistantTurnUi()) }
  var liveTurnState by remember { mutableStateOf(LiveTurnUiState()) }
  val initialVoiceSpeed = remember { appPrefs.getVoiceSpeed() }
  var ambienceMode by remember { mutableStateOf(AmbienceMode.fromKey(appPrefs.getAmbienceMode())) }
  var assistantMode by remember {
    mutableStateOf(HangoutModeGate.fromName(appPrefs.getAssistantModeName()))
  }
  var moodConfig by remember {
    mutableStateOf(
      VoiceMoodConfig(
        voiceProfile = initialVoiceProfile,
        speechRateMultiplier = initialVoiceSpeed,
      )
    )
  }
  val selectCharacterRole: (CharacterRole) -> Unit = { role ->
    activeRole = role
    val profile = if (role.isFemale) VoiceProfile.FEMALE else VoiceProfile.MALE
    moodConfig = moodConfig.copy(voiceProfile = profile)
    appPrefs.setVoiceProfileName(profile.name)
  }
  val neuralVoiceEngine =
    remember(ttsProxyUrl) {
      if (ttsProxyUrl.isNotBlank()) RealisticVoiceEngine(context.applicationContext, ttsProxyUrl)
      else null
    }
  DisposableEffect(neuralVoiceEngine) {
    onDispose { neuralVoiceEngine?.release() }
  }
  val previewCurrentVoice: () -> Unit = {
    val sampleText =
      if (moodConfig.voiceProfile == VoiceProfile.FEMALE) {
        "হ্যালো! আমি Elena। আমি এখন ফিমেল ভয়েস ও আপনার নির্বাচিত গতিতে কথা বলছি।"
      } else {
        "হ্যালো! আমি Ethan। আমি এখন মেল ভয়েস ও আপনার নির্বাচিত গতিতে কথা বলছি।"
      }
    val persona =
      if (moodConfig.voiceProfile == VoiceProfile.FEMALE) VoicePersona.ELENA
      else VoicePersona.ETHAN
    if (neuralVoiceEngine != null) {
      scope.launch { neuralVoiceEngine.speak(sampleText, persona) }
    } else {
      step2TtsManager.speak(sampleText, moodConfig)
    }
  }
  var liveAvatarState by remember { mutableStateOf(AvatarState.IDLE) }
  var liveAssistantUi by remember { mutableStateOf(LiveTurnUiState()) }
  var liveAssistantLogs by remember { mutableStateOf(listOf<String>()) }
  var isLiveCallActive by remember { mutableStateOf(false) }
  var liveCallPausedForPhone by remember { mutableStateOf(false) }
  var liveCallTurnCount by remember { mutableStateOf(0) }
  var pendingCallConfirmation by remember { mutableStateOf<PendingCallConfirmation?>(null) }
  var pendingMessageConfirmation by remember { mutableStateOf<PendingMessageConfirmation?>(null) }
  var showSmartReplySheet by remember { mutableStateOf(false) }
  var smartReplySuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
  var isGeneratingSmartReplies by remember { mutableStateOf(false) }
  var currentEmotion by remember { mutableStateOf(RisaEmotion.INFINITE_PATIENCE) }
  var lastUserPromptText by remember { mutableStateOf("") }
  var memUserName by remember { mutableStateOf(appPrefs.getUserName()) }
  var memBirthday by remember { mutableStateOf(appPrefs.getUserBirthday()) }
  var memFavoriteFood by remember { mutableStateOf(appPrefs.getFavoriteFood()) }
  var memNote by remember { mutableStateOf(appPrefs.getMemoryNote()) }
  var latestPipelineTrace by remember { mutableStateOf<List<PipelineTraceStep>>(emptyList()) }
  var latestToolJson by remember { mutableStateOf("") }
  var liveSessionControllerRef by remember {
    mutableStateOf<LiveConversationSessionController?>(null)
  }
  var rishaLiveSessionRef by remember {
    mutableStateOf<LiveConversationSessionController?>(null)
  }
  lateinit var voiceCycleManager: AssistantVoiceCycleManager

  val voiceEngine = remember {
    GeminiOnlyVoiceEngine(
      context = context,
      apiKeyProvider = { apiKeys[AiProviderOption.GEMINI].orEmpty() },
      onSpeakingStateChange = { speaking ->
        isSpeaking = speaking
        voiceCycleManager.updateSpeakingState(speaking)
        if (!speaking && liveTurnState.phase == LiveSessionPhase.LIVE_SPEAKING) {
          liveSessionControllerRef?.markTurnCompleteToStandby()
        }
      },
    )
  }

  fun speak(text: String, isFemale: Boolean = activeRole.isFemale) {
    voiceEngine.speakGeminiReply(text, isFemaleVoice = isFemale)
  }

  fun pushLog(tag: String, sender: String, msg: String) {
    logs.add(MasterChatEntry(tag, sender, msg))
    if (logs.size > 60) logs.removeAt(0)
    cloudSyncViewModel?.recordHighRiskAuditEvent("[$tag] $sender: $msg")
  }

  fun captureLocalSettingsSnapshot(): SettingsSnapshot =
    SettingsSnapshot(
      persona = moodConfig.voiceProfile.name,
      voiceSpeed = moodConfig.speechRateMultiplier,
      ambienceMode = ambienceMode.storageKey,
      assistantMode = assistantMode.name,
      ttsProxyUrl = ttsProxyUrl,
      commandTimeoutSec = commandTimeoutSec,
      hangoutTimeoutSec = hangoutTimeoutSec,
      liveCallTimeoutSec = liveCallTimeoutSec,
      mediumTrustThreshold = mediumTrustThreshold,
      highTrustThreshold = highTrustThreshold,
      voiceLockTtlMinutes = voiceLockTtlMinutes,
      darkTheme = isDarkTheme,
      languageTag = selectedLanguageTag,
      displayName = memUserName,
      birthday = memBirthday,
      favoriteFood = memFavoriteFood,
      memoryNote = memNote,
    )

  fun applySettingsSnapshot(snap: SettingsSnapshot) {
    val targetRole =
      if (snap.persona == VoiceProfile.MALE.name) CharacterRole.RIHAD else CharacterRole.RISHA
    selectCharacterRole(targetRole)
    val clampedSpeed = snap.voiceSpeed.coerceIn(0.9f, 1.2f)
    moodConfig = moodConfig.copy(speechRateMultiplier = clampedSpeed)
    appPrefs.setVoiceSpeed(clampedSpeed)
    val targetAmbience = AmbienceMode.fromKey(snap.ambienceMode)
    ambienceMode = targetAmbience
    appPrefs.setAmbienceMode(targetAmbience.storageKey)
    if (!isTerminated) {
      ambiencePlayer.applyMode(targetAmbience)
    }
    val targetAssistantMode = HangoutModeGate.fromName(snap.assistantMode)
    assistantMode = targetAssistantMode
    appPrefs.setAssistantModeName(targetAssistantMode.name)
    ttsProxyUrl = snap.ttsProxyUrl
    appPrefs.setTtsProxyUrl(snap.ttsProxyUrl)
    commandTimeoutSec = snap.commandTimeoutSec
    hangoutTimeoutSec = snap.hangoutTimeoutSec
    liveCallTimeoutSec = snap.liveCallTimeoutSec
    appPrefs.setCommandTimeoutSec(snap.commandTimeoutSec)
    appPrefs.setHangoutTimeoutSec(snap.hangoutTimeoutSec)
    appPrefs.setLiveCallTimeoutSec(snap.liveCallTimeoutSec)
    mediumTrustThreshold = snap.mediumTrustThreshold
    highTrustThreshold = snap.highTrustThreshold
    appPrefs.setMediumTrustThreshold(snap.mediumTrustThreshold)
    appPrefs.setHighTrustThreshold(snap.highTrustThreshold)
    safeVoiceExecutor.updateThresholds(
      medium = snap.mediumTrustThreshold,
      high = snap.highTrustThreshold,
    )
    voiceLockTtlMinutes = snap.voiceLockTtlMinutes
    appPrefs.setVoiceLockTtlMinutes(snap.voiceLockTtlMinutes)
    onToggleDarkTheme(snap.darkTheme)
    selectedLanguageTag = snap.languageTag
    appPrefs.setLanguageTag(snap.languageTag)
    memUserName = snap.displayName
    memBirthday = snap.birthday
    memFavoriteFood = snap.favoriteFood
    memNote = snap.memoryNote
    appPrefs.setUserName(snap.displayName)
    appPrefs.setUserBirthday(snap.birthday)
    appPrefs.setFavoriteFood(snap.favoriteFood)
    appPrefs.setMemoryNote(snap.memoryNote)
  }

  LaunchedEffect(cloudSyncViewModel?.currentUserId, cloudSettingsState) {
    if (cloudSyncViewModel == null || hasAutoRestoredSettings) return@LaunchedEffect
    if (cloudSettingsState is CloudUiState.Success) {
      hasAutoRestoredSettings = true
      val remoteDoc = cloudSettingsState.data ?: return@LaunchedEffect
      val localSnapshot = captureLocalSettingsSnapshot()
      val restoreResult = CloudSettingsSyncHelper.evaluateRestore(localSnapshot, remoteDoc)
      if (restoreResult != null) {
        applySettingsSnapshot(restoreResult.restored)
        pendingRestoreBanner = restoreResult
        pushLog(
          "CLOUD_SYNC",
          "সিস্টেম",
          CloudSettingsSyncHelper.formatSummaryText(restoreResult.changedLabelsBn),
        )
      }
    }
  }

  fun executeApprovedRequest(req: MasterAgentActionRequest): String {
    return when (req.type) {
      MasterAgentActionType.MAKE_CALL -> {
        context.startActivity(
          Intent(Intent.ACTION_DIAL, Uri.parse("tel:${req.target}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        "${req.target} নম্বরে কল ডায়াল খুলে দিয়েছি।"
      }
      MasterAgentActionType.SEND_MESSAGE -> {
        context.startActivity(
          Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${req.target}"))
            .putExtra("sms_body", req.payload)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        "${req.target} নম্বরের জন্য মেসেজ স্ক্রিন খুলে দিয়েছি।"
      }
      MasterAgentActionType.OPEN_URL -> {
        context.startActivity(
          Intent(Intent.ACTION_VIEW, Uri.parse(req.target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        "${req.target} খুলে দিয়েছি।"
      }
      MasterAgentActionType.TYPE_TEXT -> {
        val ok = AgentAccessibilityService.getInstance()?.typeIntoFocusedInput(req.payload) == true
        if (ok) "\"${req.payload}\" টাইপ করে দিয়েছি।"
        else "স্ক্রিনে সক্রিয় টেক্সট বক্স পাওয়া যায়নি বা Accessibility চালু নেই।"
      }
      MasterAgentActionType.CLICK_UI -> {
        val ok = AgentAccessibilityService.getInstance()?.clickNodeByText(req.target) == true
        if (ok) "\"${req.target}\" ক্লিক করেছি।" else "\"${req.target}\" বাটনটি স্ক্রিনে পাওয়া যায়নি।"
      }
    }
  }

  fun runWithVoiceLock(action: ProtectedAction, onUnlocked: () -> Unit) {
    val vm = cloudSyncViewModel
    if (vm == null) {
      onUnlocked()
      return
    }
    val enrollmentDoc = (voiceEnrollmentState as? CloudUiState.Success)?.data
    val syncedPayload = (verificationSyncStatus as? VerificationSyncStatus.Synced)?.payload
    val decision =
      VoiceActionLockGate.evaluate(
        action = action,
        enrolledSampleCount = enrollmentDoc?.sampleCount?.toInt() ?: 0,
        linkedToSession = enrollmentDoc?.linkedToSession ?: false,
        verifiedPayload = syncedPayload,
        isKeyUnavailable = verificationSyncStatus is VerificationSyncStatus.KeyUnavailable,
        hasIntegrityError = verificationSyncStatus is VerificationSyncStatus.IntegrityError,
        sessionTtlMs = voiceLockTtlMinutes * 60_000L,
      )
    when (decision) {
      is VoiceLockDecision.Allow -> onUnlocked()
      is VoiceLockDecision.RequireVerification -> {
        pendingVoiceLock = decision to onUnlocked
        pushLog("VOICE_LOCK", "নিরাপত্তা", decision.reasonBn)
        speak(decision.reasonBn)
      }
    }
  }

  fun dispatchActionWithGuard(req: MasterAgentActionRequest, onImmediateAllow: (String) -> Unit) {
    val effectiveReq =
      if (!overviewConfirmEnabled && req.requiresConfirmation) {
        req.copy(requiresConfirmation = false)
      } else {
        req
      }
    when (val decision = actionGuard.evaluate(effectiveReq)) {
      is MasterGuardDecision.RequireConfirmation -> {
        pendingConfirm = decision.request
        speak("${decision.request.summary} — অনুমোদন দিন।")
      }
      is MasterGuardDecision.Allow -> {
        val protectedType =
          when (effectiveReq.type) {
            MasterAgentActionType.MAKE_CALL -> ProtectedAction.OUTBOUND_CALL
            MasterAgentActionType.SEND_MESSAGE -> ProtectedAction.OUTBOUND_SMS
            else -> null
          }
        if (protectedType != null) {
          runWithVoiceLock(protectedType) {
            onImmediateAllow(executeApprovedRequest(effectiveReq))
          }
        } else {
          onImmediateAllow(executeApprovedRequest(effectiveReq))
        }
      }
      is MasterGuardDecision.Block -> {
        pushLog("BLOCK", "গার্ড", decision.reason)
        speak(decision.reason)
      }
    }
  }

  lateinit var wakeListener: HandsFreeWakeListener

  fun handleCommand(raw: String) {
    val clean = raw.trim()
    if (clean.isEmpty()) return
    latestTranscript = clean
    pushLog("YOU", "আপনি", clean)

    val lowerRaw = clean.lowercase(Locale.ROOT)
    if (
      lowerRaw == "stop" ||
        lowerRaw == "থামো" ||
        lowerRaw.contains("সব বন্ধ") ||
        lowerRaw.contains("kill")
    ) {
      isTerminated = true
      actionGuard.isKillSwitchEnabled = true
      ActionGuard.shared.engageKillSwitch("Voice stop command")
      loopAndKillGuard.tripKillSwitch()
      coreSafetyGuard.activateKillSwitch()
      stepOneGuard.tripKillSwitch()
      step1Guard.tripKillSwitch()
      handsFreeOn = false
      wakeListener.setEnabled(false)
      voiceCycleManager.stopAllVoice()
      liveSessionControllerRef?.killLiveImmediately()
      rishaLiveSessionRef?.killLiveImmediately()
      step2TtsManager.stopSpeaking()
      ContinuousVoiceForegroundService.stopService(context)
      OutsideControlBus.triggerKillSwitch()
      OutsideSignalBus.triggerKill()
      OutsideActionHub.tripKillSwitch()
      voiceEngine.stopVoice()
      val msg = "সব অ্যাকশন তৎক্ষণাৎ বন্ধ করা হয়েছে।"
      pushLog("TERMINATE", "গার্ড", msg)
      speak(msg)
      return
    }

    if (lowerRaw.contains("আবার চালু") || lowerRaw.contains("resume") || lowerRaw == "start") {
      isTerminated = false
      actionGuard.isKillSwitchEnabled = false
      ActionGuard.shared.resetKillSwitch()
      loopAndKillGuard.resetKillSwitch()
      coreSafetyGuard.deactivateKillSwitch()
      stepOneGuard.resumeSystem()
      step1Guard.resume()
      OutsideControlBus.clearKillSwitch()
      OutsideSignalBus.clearKill()
      OutsideActionHub.clearKillForListen()
      val msg = "সিস্টেম আবার সক্রিয় করা হয়েছে।"
      pushLog("RESUME", "সিস্টেম", msg)
      speak(msg)
      return
    }

    if (
      isTerminated ||
        actionGuard.isKillSwitchEnabled ||
        loopAndKillGuard.isStopped ||
        coreSafetyGuard.isKillSwitchActive ||
        stepOneGuard.isKilled
    ) {
      val msg = "সিস্টেম TERMINATE অবস্থায় আছে। Dashboard থেকে বা 'আবার চালু' বলে Resume করুন।"
      pushLog("TERMINATE", "গার্ড", msg)
      speak(msg)
      return
    }

    pendingConfirm?.let { pendingReq ->
      if (lowerRaw == "হ্যাঁ" || lowerRaw == "yes" || lowerRaw.contains("অনুমোদন")) {
        pendingConfirm = null
        val dec = actionGuard.approve(pendingReq)
        if (dec is MasterGuardDecision.Allow) {
          val out = executeApprovedRequest(pendingReq)
          pushLog("APPROVED", activeRole.banglaName, out)
          speak(out)
        }
        return
      } else if (lowerRaw == "না" || lowerRaw == "no" || lowerRaw.contains("বাতিল")) {
        pendingConfirm = null
        val msg = "অ্যাকশন বাতিল করা হয়েছে।"
        pushLog("CANCELLED", activeRole.banglaName, msg)
        speak(msg)
        return
      }
    }

    val (voiceOk, voiceReason) = voiceGuard.verifySpokenInput(clean)
    if (!voiceOk) {
      pushLog("VOICE_LOCK", "গার্ড", voiceReason)
      speak(voiceReason)
      return
    }

    if (MasterAdultContentGuard.isBlocked(clean)) {
      val msg = "১৮+ বা সংবেদনশীল কন্টেন্টে Elena বা Ethan সাড়া দেবে না।"
      pushLog("18+", "গার্ড", msg)
      speak(msg)
      return
    }

    val turnCheck =
      serverSessionGuard.evaluateTurn(
        prompt = clean,
        history = logs.takeLast(12).map { "${it.sender}: ${it.message}" },
        elapsedMs = 0L,
      )
    if (turnCheck.status == TurnStatus.REJECTED_TOO_LONG) {
      val msg = turnCheck.reasonBn ?: "ইনপুট খুব বড়; সংক্ষেপে বলুন।"
      pushLog("GUARD", "সিস্টেম", msg)
      speak(msg)
      return
    }
    if (
      clean.contains("প্রোফাইল", ignoreCase = true) ||
        clean.contains("আপডেট", ignoreCase = true) ||
        clean.contains("প্যাচ", ignoreCase = true) ||
        clean.contains("elena", ignoreCase = true) ||
        clean.contains("ethan", ignoreCase = true)
    ) {
      lastPatchProposal =
        selfPatchPlanner.planFromCommand(clean, "cmd_${System.currentTimeMillis()}")
    }

    val detectedRole = CharacterRole.detectFromText(clean, fallback = activeRole)
    if (detectedRole != activeRole) {
      selectCharacterRole(detectedRole)
    }
    val name = activeRole.banglaName
    if (!CharacterRole.hasWakeName(clean)) {
      val msg = "আমাকে '$name' বলে ডাকুন, তারপর কমান্ড দিন!"
      pushLog("WAKE", name, msg)
      speak(msg)
      return
    }

    val lower = clean.lowercase(Locale.ROOT)
    if (lower.contains("একা থাক") || lower.contains("চুপ থাক") || lower.contains("alone")) {
      currentMood = EmotionalMood.SOLITUDE
      val msg = "ঠিক আছে, আমি এখন একান্ত ও চুপচাপ থাকছি।"
      pushLog("MOOD", name, msg)
      speak(msg)
      return
    }

    // ১. কল দেওয়া (নাম বা নম্বর)
    if (lower.contains("কল দাও") || lower.contains("কল করো") || lower.contains("call ")) {
      val targetRaw = clean.substringBefore("কল").substringAfter("আমার").trim()
      val number = ContactResolver.findPhoneNumber(context, targetRaw)
      if (number == null) {
        val msg = "নম্বর পাওয়া যায়নি বা Contacts পারমিশন দেওয়া নেই। স্পষ্ট নম্বর বলুন।"
        pushLog("CALL", name, msg)
        speak(msg)
        return
      }
      val req =
        MasterAgentActionRequest(
          type = MasterAgentActionType.MAKE_CALL,
          source = MasterInputSource.USER_DIRECT,
          target = number,
          summary = "$number নম্বরে কল ডায়াল",
          requiresConfirmation = true,
        )
      dispatchActionWithGuard(req) { out ->
        pushLog("CALL", name, out)
        speak(out)
      }
      return
    }

    // ২. মেসেজ দেওয়া (নাম বা নম্বর)
    if (lower.contains("মেসেজ দাও") || lower.contains("মেসেজ পাঠাও") || lower.contains("sms")) {
      if (!messageOption) {
        val msg = "মেসেজ অপশন বন্ধ আছে। Dashboard থেকে চালু করুন।"
        pushLog("MSG_OFF", name, msg)
        speak(msg)
        return
      }
      val targetRaw = clean.substringBefore("মেসেজ").substringAfter("আমার").trim()
      val msgDelimiter =
        listOf("মেসেজ দাও", "মেসেজ পাঠাও", "sms").firstOrNull { lower.contains(it) }
      val body =
        if (msgDelimiter != null) {
          val idx = clean.indexOf(msgDelimiter, ignoreCase = true)
          if (idx >= 0) clean.substring(idx + msgDelimiter.length).trim().ifBlank { "হ্যালো" }
          else "হ্যালো"
        } else {
          "হ্যালো"
        }
      val number = ContactResolver.findPhoneNumber(context, targetRaw)
      if (number == null) {
        val msg = "মেসেজ পাঠানোর নম্বর বা কনট্যাক্ট পাওয়া যায়নি।"
        pushLog("MSG", name, msg)
        speak(msg)
        return
      }
      val req =
        MasterAgentActionRequest(
          type = MasterAgentActionType.SEND_MESSAGE,
          source = MasterInputSource.USER_DIRECT,
          target = number,
          payload = body,
          summary = "$number নম্বরে মেসেজ: $body",
          requiresConfirmation = true,
        )
      dispatchActionWithGuard(req) { out ->
        pushLog("MSG", name, out)
        speak(out)
      }
      return
    }

    // ৩. ওয়েবসাইট খোলা
    val urlMatch =
      Regex("(https?://\\S+|www\\.\\S+|[a-z0-9-]+\\.(com|org|net|io|bd|gov|edu)\\S*)")
        .find(lower)
        ?.value
    if (urlMatch != null || lower.contains("ওয়েবসাইট") || lower.contains("website")) {
      val url =
        if (urlMatch != null) {
          if (urlMatch.startsWith("http")) urlMatch else "https://$urlMatch"
        } else {
          val site =
            lower
              .substringBefore("ওয়েবসাইট")
              .substringBefore("website")
              .trim()
              .split(" ")
              .lastOrNull()
              .orEmpty()
          "https://${site.ifBlank { "google" }}.com"
        }
      val req =
        MasterAgentActionRequest(
          type = MasterAgentActionType.OPEN_URL,
          source = MasterInputSource.USER_DIRECT,
          target = url,
          summary = "ওয়েবসাইট: $url",
        )
      dispatchActionWithGuard(req) { out ->
        pushLog("WEB", name, out)
        speak(out)
      }
      return
    }

    // ৪. গান বা ভিডিও প্লে
    if (
      lower.contains("গান") ||
        lower.contains("সং") ||
        lower.contains("song") ||
        lower.contains("ভিডিও") ||
        lower.contains("video")
    ) {
      val query =
        clean
          .replace("গান প্লে করো", "", ignoreCase = true)
          .replace("সং প্লে করো", "", ignoreCase = true)
          .replace("ভিডিও প্লে করো", "", ignoreCase = true)
          .replace("প্লে করো", "", ignoreCase = true)
          .trim()
          .ifBlank { "bangla song" }
      val ytUrl = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8")
      val req =
        MasterAgentActionRequest(
          type = MasterAgentActionType.OPEN_URL,
          source = MasterInputSource.USER_DIRECT,
          target = ytUrl,
          summary = "মিডিয়া: $query",
        )
      dispatchActionWithGuard(req) {
        val msg = "\"$query\" প্লে করার জন্য ইউটিউব খুলে দিয়েছি।"
        pushLog("MEDIA", name, msg)
        speak(msg)
      }
      return
    }

    // ৫. সার্চ
    if (
      (lower.contains("সার্চ") || lower.contains("search")) &&
        !lower.contains("সার্চ বক্স") &&
        !lower.contains("লেখো") &&
        !lower.contains("লিখো") &&
        !lower.contains("টাইপ")
    ) {
      val q =
        clean.substringBefore("সার্চ", clean).substringBefore("search", clean).trim().ifBlank {
          clean
        }
      val searchUrl = "https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8")
      val req =
        MasterAgentActionRequest(
          type = MasterAgentActionType.OPEN_URL,
          source = MasterInputSource.USER_DIRECT,
          target = searchUrl,
          summary = "সার্চ: $q",
        )
      dispatchActionWithGuard(req) {
        val msg = "\"$q\" লিখে গুগলে সার্চ করে দিয়েছি।"
        pushLog("SEARCH", name, msg)
        speak(msg)
      }
      return
    }

    val strippedForParser = RihadRishaWakeMatcher.stripCharacterName(clean).ifBlank { clean }
    val parsedCmd = CommandIntentParser.parse(strippedForParser)
    val stepCmd = StepOneCommandParser.parse(strippedForParser)

    // ৬. নেভিগেশন (Home / Recents / Back), স্ক্রল, অ্যাপ ওপেন, টাইপিং/সার্চ এবং ক্লিক/ট্যাপ
    if (parsedCmd.intent == ParsedIntentType.NAVIGATE_HOME) {
      val accService = AgentAccessibilityService.getInstance()
      val msg =
        when (val result = accService?.performSafeAction(SafeAction.HOME)) {
          is SafeActionResult.Executed ->
            if (result.succeeded) "হোম স্ক্রিনে ফিরে গেছি।"
            else "হোম অ্যাকশন কাজ করেনি।"
          is SafeActionResult.Denied -> result.reason
          null -> "স্ক্রিন কন্ট্রোলের জন্য Accessibility Service চালু করুন।"
        }
      pushLog("HOME", name, msg)
      speak(msg)
      return
    }

    if (stepCmd.intent == StepIntent.GLOBAL_RECENTS) {
      when (val res = stepOneRunner.handleVoiceCommand(strippedForParser)) {
        is StepExecutionResult.Executed -> {
          pushLog("RECENTS", name, res.messageBn)
          speak(res.messageBn)
        }
        is StepExecutionResult.Blocked -> {
          pushLog("GUARD", name, res.reasonBn)
          speak(res.reasonBn)
        }
        is StepExecutionResult.AwaitingConfirmation -> Unit
      }
      return
    }

    if (parsedCmd.intent == ParsedIntentType.OPEN_APP || stepCmd.intent == StepIntent.OPEN_APP) {
      val candidateApp = stepCmd.target.ifBlank { parsedCmd.target }
      val openCheck =
        NoiseAndTargetGuard.verify(
          Step1Command(Step1Intent.OPEN_APP, target = candidateApp, raw = clean)
        )
      if (openCheck is CommandSafetyVerdict.RejectedNoiseOrIncomplete) {
        pushLog("GUARD", name, openCheck.reasonBn)
        speak(openCheck.reasonBn)
        return
      }
      when (val res = stepOneRunner.handleVoiceCommand(strippedForParser)) {
        is StepExecutionResult.Executed -> {
          pushLog("APP", name, res.messageBn)
          speak(res.messageBn)
        }
        is StepExecutionResult.Blocked -> {
          pushLog("APP", name, res.reasonBn)
          speak(res.reasonBn)
        }
        is StepExecutionResult.AwaitingConfirmation -> {
          pendingConfirm =
            MasterAgentActionRequest(
              type =
                if (res.command.intent == StepIntent.DIAL_CALL) MasterAgentActionType.MAKE_CALL
                else MasterAgentActionType.SEND_MESSAGE,
              source = MasterInputSource.USER_DIRECT,
              target = res.command.target,
              payload = res.command.parameter,
              summary = res.promptBn,
              requiresConfirmation = true,
            )
          pushLog("CONFIRM", name, res.promptBn)
          speak(res.promptBn)
        }
      }
      return
    }

    if (parsedCmd.intent == ParsedIntentType.SCROLL_UP || parsedCmd.intent == ParsedIntentType.SCROLL_DOWN) {
      when (val outcome = phaseOneExecutor.handleUtterance(strippedForParser)) {
        is ActionOutcome.Success -> {
          pushLog("CONTROL", name, outcome.replyBn)
          speak(outcome.replyBn)
        }
        is ActionOutcome.Rejected -> {
          pushLog("GUARD", name, outcome.reasonBn)
          speak(outcome.reasonBn)
        }
        is ActionOutcome.NeedsConfirmation -> {
          pendingConfirm =
            MasterAgentActionRequest(
              type =
                if (outcome.request.type == com.example.multiagent.core.PhaseActionType.DIAL_CALL)
                  MasterAgentActionType.MAKE_CALL
                else MasterAgentActionType.SEND_MESSAGE,
              source = MasterInputSource.USER_DIRECT,
              target = outcome.request.target,
              payload = outcome.request.payload,
              summary = outcome.request.summaryBn,
              requiresConfirmation = true,
            )
          pushLog("CONFIRM", name, outcome.promptBn)
          speak(outcome.promptBn)
        }
      }
      return
    }

    if (parsedCmd.intent == ParsedIntentType.NAVIGATE_BACK) {
      when (val res = voiceCommandController.parseAndRoute("back")) {
        is CommandExecutionResult.Done -> {
          pushLog("CONTROL", name, res.spokenReplyBn)
          speak(res.spokenReplyBn)
        }
        is CommandExecutionResult.StoppedOrBlocked -> {
          pushLog("GUARD", name, res.reasonBn)
          speak(res.reasonBn)
        }
        is CommandExecutionResult.AskConfirmation -> Unit
      }
      return
    }

    if (parsedCmd.intent == ParsedIntentType.TYPE_OR_SEARCH) {
      val txt = parsedCmd.parameter.ifBlank {
        ContinuousVoiceForegroundService.extractTypingPayload(clean).orEmpty()
      }
      val typeCheck =
        NoiseAndTargetGuard.verify(Step1Command(Step1Intent.TYPE_TEXT, value = txt, raw = clean))
      if (typeCheck is CommandSafetyVerdict.RejectedNoiseOrIncomplete) {
        pushLog("GUARD", name, typeCheck.reasonBn)
        speak(typeCheck.reasonBn)
        return
      }
      if (parsedCmd.target == "search_box" &&
        AgentAccessibilityService.getInstance()?.typeIntoFocusedInput(txt) != true
      ) {
        val searchUrl = "https://www.google.com/search?q=" + URLEncoder.encode(txt, "UTF-8")
        val req =
          MasterAgentActionRequest(
            type = MasterAgentActionType.OPEN_URL,
            source = MasterInputSource.USER_DIRECT,
            target = searchUrl,
            summary = "সার্চ: $txt",
          )
        dispatchActionWithGuard(req) {
          val msg = "\"$txt\" লিখে গুগলে সার্চ করে দিয়েছি।"
          pushLog("SEARCH", name, msg)
          speak(msg)
        }
      } else {
        val req =
          MasterAgentActionRequest(
            type = MasterAgentActionType.TYPE_TEXT,
            source = MasterInputSource.USER_DIRECT,
            target = parsedCmd.target,
            payload = txt,
            summary = "টাইপ: $txt",
          )
        dispatchActionWithGuard(req) { out ->
          pushLog("TYPE", name, out)
          speak(out)
        }
      }
      return
    }

    if (parsedCmd.intent == ParsedIntentType.CLICK_TARGET) {
      val targetLabel =
        parsedCmd.target.ifBlank { ContinuousVoiceForegroundService.extractClickTarget(clean) ?: "" }
      val clickCheck =
        NoiseAndTargetGuard.verify(
          Step1Command(Step1Intent.CLICK_TARGET, target = targetLabel, raw = clean)
        )
      if (clickCheck is CommandSafetyVerdict.RejectedNoiseOrIncomplete) {
        pushLog("GUARD", name, clickCheck.reasonBn)
        speak(clickCheck.reasonBn)
        return
      }
      val req =
        MasterAgentActionRequest(
          type = MasterAgentActionType.CLICK_UI,
          source = MasterInputSource.USER_DIRECT,
          target = targetLabel,
          summary = "ক্লিক: $targetLabel",
        )
      dispatchActionWithGuard(req) { out ->
        pushLog("CLICK", name, out)
        speak(out)
      }
      return
    }

    // ৭. সাধারণ কথোপকথন: ইউজারের সেভ করা API Key দিয়ে রিয়েল কল, অথবা Gemini Key না থাকলে Firebase AI fallback
    currentMood =
      if (lower.contains("ভুলে") || lower.contains("অভিমান") || lower.contains("miss")) {
        EmotionalMood.SULK
      } else {
        EmotionalMood.CALM
      }

    val currentKey = apiKeys[activeProvider].orEmpty().trim()
    val sysPrompt =
      "তুমি ${activeRole.banglaName}, একজন বাংলাভাষী AI সঙ্গী। বর্তমান মুড: ${currentMood.label}। সংক্ষিপ্ত, স্বাভাবিক ও সহায়ক বাংলায় উত্তর দাও।"

    scope.launch {
      if (currentKey.isNotEmpty()) {
        val res =
          if (activeProvider == AiProviderOption.GEMINI) {
            voiceEngine.askGeminiForVoice(
              userVoiceText = clean,
              roleName = name,
              moodLabel = currentMood.label,
            )
          } else {
            AiNetworkClient.generateCompanionReply(activeProvider, currentKey, sysPrompt, clean)
          }
        res
          .onSuccess { aiReply ->
            pushLog(activeProvider.displayName, name, aiReply)
            speak(aiReply)
          }
          .onFailure { err ->
            val errMsg = err.message.orEmpty()
            if (activeProvider == AiProviderOption.GEMINI && errMsg.contains("404")) {
              val firebaseFallback =
                runCatching {
                  firebaseAiAssistant.streamReply(
                    userMessage =
                      "তুমি এখন ${activeRole.banglaName}। মুড: ${currentMood.label}। $clean",
                    persona =
                      if (activeRole == CharacterRole.RISHA) AgentPersona.CUTE_ROMANTIC
                      else AgentPersona.CALM_STRATEGIST,
                    userName = memUserName,
                    pinnedMemory = appPrefs.buildMemorySummary(),
                    currentPackage = null,
                    onPartialText = {},
                  )
                }
              firebaseFallback
                .onSuccess { aiReply ->
                  pushLog("Gemini (Fallback)", name, aiReply)
                  speak(aiReply)
                  return@onFailure
                }
            }
            val fallbackMsg = errMsg.ifBlank { "AI সার্ভারে সংযোগ করা যায়নি।" }
            pushLog("API_ERR", name, fallbackMsg)
            speak(fallbackMsg)
          }
      } else if (activeProvider == AiProviderOption.GEMINI) {
        val firebaseReply =
          runCatching {
            firebaseAiAssistant.streamReply(
              userMessage = "তুমি এখন ${activeRole.banglaName}। মুড: ${currentMood.label}। $clean",
              persona =
                if (activeRole == CharacterRole.RISHA) AgentPersona.CUTE_ROMANTIC
                else AgentPersona.CALM_STRATEGIST,
              userName = "",
              pinnedMemory = "চরিত্র: ${activeRole.banglaName}",
              currentPackage = null,
              onPartialText = {},
            )
          }
        firebaseReply
          .onSuccess { aiReply ->
            if (aiReply.isNotBlank()) {
              pushLog("Firebase AI", name, aiReply)
              speak(aiReply)
            } else {
              val msg = "Google Gemini-এর উত্তর পাওয়া যায়নি। Settings থেকে Key দিন।"
              pushLog("API_ERR", name, msg)
              speak(msg)
            }
          }
          .onFailure {
            val msg =
              "${activeProvider.displayName}-এর API Key সেভ করা নেই। Settings থেকে কী বসান।"
            pushLog("API_ERR", name, msg)
            speak(msg)
          }
      } else {
        val msg = "${activeProvider.displayName}-এর API Key সেভ করা নেই। Settings থেকে কী বসান।"
        pushLog("API_ERR", name, msg)
        speak(msg)
      }
    }
  }

  wakeListener = remember {
    HandsFreeWakeListener(
      context = context,
      onStateText = { handsFreeStatus = it },
      onWakeCommand = { spokenCmd -> handleCommand(spokenCmd) },
    )
  }

  voiceCycleManager = remember {
    AssistantVoiceCycleManager(
      context = context,
      scope = scope,
      geminiEngine = voiceEngine,
      onUiUpdate = { next -> voiceTurnUi = next },
      onSpokenCommandHandled = { spoken ->
        val prefixed =
          if (CharacterRole.hasWakeName(spoken)) spoken else "${activeRole.banglaName} $spoken"
        handleCommand(prefixed)
        true
      },
    )
  }

  val liveSessionController = remember {
    LiveConversationSessionController(
      context = context,
      onStateChanged = { liveTurnState = it },
      onUserTurnFinalized = { spoken, onSpeakReply ->
        val prefixed =
          if (CharacterRole.hasWakeName(spoken)) spoken else "${activeRole.banglaName} $spoken"
        handleCommand(prefixed)
        val reply = logs.lastOrNull()?.message.orEmpty().ifBlank { "কাজ সম্পন্ন হয়েছে।" }
        onSpeakReply(reply)
        if (!isSpeaking) {
          liveSessionControllerRef?.markTurnCompleteToStandby()
        }
      },
      onStopAllVoiceAndActions = {
        handsFreeOn = false
        wakeListener.setEnabled(false)
        voiceCycleManager.stopAllVoice()
        voiceEngine.stopVoice()
      },
    )
  }
  LaunchedEffect(liveSessionController) {
    liveSessionControllerRef = liveSessionController
  }

  fun appendLiveLog(entry: String) {
    if (entry.isNotBlank()) {
      liveAssistantLogs = (liveAssistantLogs + entry).takeLast(14)
    }
  }

  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifPermissionLive = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
      permissionItems = FeaturePermissionController.getAllStatuses(context)
      appendLiveLog(
        if (hasNotifPermissionLive) "নোটিফিকেশন অনুমতি চালু হয়েছে।"
        else "নোটিফিকেশন অনুমতি ছাড়া নোটিফিকেশন অ্যাকশন নাও দেখা যেতে পারে।"
      )
    }

  val rishaLiveSession = remember {
    LiveConversationSessionController(
      context = context.applicationContext,
      onStateChanged = { nextUi ->
        liveAssistantUi = nextUi
        liveAvatarState =
          RishaLiveAssistantLogic.mapLivePhaseToAvatarState(nextUi.phase, step1Guard.isStopped)
        if (nextUi.phase != LiveSessionPhase.LIVE_LISTENING) {
          OutsideActionHub.setListeningState(false, notifyListener = false)
        }
      },
      onUserTurnFinalized = { spokenText, onSpeakReply ->
        val nextMood =
          step2TtsManager.inferMood(
            text = spokenText,
            current = moodConfig.mood,
            locked = moodConfig.lockMood,
          )
        moodConfig = moodConfig.copy(mood = nextMood)

        val parsed = Step1Parser.parse(spokenText)
        if (parsed.intent == Step1Intent.KILL_SWITCH) {
          val stopMsg = step1Controller.runCommand(parsed)
          isTerminated = true
          actionGuard.isKillSwitchEnabled = true
          ActionGuard.shared.engageKillSwitch("Live voice kill switch")
          loopAndKillGuard.tripKillSwitch()
          coreSafetyGuard.activateKillSwitch()
          stepOneGuard.tripKillSwitch()
          OutsideControlBus.triggerKillSwitch()
          OutsideSignalBus.triggerKill()
          OutsideActionHub.tripKillSwitch()
          appendLiveLog(stopMsg)
          pushLog("TERMINATE", "গার্ড", stopMsg)
          rishaLiveSessionRef?.killLiveImmediately(stopMsg)
          return@LiveConversationSessionController
        }

        if (parsed.intent == Step1Intent.RESUME) {
          step1Guard.resume()
          isTerminated = false
          actionGuard.isKillSwitchEnabled = false
          ActionGuard.shared.resetKillSwitch()
          loopAndKillGuard.resetKillSwitch()
          coreSafetyGuard.deactivateKillSwitch()
          stepOneGuard.resumeSystem()
          OutsideControlBus.clearKillSwitch()
          OutsideSignalBus.clearKill()
          OutsideActionHub.clearKillForListen()
        }

        if (step1Guard.isStopped) {
          isLiveCallActive = false
          val blockedMsg = "Kill Switch চালু আছে; আগে সক্রিয় করুন।"
          appendLiveLog(blockedMsg)
          rishaLiveSessionRef?.returnToStandby(blockedMsg)
          return@LiveConversationSessionController
        }

        // সেলুলার বা VoIP কল চললে লাইভ AI কল অটো-পজ করুন
        if (VoiceCallControlManager.isPhoneCallAudioActive(context.applicationContext)) {
          liveCallPausedForPhone = true
          isLiveCallActive = false
          val pauseMsg = "ফোন কল চলমান শনাক্ত হয়েছে; মাইক্রোফোন সংঘর্ষ এড়াতে লাইভ AI কল অটো-পজ করা হয়েছে।"
          appendLiveLog(pauseMsg)
          pushLog("CALL_GUARD", "গার্ড", pauseMsg)
          rishaLiveSessionRef?.returnToStandby(pauseMsg)
          return@LiveConversationSessionController
        }
        liveCallPausedForPhone = false

        // আর্থিক অ্যাপ (bKash/Nagad/ব্যাংক) স্বয়ংক্রিয় লেনদেন নিরাপত্তা গার্ড
        val bridgeRoute = com.example.multiagent.control.AppControlBridgeRouter.classify(spokenText)
        if (bridgeRoute.isFinancialSafetyBlocked) {
          appendLiveLog("আপনি: $spokenText")
          appendLiveLog("গার্ড: ${bridgeRoute.noteBn}")
          pushLog("SAFETY", "গার্ড", bridgeRoute.noteBn)
          onSpeakReply(bridgeRoute.noteBn)
          step2TtsManager.speak(bridgeRoute.noteBn, moodConfig)
          rishaLiveSessionRef?.returnToStandby(bridgeRoute.noteBn)
          return@LiveConversationSessionController
        }

        // ৭-ধাপের মাল্টি-ইনটেন্ট ও ইমোশন পাইপলাইন (compound commands: YouTube + Message + Empathy TTS)
        val isRepeatedVoice =
          spokenText.trim().equals(lastUserPromptText.trim(), ignoreCase = true)
        lastUserPromptText = spokenText
        val plan =
          MultiIntentPipelineEngine.buildActionPlan(
            context = context.applicationContext,
            rawText = spokenText,
            repeatedQuestion = isRepeatedVoice,
          )
        currentEmotion = plan.emotion
        latestPipelineTrace = plan.trace
        latestToolJson = plan.toolCallJsonSummary

        // আউটবাউন্ড/ইনকামিং কল ও মেসেজ কমান্ড চেক (Voice-Lock + Disambiguation + ACTION_DIAL/SENDTO)
        val callReq = plan.callRequest ?: VoiceCallControlManager.parseCallCommand(spokenText)
        val msgReq = plan.messageRequest ?: SmartMessagingManager.parseMessageCommand(spokenText)
        val policy = VisionCapabilityGate.classifyAndGuard(spokenText)
        val stageCheck =
          FlowStageGuard.checkBeforeExecution(
            isKillActive = step1Guard.isStopped,
            isRiskyAction = policy is VisionPolicyResult.NeedsDraftConfirmation,
            userConfirmed = false,
          )
        val replyText =
          when {
            plan.utilityRequests.isNotEmpty() && (msgReq != null || callReq != null) -> {
              // মাল্টি-ইনটেন্ট: প্রথমে নিরাপদ ইউটিলিটি (যেমন YouTube গান) চালান, তারপর Confirm প্রিভিউ খুলুন
              plan.utilityRequests.forEach { util ->
                SystemUtilityActions.execute(context.applicationContext, util)
              }
              if (msgReq != null) {
                val (voiceOk, voiceNote) = voiceGuard.verify()
                val hasContacts =
                  VoiceCallControlManager.hasContactsPermission(context.applicationContext)
                val candidates =
                  if (msgReq.platform != MessagePlatform.MESSENGER && hasContacts) {
                    VoiceCallControlManager.lookupMatchingContacts(
                      context.applicationContext,
                      msgReq.rawTarget,
                    )
                  } else emptyList()
                pendingMessageConfirmation =
                  PendingMessageConfirmation(
                    platform = msgReq.platform,
                    targetQuery = msgReq.rawTarget,
                    bodyText = msgReq.bodyText,
                    candidates = candidates,
                    voiceVerified = voiceOk,
                    voiceNoteBn = voiceNote,
                    missingContactsPermission =
                      msgReq.platform != MessagePlatform.MESSENGER && !hasContacts,
                  )
              }
              if (callReq?.type == CallIntentType.OUTBOUND_DIAL ||
                callReq?.type == CallIntentType.WHATSAPP_CALL) {
                val (voiceOk, voiceNote) = voiceGuard.verify()
                val hasContacts =
                  VoiceCallControlManager.hasContactsPermission(context.applicationContext)
                val candidates =
                  if (hasContacts) {
                    VoiceCallControlManager.lookupMatchingContacts(
                      context.applicationContext,
                      callReq.rawTarget,
                    )
                  } else emptyList()
                pendingCallConfirmation =
                  PendingCallConfirmation(
                    query = callReq.rawTarget,
                    candidates = candidates,
                    useSpeaker = callReq.useSpeaker,
                    isWhatsApp = callReq.type == CallIntentType.WHATSAPP_CALL,
                    voiceVerified = voiceOk,
                    voiceNoteBn = voiceNote,
                    missingContactsPermission = !hasContacts,
                  )
              }
              plan.empatheticReplyBn
            }
            callReq?.type == CallIntentType.OUTBOUND_DIAL ||
              callReq?.type == CallIntentType.WHATSAPP_CALL -> {
              val (voiceOk, voiceNote) = voiceGuard.verify()
              val hasContacts = VoiceCallControlManager.hasContactsPermission(context.applicationContext)
              val candidates =
                if (hasContacts) {
                  VoiceCallControlManager.lookupMatchingContacts(
                    context.applicationContext,
                    callReq.rawTarget,
                  )
                } else {
                  emptyList()
                }
              pendingCallConfirmation =
                PendingCallConfirmation(
                  query = callReq.rawTarget,
                  candidates = candidates,
                  useSpeaker = callReq.useSpeaker,
                  isWhatsApp = callReq.type == CallIntentType.WHATSAPP_CALL,
                  voiceVerified = voiceOk,
                  voiceNoteBn = voiceNote,
                  missingContactsPermission =
                    !hasContacts &&
                      com.example.multiagent.master.ContactResolver.extractDirectPhoneDigits(
                        callReq.rawTarget
                      ) == null,
                )
              if (!voiceOk) {
                "নিরাপত্তা গার্ড: ভয়েস-লক যাচাই ব্যর্থ হওয়ায় কল স্থগিত রাখা হয়েছে।"
              } else {
                "\"${callReq.rawTarget}\"-এর জন্য কল নিশ্চিতকরণ ডায়ালগ খোলা হয়েছে। স্ক্রিনে Confirm চাপুন।"
              }
            }
            callReq?.type == CallIntentType.INCOMING_ANSWER ||
              callReq?.type == CallIntentType.INCOMING_REJECT -> {
              isLiveCallActive = false
              "Play পলিসিতে ANSWER_PHONE_CALLS ও READ_PHONE_STATE সীমাবদ্ধ; তাই স্বয়ংক্রিয় কল রিসিভ/কাট করা হয় না। সেলুলার কল এলে লাইভ AI অটো-পজ হয়।"
            }
            msgReq != null -> {
              val (voiceOk, voiceNote) = voiceGuard.verify()
              val hasContacts =
                VoiceCallControlManager.hasContactsPermission(context.applicationContext)
              val candidates =
                if (msgReq.platform != MessagePlatform.MESSENGER && hasContacts) {
                  VoiceCallControlManager.lookupMatchingContacts(
                    context.applicationContext,
                    msgReq.rawTarget,
                  )
                } else {
                  emptyList()
                }
              pendingMessageConfirmation =
                PendingMessageConfirmation(
                  platform = msgReq.platform,
                  targetQuery = msgReq.rawTarget,
                  bodyText = msgReq.bodyText,
                  candidates = candidates,
                  voiceVerified = voiceOk,
                  voiceNoteBn = voiceNote,
                  missingContactsPermission =
                    msgReq.platform != MessagePlatform.MESSENGER && !hasContacts,
                )
              if (!voiceOk) {
                "নিরাপত্তা গার্ড: ভয়েস-লক যাচাই ব্যর্থ হওয়ায় মেসেজ ড্রাফট স্থগিত আছে।"
              } else {
                "\"${msgReq.rawTarget}\"-এর জন্য ${msgReq.platform.labelBn} মেসেজ প্রিভিউ খোলা হয়েছে। পাঠানোর আগে Confirm চাপুন।"
              }
            }
            !stageCheck.allowed && policy is VisionPolicyResult.NeedsDraftConfirmation ->
              "${policy.promptBn} (${stageCheck.messageBn})"
            !stageCheck.allowed -> {
              appendLiveLog(stageCheck.messageBn)
              rishaLiveSessionRef?.returnToStandby(stageCheck.messageBn)
              return@LiveConversationSessionController
            }
            policy is VisionPolicyResult.UnsupportedOnCurrentPlatform -> policy.reasonBn
            else -> {
              val modePolicy = HangoutModeGate.policyFor(assistantMode)
              val utilityReq =
                if (modePolicy.allowDeviceActions) {
                  plan.utilityRequests.firstOrNull() ?: SystemUtilityActions.parseRequest(spokenText)
                } else {
                  null
                }
              val rawReply =
                if (utilityReq != null) {
                  SystemUtilityActions.execute(context.applicationContext, utilityReq)
                } else {
                  val kbText = CustomerSupportManager.loadKb(context.applicationContext)
                  val kbHit = CustomerSupportManager.findAnswerInKb(spokenText, kbText)
                  when {
                    CustomerSupportManager.isOrderIntent(spokenText) ->
                      "অর্ডার নিশ্চিত করতে আপনার নাম, ফোন নম্বর এবং ঠিকানা জানান, অথবা ড্যাশবোর্ডের Support কার্ড থেকে WhatsApp-এ পাঠান।"
                    kbHit != null -> kbHit
                    else ->
                      RishaLiveAssistantLogic.buildShortAssistantReply(
                        spokenText = spokenText,
                        parsed = parsed,
                        mood = nextMood,
                        step1Controller = step1Controller,
                      )
                  }
                }
              HangoutModeGate.trimToMaxSentences(rawReply, modePolicy.maxReplySentences)
            }
          }
        appendLiveLog("আপনি: $spokenText")
        appendLiveLog("উত্তর: $replyText")
        pushLog("LIVE", "আপনি", spokenText)
        pushLog("LIVE_REPLY", activeRole.banglaName, replyText)

        onSpeakReply(replyText)
        step2TtsManager.speakWithTone(
          message = replyText,
          config = moodConfig,
          pitchOverride = plan.ttsPitch,
          rateOverride = plan.ttsRate,
        )

        scope.launch {
          delay(RishaLiveAssistantLogic.estimateSpeakDelayMs(replyText))
          if (step1Guard.isStopped) return@launch
          val phoneBusy = VoiceCallControlManager.isPhoneCallAudioActive(context.applicationContext)
          if (phoneBusy) {
            liveCallPausedForPhone = true
            isLiveCallActive = false
            rishaLiveSessionRef?.returnToStandby("ফোন কল চলমান; লাইভ AI কল পজ করা হয়েছে।")
          } else if (isLiveCallActive && pendingCallConfirmation == null && liveCallTurnCount < 10) {
            liveCallTurnCount += 1
            rishaLiveSessionRef?.startLiveTurn(selectedLanguageTag)
          } else {
            if (liveCallTurnCount >= 10) isLiveCallActive = false
            OutsideActionHub.setListeningState(false, notifyListener = false)
            rishaLiveSessionRef?.markTurnCompleteToStandby("Standby · Tap Listen")
          }
        }
      },
      onStopAllVoiceAndActions = {
        handsFreeOn = false
        wakeListener.setEnabled(false)
        voiceCycleManager.stopAllVoice()
        voiceEngine.stopVoice()
        step2TtsManager.stopSpeaking()
      },
    )
  }
  LaunchedEffect(rishaLiveSession) { rishaLiveSessionRef = rishaLiveSession }

  var pendingBgVoiceStart by remember { mutableStateOf(false) }
  var pendingOutsideControlStart by remember { mutableStateOf(false) }
  var pendingLiveTurnStart by remember { mutableStateOf(false) }
  var pendingRishaLiveStart by remember { mutableStateOf(false) }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      results ->
      permissionItems = FeaturePermissionController.getAllStatuses(context)
      val micGranted = results[Manifest.permission.RECORD_AUDIO] == true
      if (micGranted) {
        if (pendingOutsideControlStart) {
          pendingOutsideControlStart = false
          DualOutsideControlService.start(context)
          pushLog("OUTSIDE", "সিস্টেম", "Outside Control নোটিফিকেশন বার চালু হয়েছে।")
          speak("আউটসাইড কন্ট্রোল চালু হয়েছে।")
        } else if (pendingRishaLiveStart) {
          pendingRishaLiveStart = false
          step1Guard.resume()
          isTerminated = false
          actionGuard.isKillSwitchEnabled = false
          ActionGuard.shared.resetKillSwitch()
          loopAndKillGuard.resetKillSwitch()
          coreSafetyGuard.deactivateKillSwitch()
          stepOneGuard.resumeSystem()
          OutsideControlBus.clearKillSwitch()
          OutsideSignalBus.clearKill()
          OutsideActionHub.clearKillForListen()
          ContinuousVoiceForegroundService.stopService(context)
          rishaLiveSession.startLiveTurn(selectedLanguageTag)
        } else if (pendingLiveTurnStart) {
          pendingLiveTurnStart = false
          ContinuousVoiceForegroundService.stopService(context)
          liveSessionController.startLiveTurn(languageTag = selectedLanguageTag)
        } else if (pendingBgVoiceStart) {
          pendingBgVoiceStart = false
          handsFreeOn = false
          wakeListener.setEnabled(false)
          voiceCycleManager.stopAllVoice()
          ContinuousVoiceForegroundService.startService(context)
          speak("ব্যাকগ্রাউন্ড ভয়েস সার্ভিস চালু হয়েছে।")
        } else {
          ContinuousVoiceForegroundService.stopService(context)
          handsFreeOn = false
          wakeListener.setEnabled(false)
          voiceCycleManager.startListening(roleName = activeRole.banglaName)
        }
      } else {
        pendingBgVoiceStart = false
        pendingOutsideControlStart = false
        pendingLiveTurnStart = false
        pendingRishaLiveStart = false
        handsFreeStatus = "মাইক্রোফোন পারমিশন দেওয়া হয়নি।"
        appendLiveLog("মাইক্রোফোন অনুমতি না থাকায় ভয়েস চালু করা যায়নি।")
        speak("মাইক্রোফোন পারমিশন ছাড়া ভয়েস কন্ট্রোল চালু হবে না।")
      }
    }

  LaunchedEffect(Unit) {
    ContinuousVoiceForegroundService.recognizedCommands.collect { spoken ->
      handleCommand(spoken)
    }
  }

  DisposableEffect(Unit) {
    val handleOutsideListen: () -> Unit = {
      isTerminated = false
      actionGuard.isKillSwitchEnabled = false
      ActionGuard.shared.resetKillSwitch()
      loopAndKillGuard.resetKillSwitch()
      coreSafetyGuard.deactivateKillSwitch()
      stepOneGuard.resumeSystem()
      step1Guard.resume()
      handsFreeOn = false
      wakeListener.setEnabled(false)
      voiceCycleManager.stopAllVoice()
      val micOk =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      if (!micOk) {
        pendingRishaLiveStart = true
        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
      } else {
        OutsideActionHub.setListeningState(true, notifyListener = false)
        rishaLiveSession.startLiveTurn(selectedLanguageTag)
      }
      pushLog("OUTSIDE_LISTEN", "সিস্টেম", "Outside Control থেকে ভয়েস লিসেনিং চালু।")
    }
    val handleOutsideKill: () -> Unit = {
      isTerminated = true
      actionGuard.isKillSwitchEnabled = true
      ActionGuard.shared.engageKillSwitch("Outside control kill switch")
      loopAndKillGuard.tripKillSwitch()
      coreSafetyGuard.activateKillSwitch()
      stepOneGuard.tripKillSwitch()
      step1Guard.tripKillSwitch()
      handsFreeOn = false
      wakeListener.setEnabled(false)
      voiceCycleManager.stopAllVoice()
      liveSessionController.killLiveImmediately()
      rishaLiveSession.killLiveImmediately("বাইরের Stop / Kill চাপায় সব কাজ সাথে সাথে বন্ধ।")
      step2TtsManager.stopSpeaking()
      ContinuousVoiceForegroundService.stopService(context)
      voiceEngine.stopVoice()
      appendLiveLog("বাইরের Stop / Kill চালু হয়েছে।")
      pushLog("OUTSIDE_KILL", "গার্ড", "Outside Kill Switch চালু — সব অ্যাকশন বন্ধ।")
    }
    OutsideControlBus.onListenRequested = handleOutsideListen
    OutsideControlBus.onKillSwitchTriggered = handleOutsideKill
    OutsideSignalBus.onTriggerListen = handleOutsideListen
    OutsideSignalBus.onTriggerKill = handleOutsideKill
    OutsideActionHub.onListenTriggered = handleOutsideListen
    OutsideActionHub.onKillTriggered = handleOutsideKill
    onDispose {
      OutsideControlBus.onListenRequested = null
      OutsideControlBus.onKillSwitchTriggered = null
      OutsideSignalBus.onTriggerListen = null
      OutsideSignalBus.onTriggerKill = null
      OutsideActionHub.onListenTriggered = null
      OutsideActionHub.onKillTriggered = null
      wakeListener.setEnabled(false)
      voiceCycleManager.release()
      liveSessionController.destroy()
      rishaLiveSession.destroy()
      step2TtsManager.release()
      ambiencePlayer.stop()
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        AppTab.entries.filter { it != AppTab.CHAT }.forEach { tab ->
          NavigationBarItem(
            selected = selectedTab == tab,
            onClick = {
              selectedTab = tab
              if (tab != AppTab.HANDS_FREE) showSystemOverview = false
            },
            icon = { Icon(tab.icon, contentDescription = tab.title) },
            label = { Text(tab.title) },
            modifier = Modifier.testTag(tab.testTag),
          )
        }
      }
    },
  ) { pad ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surface,
              )
            )
          )
          .padding(pad),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
        val activeRestoreBanner = pendingRestoreBanner
        if (activeRestoreBanner != null) {
          CloudSettingsRestoredBanner(
            changedLabels = activeRestoreBanner.changedLabelsBn,
            onKeep = { pendingRestoreBanner = null },
            onUndo = {
              val prev = activeRestoreBanner.previous
              applySettingsSnapshot(prev)
              pendingRestoreBanner = null
              cloudSyncViewModel?.pushPreferencesSnapshot(appPrefs, prev.darkTheme)
              pushLog("CLOUD_SYNC", "সিস্টেম", "ক্লাউড রিস্টোর বাতিল করে আগের লোকাল সেটিংস ফিরিয়ে আনা হয়েছে।")
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (selectedTab) {
          AppTab.HANDS_FREE -> {
            val hasMicPermission =
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            val modeBadge =
              when {
                isTerminated ||
                  actionGuard.isKillSwitchEnabled ||
                  loopAndKillGuard.isStopped ||
                  coreSafetyGuard.isKillSwitchActive ||
                  stepOneGuard.isKilled -> ScreenModeBadge.PAUSED
                isSpeaking || voiceTurnUi.isThinking -> ScreenModeBadge.EXECUTING
                voiceTurnUi.isListening || handsFreeOn || bgVoiceServiceRunning ->
                  ScreenModeBadge.LISTENING
                else -> ScreenModeBadge.IDLE
              }
            val recentActions =
              logs.map {
                ShortActionEntry(
                  title = "${it.sender} [${it.tag}]",
                  detail = it.message,
                )
              }
            val missingPermissionText =
              when {
                !hasMicPermission -> "ভয়েস কন্ট্রোলের জন্য মাইক্রোফোন পারমিশন চালু নেই"
                !serviceConnected -> "স্ক্রিন কন্ট্রোলের জন্য Accessibility Service চালু করুন"
                else -> null
              }
            val resolvedStatusHint =
              when {
                modeBadge == ScreenModeBadge.PAUSED ->
                  "Kill Switch চালু — Resume করতে 'আবার চালু' বলুন বা Dashboard খুলুন"
                voiceTurnUi.isListening -> "শুনছে... সরাসরি আপনার কমান্ড বা প্রশ্ন বলুন"
                voiceTurnUi.isThinking -> "চিন্তা করছে / প্রক্রিয়া চলছে..."
                !voiceTurnUi.errorText.isNullOrBlank() -> voiceTurnUi.errorText!!
                outsideControlState.isServiceRunning && !handsFreeOn ->
                  "Outside Control চালু: ${outsideControlState.statusText}"
                bgVoiceServiceRunning && !handsFreeOn ->
                  "ব্যাকগ্রাউন্ড ভয়েস সার্ভিস চালু আছে..."
                else -> handsFreeStatus
              }
            val isAnyKilled =
              isTerminated ||
                actionGuard.isKillSwitchEnabled ||
                loopAndKillGuard.isStopped ||
                coreSafetyGuard.isKillSwitchActive ||
                stepOneGuard.isKilled
            val buttonState =
              VoiceButtonUiState(
                canListen = hasMicPermission && !isAnyKilled,
                disabledReason =
                  when {
                    !hasMicPermission -> "মাইক্রোফোন পারমিশন চালু নেই"
                    isAnyKilled -> "Kill Switch চালু — Resume করুন"
                    else -> null
                  },
                isListening =
                  voiceTurnUi.isListening ||
                    handsFreeOn ||
                    bgVoiceServiceRunning ||
                    outsideControlState.isListening ||
                    dualOutsideState.isListening,
                isBusyExecuting = isSpeaking || voiceTurnUi.isThinking,
                hasActiveBackgroundOrAction =
                  voiceTurnUi.isListening ||
                    voiceTurnUi.isThinking ||
                    handsFreeOn ||
                    bgVoiceServiceRunning ||
                    outsideControlState.isServiceRunning ||
                    dualOutsideState.isServiceRunning ||
                    isSpeaking,
                isKilled = isAnyKilled,
                hasPendingConfirm = pendingConfirm != null,
                isConfirmSubmitting = isConfirmSubmitting,
                isOutsideControlActive =
                  outsideControlState.isServiceRunning || dualOutsideState.isServiceRunning,
                hasPermissionIssue = !hasMicPermission || !serviceConnected,
              )
            val displayTranscript =
              if (voiceTurnUi.isListening && voiceTurnUi.heardText.isNotBlank()) {
                voiceTurnUi.heardText
              } else {
                latestTranscript
              }
            val outsideActive =
              outsideControlState.isServiceRunning ||
                outsideStep3State.running ||
                dualOutsideState.isServiceRunning
            if (showSystemOverview) {
              val hasNotifPerm =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                  ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                  ) == PackageManager.PERMISSION_GRANTED
              val missingOverviewItems = buildList {
                if (!hasMicPermission) {
                  add(
                    "মাইক্রোফোন (RECORD_AUDIO) অনুমতি চালু নেই" to
                      {
                        pendingBgVoiceStart = false
                        permissionLauncher.launch(
                          arrayOf(
                            Manifest.permission.RECORD_AUDIO,
                            Manifest.permission.READ_CONTACTS,
                          )
                        )
                      }
                  )
                }
                if (!serviceConnected) {
                  add(
                    "স্ক্রিন কন্ট্রোলের জন্য Accessibility Service বন্ধ আছে" to
                      {
                        context.startActivity(
                          Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                      }
                  )
                }
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  add(
                    "নোটিফিকেশন কন্ট্রোলের জন্য POST_NOTIFICATIONS অনুমতি বাকি" to
                      {
                        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                      }
                  )
                }
              }
              val micLabelNow =
                when {
                  isAnyKilled -> "Paused (Kill Switch)"
                  buttonState.isListening -> "Listening"
                  buttonState.isBusyExecuting -> "Processing / Speaking"
                  else -> "Standby"
                }
              SystemOverviewPanel(
                overview =
                  SystemOverviewState(
                    micModeLabel = "Always-on Mic: OFF (On-Demand Trigger)",
                    micCurrentState = micLabelNow,
                    insideReady = hasMicPermission && !isAnyKilled,
                    outsideServiceRunning = outsideActive,
                    outsideTriggersReady = outsideActive && hasNotifPerm,
                    killSwitchActive = isAnyKilled,
                    activeMoodLabel = currentMood.label,
                    voiceProfileLabel =
                      if (activeRole.isFemale) "মেয়ে ভয়েস (${activeRole.banglaName})"
                      else "ছেলে ভয়েস (${activeRole.banglaName})",
                    recentSummary = logs.map { "${it.sender}: ${it.message}" },
                    missingItems = missingOverviewItems,
                  ),
                onCloseOverview = { showSystemOverview = false },
              )
            } else {
              TopToBottomAssistantScreen(
                modeBadge = modeBadge,
                characterLabel = activeRole.banglaName,
                characterActivityText =
                  when (modeBadge) {
                    ScreenModeBadge.LISTENING -> "শুনছে"
                    ScreenModeBadge.EXECUTING ->
                      if (voiceTurnUi.isThinking) "ভাবছে" else "কথা বলছে"
                    ScreenModeBadge.PAUSED -> "বিরতি / বন্ধ"
                    ScreenModeBadge.IDLE -> currentMood.label
                  },
                statusHintLine = resolvedStatusHint,
                liveTranscript = displayTranscript,
                recentActions = recentActions,
                missingPermissionText = missingPermissionText,
                onFixPermissionClick = {
                  if (!hasMicPermission) {
                    pendingBgVoiceStart = false
                    permissionLauncher.launch(
                      arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS)
                    )
                  } else {
                    context.startActivity(
                      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }
                },
                onOpenHistoryClick = { selectedTab = AppTab.CHAT },
                onOpenSettingsClick = { selectedTab = AppTab.SETTINGS },
                onMicClick = {
                  if (voiceTurnUi.isListening || handsFreeOn) {
                    handsFreeOn = false
                    wakeListener.setEnabled(false)
                    voiceCycleManager.stopAllVoice()
                  } else if (hasMicPermission) {
                    isTerminated = false
                    actionGuard.isKillSwitchEnabled = false
                    ActionGuard.shared.resetKillSwitch()
                    loopAndKillGuard.resetKillSwitch()
                    coreSafetyGuard.deactivateKillSwitch()
                    stepOneGuard.resumeSystem()
                    OutsideControlBus.clearKillSwitch()
                    OutsideSignalBus.clearKill()
                    OutsideActionHub.clearKillForListen()
                    ContinuousVoiceForegroundService.stopService(context)
                    handsFreeOn = false
                    wakeListener.setEnabled(false)
                    voiceCycleManager.startListening(roleName = activeRole.banglaName)
                  } else {
                    pendingBgVoiceStart = false
                    permissionLauncher.launch(
                      arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS)
                    )
                  }
                },
                onKillSwitchClick = {
                  isTerminated = true
                  actionGuard.isKillSwitchEnabled = true
                  ActionGuard.shared.engageKillSwitch("Home kill switch button")
                  loopAndKillGuard.tripKillSwitch()
                  coreSafetyGuard.activateKillSwitch()
                  stepOneGuard.tripKillSwitch()
                  step1Guard.tripKillSwitch()
                  handsFreeOn = false
                  wakeListener.setEnabled(false)
                  voiceCycleManager.stopAllVoice()
                  liveSessionController.killLiveImmediately()
                  rishaLiveSession.killLiveImmediately()
                  step2TtsManager.stopSpeaking()
                  ContinuousVoiceForegroundService.stopService(context)
                  OutsideControlBus.triggerKillSwitch()
                  OutsideSignalBus.triggerKill()
                  OutsideActionHub.tripKillSwitch()
                  voiceEngine.stopVoice()
                  pushLog("TERMINATE", "সিস্টেম", "Kill Switch সক্রিয় করা হয়েছে।")
                },
                voiceButtonState = buttonState,
                onOpenOverviewClick = { showSystemOverview = true },
                clarityStatusUi =
                  StatusClarityMapper.resolve(
                    hasMicPermission = hasMicPermission,
                    hasAccessibility = serviceConnected,
                    outsideServiceRunning = outsideActive,
                    isListening = buttonState.isListening,
                    isKilledBySwitch = isAnyKilled,
                  ).let { mapped ->
                    if (!hasMicPermission || !serviceConnected) {
                      mapped.copy(
                        onFixIssueClick = {
                          if (!hasMicPermission) {
                            pendingBgVoiceStart = false
                            permissionLauncher.launch(
                              arrayOf(
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.READ_CONTACTS,
                              )
                            )
                          } else {
                            context.startActivity(
                              Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                          }
                        }
                      )
                    } else {
                      mapped
                    }
                  },
              onConfirmPendingClick = {
                val reqToRun = pendingConfirm
                if (reqToRun != null && !isConfirmSubmitting) {
                  isConfirmSubmitting = true
                  val dec = actionGuard.approve(reqToRun)
                  pendingConfirm = null
                  if (dec is MasterGuardDecision.Allow) {
                    val out = executeApprovedRequest(reqToRun)
                    pushLog("APPROVED", activeRole.banglaName, out)
                    speak(out)
                  }
                  isConfirmSubmitting = false
                }
              },
              onCancelPendingClick = {
                pendingConfirm = null
                isConfirmSubmitting = false
                val msg = "অ্যাকশন বাতিল করা হয়েছে।"
                pushLog("CANCELLED", activeRole.banglaName, msg)
                speak(msg)
              },
            )
            }
          }

          AppTab.LIVE -> {
            val hasMicPermForLive =
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            val outsideRunning =
              dualOutsideState.isServiceRunning || outsideControlState.isServiceRunning
            val onLiveListen: () -> Unit = {
              if (!hasMicPermForLive) {
                pendingRishaLiveStart = true
                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
              } else if (VoiceCallControlManager.isPhoneCallAudioActive(context.applicationContext)) {
                liveCallPausedForPhone = true
                isLiveCallActive = false
                val msg = "ফোন কল চালু থাকায় মাইক্রোফোন সংঘর্ষ এড়াতে লাইভ AI পজ রাখা হয়েছে।"
                appendLiveLog(msg)
                rishaLiveSession.returnToStandby(msg)
              } else {
                liveCallPausedForPhone = false
                // কথা বলার মাঝখানে চাপলে সাথে সাথে TTS থামিয়ে ইন্টারাপ্ট লিসেনিং
                if (liveAvatarState == AvatarState.SPEAKING) {
                  step2TtsManager.stopSpeaking()
                  appendLiveLog("ইন্টারাপ্ট: Elena / Ethan-এর কথা থামিয়ে আপনার কথা শোনা হচ্ছে।")
                }
                step1Guard.resume()
                isTerminated = false
                actionGuard.isKillSwitchEnabled = false
                ActionGuard.shared.resetKillSwitch()
                loopAndKillGuard.resetKillSwitch()
                coreSafetyGuard.deactivateKillSwitch()
                stepOneGuard.resumeSystem()
                OutsideControlBus.clearKillSwitch()
                OutsideSignalBus.clearKill()
                OutsideActionHub.clearKillForListen()
                OutsideActionHub.setListeningState(true, notifyListener = false)
                ContinuousVoiceForegroundService.stopService(context)
                rishaLiveSession.startLiveTurn(selectedLanguageTag)
              }
            }
            val onToggleLiveCall: () -> Unit = {
              if (isLiveCallActive) {
                isLiveCallActive = false
                liveCallTurnCount = 0
                step2TtsManager.stopSpeaking()
                ContinuousVoiceForegroundService.stopService(context)
                rishaLiveSession.returnToStandby("লাইভ ভয়েস কল শেষ; Standby-তে ফেরা হয়েছে।")
                appendLiveLog("লাইভ ভয়েস কল বন্ধ করা হয়েছে।")
              } else if (!hasMicPermForLive) {
                pendingRishaLiveStart = true
                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
              } else if (VoiceCallControlManager.isPhoneCallAudioActive(context.applicationContext)) {
                liveCallPausedForPhone = true
                val msg = "এখন ফোন কল চলছে—কল শেষে লাইভ AI কল শুরু করুন।"
                appendLiveLog(msg)
              } else {
                liveCallPausedForPhone = false
                isLiveCallActive = true
                liveCallTurnCount = 0
                appendLiveLog("হ্যান্ডস-ফ্রি লাইভ ভয়েস কল চালু হয়েছে (ইন্টারাপ্ট ও অটো-টার্ন সক্রিয়)।")
                onLiveListen()
              }
            }
            val onLiveKill: () -> Unit = {
              isLiveCallActive = false
              liveCallPausedForPhone = false
              liveCallTurnCount = 0
              step1Guard.tripKillSwitch()
              isTerminated = true
              actionGuard.isKillSwitchEnabled = true
              ActionGuard.shared.engageKillSwitch("Live assistant kill switch")
              loopAndKillGuard.tripKillSwitch()
              coreSafetyGuard.activateKillSwitch()
              stepOneGuard.tripKillSwitch()
              OutsideControlBus.triggerKillSwitch()
              OutsideSignalBus.triggerKill()
              OutsideActionHub.tripKillSwitch()
              step2TtsManager.stopSpeaking()
              voiceEngine.stopVoice()
              ContinuousVoiceForegroundService.stopService(context)
              rishaLiveSession.killLiveImmediately(
                "Kill Switch চালু — ০ দেরিতে সব কাজ ও ভয়েস বন্ধ।"
              )
              appendLiveLog("Kill Switch: সব অ্যাকশন ও লিসেনিং সাথে সাথে বন্ধ।")
              pushLog("TERMINATE", "গার্ড", "Kill Switch চালু: সব অ্যাকশন ও লিসেনিং বন্ধ।")
            }

            if (useOrbLayout) {
              BackHandler { useOrbLayout = false }
              val orbFeed =
                liveAssistantLogs.map { entry ->
                  when {
                    entry.startsWith("আপনি:") -> "আপনি" to entry.removePrefix("আপনি:").trim()
                    entry.startsWith("উত্তর:") ->
                      activeRole.banglaName to entry.removePrefix("উত্তর:").trim()
                    else -> "সিস্টেম" to entry
                  }
                }
              RishaOrbLayout(
                avatarState = liveAvatarState,
                standbyBadge =
                  "${liveAvatarState.label} • Outside: ${if (outsideRunning) "ON" else "OFF"} • ${moodConfig.voiceProfile.labelBn}",
                feedItems = orbFeed,
                onOpenSettings = { selectedTab = AppTab.SETTINGS },
                onQuickDraftEmail = {
                  commandText = "ইমেইল ড্রাফট: "
                  appendLiveLog("ইমেইল ড্রাফট মোড চালু — পাঠানোর আগে Confirm আবশ্যক।")
                  selectedTab = AppTab.CHAT
                },
                onQuickAlarmPanel = {
                  val alarmShown =
                    runCatching {
                        context.startActivity(
                          Intent(AlarmClock.ACTION_SHOW_ALARMS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                      }
                      .isSuccess
                  val msg =
                    if (alarmShown) "অ্যালার্ম অ্যাপ খুলে দেওয়া হয়েছে।"
                    else SystemControlActions.openWifiPanel(context.applicationContext)
                  appendLiveLog(msg)
                  pushLog("UTILITY", "সিস্টেম", msg)
                },
                onOrbListenClick = onLiveListen,
                onKillClick = onLiveKill,
                onSwitchToPanelView = { useOrbLayout = false },
                onSendTextCommand = { typed ->
                  appendLiveLog("আপনি: $typed")
                  val typedMsgReq = SmartMessagingManager.parseMessageCommand(typed)
                  val typedCallReq = VoiceCallControlManager.parseCallCommand(typed)
                  when {
                    typedMsgReq != null -> {
                      val (voiceOk, voiceNote) = voiceGuard.verify()
                      val hasContacts =
                        VoiceCallControlManager.hasContactsPermission(context.applicationContext)
                      val candidates =
                        if (typedMsgReq.platform != MessagePlatform.MESSENGER && hasContacts) {
                          VoiceCallControlManager.lookupMatchingContacts(
                            context.applicationContext,
                            typedMsgReq.rawTarget,
                          )
                        } else emptyList()
                      pendingMessageConfirmation =
                        PendingMessageConfirmation(
                          platform = typedMsgReq.platform,
                          targetQuery = typedMsgReq.rawTarget,
                          bodyText = typedMsgReq.bodyText,
                          candidates = candidates,
                          voiceVerified = voiceOk,
                          voiceNoteBn = voiceNote,
                          missingContactsPermission =
                            typedMsgReq.platform != MessagePlatform.MESSENGER && !hasContacts,
                        )
                      appendLiveLog("উত্তর: ${typedMsgReq.platform.labelBn} মেসেজ প্রিভিউ খোলা হয়েছে।")
                    }
                    typedCallReq?.type == CallIntentType.OUTBOUND_DIAL ||
                      typedCallReq?.type == CallIntentType.WHATSAPP_CALL -> {
                      val (voiceOk, voiceNote) = voiceGuard.verify()
                      val hasContacts =
                        VoiceCallControlManager.hasContactsPermission(context.applicationContext)
                      val candidates =
                        if (hasContacts) {
                          VoiceCallControlManager.lookupMatchingContacts(
                            context.applicationContext,
                            typedCallReq.rawTarget,
                          )
                        } else emptyList()
                      pendingCallConfirmation =
                        PendingCallConfirmation(
                          query = typedCallReq.rawTarget,
                          candidates = candidates,
                          useSpeaker = typedCallReq.useSpeaker,
                          isWhatsApp = typedCallReq.type == CallIntentType.WHATSAPP_CALL,
                          voiceVerified = voiceOk,
                          voiceNoteBn = voiceNote,
                          missingContactsPermission = !hasContacts,
                        )
                      appendLiveLog("উত্তর: কল নিশ্চিতকরণ ডায়ালগ খোলা হয়েছে।")
                    }
                    else -> {
                      scope.launch {
                        val isRepeated =
                          typed.trim().equals(lastUserPromptText.trim(), ignoreCase = true)
                        lastUserPromptText = typed
                        val detected =
                          RisaEmotionEngine.detectEmotion(
                            context = context.applicationContext,
                            rawText = typed,
                            repeatedQuestion = isRepeated,
                          )
                        currentEmotion = detected
                        val batteryPct = RisaEmotionEngine.readBatteryPercent(context.applicationContext)
                        val emotionDirective =
                          RisaEmotionEngine.buildSystemEmotionDirective(detected, batteryPct)
                        val memorySummary =
                          listOfNotNull(
                              "চরিত্র: ${activeRole.banglaName}",
                              appPrefs.buildMemorySummary().takeIf { it.isNotBlank() },
                            )
                            .joinToString(" | ")
                        val aiResult =
                          runCatching {
                            firebaseAiAssistant.streamReply(
                              userMessage =
                                "$emotionDirective\nতুমি ${activeRole.banglaName}। বাংলা, ইংরেজি বা বাংলিশে করা প্রশ্নের পরিষ্কার, ব্যবহারযোগ্য উত্তর দাও: $typed",
                              persona =
                                if (activeRole == CharacterRole.RISHA) AgentPersona.CUTE_ROMANTIC
                                else AgentPersona.CALM_STRATEGIST,
                              userName = memUserName,
                              pinnedMemory = memorySummary,
                              currentPackage = null,
                              onPartialText = {},
                            )
                          }
                        val reply = aiResult.getOrNull()?.takeIf { it.isNotBlank() }
                        if (reply != null) {
                          appendLiveLog("উত্তর: $reply")
                          pushLog("CHAT_AI", activeRole.banglaName, reply)
                        } else {
                          handleCommand(typed)
                          val fallback = logs.lastOrNull()?.message.orEmpty()
                          if (fallback.isNotBlank()) appendLiveLog("উত্তর: $fallback")
                        }
                      }
                    }
                  }
                },
                savedNotes = savedNotes,
                onAddNote = { note ->
                  val updated = (savedNotes + note).takeLast(30)
                  savedNotes = updated
                  appPrefs.saveNotes(updated)
                  cloudSyncViewModel?.addNote(note)
                },
                onDeleteNote = { note ->
                  val updated = savedNotes.filterNot { it == note }
                  savedNotes = updated
                  appPrefs.saveNotes(updated)
                  cloudSyncViewModel?.deleteNoteByContent(note)
                },
                onPhotoPicked = { label ->
                  val msg = "ছবি যুক্ত হয়েছে ($label)।"
                  appendLiveLog(msg)
                  pushLog("MEDIA", "সিস্টেম", msg)
                },
                isLiveCallActive = isLiveCallActive,
                isLiveCallPausedForPhone = liveCallPausedForPhone,
                onToggleLiveCall = onToggleLiveCall,
                onCopyMessage = { text ->
                  val ok = SmartMessagingManager.copyToClipboard(context, "Elena Reply", text)
                  appendLiveLog(if (ok) "ক্লিপবোর্ডে কপি করা হয়েছে।" else "কপি করা যায়নি।")
                },
                onShareMessage = { text ->
                  SmartMessagingManager.sharePlainText(context, "শেয়ার করুন", text)
                },
                onOpenSmartReply = {
                  smartReplySuggestions = emptyList()
                  showSmartReplySheet = true
                },
                onPolishDictation = { raw, onPolished ->
                  scope.launch {
                    val aiPolish =
                      runCatching {
                        firebaseAiAssistant.streamReply(
                          userMessage = SmartMessagingManager.buildDictationPolishPrompt(raw),
                          persona = AgentPersona.CALM_STRATEGIST,
                          userName = memUserName,
                          pinnedMemory = appPrefs.buildMemorySummary(),
                          currentPackage = null,
                          onPartialText = {},
                        )
                      }
                    val polished =
                      aiPolish.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
                        ?: SmartMessagingManager.localPolishFallback(raw)
                    onPolished(polished)
                    appendLiveLog("ডিকটেশন লেখা গুছিয়ে দেওয়া হয়েছে।")
                  }
                },
                micRmsDb = liveAssistantUi.micRmsDb,
                onAnalyzePhotoUri = { uri ->
                  appendLiveLog("ছবি বিশ্লেষণ (Vision / OCR) চলছে...")
                  scope.launch {
                    val visionReply =
                      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                          context.contentResolver.openInputStream(uri)?.use { stream ->
                            val rawBitmap = android.graphics.BitmapFactory.decodeStream(stream)
                            if (rawBitmap != null) {
                              val maxSide = 1024
                              val scaled =
                                if (rawBitmap.width > maxSide || rawBitmap.height > maxSide) {
                                  val ratio =
                                    minOf(
                                      maxSide.toFloat() / rawBitmap.width,
                                      maxSide.toFloat() / rawBitmap.height,
                                    )
                                  android.graphics.Bitmap.createScaledBitmap(
                                    rawBitmap,
                                    (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                                    (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                                    true,
                                  )
                                } else rawBitmap
                              firebaseAiAssistant.analyzeImage(scaled)
                            } else {
                              ""
                            }
                          }.orEmpty()
                        }
                      }
                    val textOut =
                      visionReply.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "ছবিটি পড়া গেছে, তবে এখন অনলাইন Vision/OCR সংযোগ পাওয়া যায়নি।"
                    appendLiveLog("উত্তর: $textOut")
                    pushLog("VISION", activeRole.banglaName, textOut)
                  }
                },
                onPickPdfDocument = { uri, label ->
                  scope.launch {
                    val previewText =
                      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val mime = context.contentResolver.getType(uri).orEmpty()
                        if (mime.startsWith("text/")) {
                          runCatching {
                              context.contentResolver
                                .openInputStream(uri)
                                ?.bufferedReader()
                                ?.use { it.readText() }
                                ?.take(1_200)
                                .orEmpty()
                            }
                            .getOrDefault("")
                        } else ""
                      }
                    if (previewText.isNotBlank()) {
                      val aiSum =
                        runCatching {
                          firebaseAiAssistant.streamReply(
                            userMessage = "নিচের ডকুমেন্টটি বাংলায় ৩-৪ লাইনে সংক্ষেপে বুঝিয়ে দাও:\n$previewText",
                            persona = AgentPersona.CALM_STRATEGIST,
                            userName = memUserName,
                            pinnedMemory = appPrefs.buildMemorySummary(),
                            currentPackage = null,
                            onPartialText = {},
                          )
                        }
                      val out =
                        aiSum.getOrNull()?.takeIf { it.isNotBlank() }
                          ?: "ফাইল ($label) পড়া হয়েছে, সংক্ষিপ্তসার: ${previewText.take(200)}"
                      appendLiveLog("উত্তর: $out")
                      pushLog("DOC", activeRole.banglaName, out)
                    } else {
                      val note =
                        "PDF ফাইল নির্বাচন হয়েছে ($label)। পূর্ণ PDF OCR ও বিশ্লেষণের জন্য আলাদা সার্ভার/ডেস্কটপ পার্সার প্রয়োজন।"
                      appendLiveLog("উত্তর: $note")
                      pushLog("DOC", "সিস্টেম", note)
                    }
                  }
                },
                isEthanProfile = !activeRole.isFemale,
              )
            } else {
              val recentGateLines =
                logs
                  .filter {
                    it.tag in
                      setOf(
                        "TERMINATE",
                        "VOICE_LOCK",
                        "BLOCK",
                        "GUARD",
                        "SECURITY",
                        "CALL",
                        "MSG",
                        "CONFIRM",
                        "APPROVED",
                        "OUTSIDE_KILL",
                        "CALL_GUARD",
                        "SAFETY",
                      )
                  }
                  .takeLast(10)
                  .map { "[${it.tag}] ${it.sender}: ${it.message}" }
              val cloudAuditDocs =
                (cloudAuditEventsState as? CloudUiState.Success)?.data.orEmpty()
              val cloudAuditLines =
                cloudAuditDocs
                  .asReversed()
                  .map { doc -> doc.summary.trim() }
                  .filter { it.isNotEmpty() }
              val mergedAuditLogs =
                (cloudAuditLines + liveAssistantLogs + recentGateLines).distinct().takeLast(36)

              val enrollDocForGate = (voiceEnrollmentState as? CloudUiState.Success)?.data
              val isKillActive =
                isTerminated ||
                  coreSafetyGuard.isKillSwitchActive ||
                  loopAndKillGuard.isStopped ||
                  stepOneGuard.isKilled
              val syncedVerification = verificationSyncStatus as? VerificationSyncStatus.Synced
              val nowMsGate = System.currentTimeMillis()
              val voiceLockTtlMs = voiceLockTtlMinutes * 60_000L
              val voiceLockTtlLabel =
                if (voiceLockTtlMinutes == 0) "প্রতিবার" else "${voiceLockTtlMinutes}m"
              val isVoiceLockedOut =
                syncedVerification != null && syncedVerification.payload.lockoutUntilMs > nowMsGate
              val isVoiceSessionVerified =
                voiceLockTtlMs > 0L &&
                  syncedVerification != null &&
                  syncedVerification.payload.verified &&
                  (nowMsGate - syncedVerification.payload.lastVerifiedAtMs) in
                    0L..voiceLockTtlMs

              val activePendingLock = pendingVoiceLock
              val (securityGateBadgeText, isSecurityGateAlert) =
                when {
                  isKillActive -> "Kill Switch সক্রিয় — সব অ্যাকশন বন্ধ (0ms Stop)" to true
                  verificationSyncStatus is VerificationSyncStatus.KeyUnavailable ->
                    "Key Rotation প্রয়োজন — অন্য ডিভাইসের কী শনাক্ত হয়েছে" to true
                  isVoiceLockedOut -> "Voice Lock লকড — অতিরিক্ত ভুল চেষ্টার কারণে সাময়িক ব্লক" to true
                  activePendingLock != null ->
                    "Voice Lock যাচাই অপেক্ষমাণ (${activePendingLock.first.action.techLabelEn})" to true
                  enrollDocForGate != null && enrollDocForGate.sampleCount > 0L && !isVoiceSessionVerified ->
                    "Voice Lock সক্রিয় ($voiceLockTtlLabel) — Call / SMS / Settings-এ যাচাই আবশ্যক" to false
                  isVoiceSessionVerified ->
                    "Verified Session ($voiceLockTtlLabel • AES-256-GCM • rev #${syncedVerification.revision})" to false
                  else -> "Safe Guard সক্রিয় — উচ্চ ঝুঁকির কাজে কনফার্মেশন চালু" to false
                }

              RishaLiveAssistantScreen(
                liveUi = liveAssistantUi,
                avatarState = liveAvatarState,
                moodConfig = moodConfig,
                outsideRunning = outsideRunning,
                hasMicPermission = hasMicPermForLive,
                hasNotifPermission = hasNotifPermissionLive,
                canDrawOverlay = canDrawOverlayLive,
                logs = mergedAuditLogs,
                securityGateBadgeText = securityGateBadgeText,
                isSecurityGateAlert = isSecurityGateAlert,
                cloudAuditCount = cloudAuditDocs.size,
                onToggleOutsideService = {
                  if (outsideRunning) {
                    DualOutsideControlService.stop(context.applicationContext)
                    appendLiveLog("Outside Service বন্ধ করা হয়েছে।")
                    pushLog("OUTSIDE", "সিস্টেম", "Outside Service বন্ধ করা হয়েছে।")
                  } else {
                    if (
                      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !hasNotifPermissionLive
                    ) {
                      notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    DualOutsideControlService.start(context.applicationContext)
                    canDrawOverlayLive = OutsidePermissionHelper.canDrawOverlay(context)
                    val msg =
                      if (canDrawOverlayLive)
                        "Outside Service (Notification + Floating) চালু হয়েছে।"
                      else
                        "Outside Service (Notification ট্রিগার) চালু হয়েছে; ওভারলে অনুমতি ছাড়া ফ্লোটিং বাটন ফলব্যাকে আছে।"
                    appendLiveLog(msg)
                    pushLog("OUTSIDE", "সিস্টেম", msg)
                  }
                },
                onOpenOverlaySettings = {
                  OutsidePermissionHelper.openOverlaySettings(context.applicationContext)
                },
                onOpenNotifSettings = {
                  OutsidePermissionHelper.openAppNotificationSettings(context.applicationContext)
                },
                onToggleVoiceProfile = {
                  val nextRole =
                    if (activeRole == CharacterRole.RISHA) CharacterRole.RIHAD
                    else CharacterRole.RISHA
                  selectCharacterRole(nextRole)
                },
                onToggleMoodLock = {
                  moodConfig = moodConfig.copy(lockMood = !moodConfig.lockMood)
                },
                onListenClick = onLiveListen,
                onKillSwitchClick = onLiveKill,
                onSwitchToOrbView = { useOrbLayout = true },
                isLiveCallActive = isLiveCallActive,
                isLiveCallPausedForPhone = liveCallPausedForPhone,
                onToggleLiveCall = onToggleLiveCall,
                hasPendingConfirmation = pendingAutoCommandId != null,
                onConfirmClick = {
                  val cmdId = pendingAutoCommandId
                  if (cmdId != null) {
                    val note = autoFlowController.confirmAndOrganizeFiles(cmdId)
                    pendingAutoCommandId = null
                    lastAutoFlowNote = note
                    autoFlowState = autoFlowController.onScreenOpened()
                    appendLiveLog(note)
                    pushLog("AUTO_FLOW", "সিস্টেম", note)
                  }
                },
              )
            }
          }

          AppTab.CHAT -> {
            val hasMicPermForChat =
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            ChatTabContent(
              activeRole = activeRole,
              isSpeaking = isSpeaking,
              logs = logs,
              commandText = commandText,
              liveTurnState = liveTurnState,
              onSelectRole = selectCharacterRole,
              onCommandTextChange = { commandText = it },
              onSendCommand = {
                val text = commandText
                commandText = ""
                handleCommand(text)
              },
              onToggleLiveTurn = {
                if (
                  liveTurnState.phase == LiveSessionPhase.LIVE_LISTENING ||
                    liveTurnState.phase == LiveSessionPhase.LIVE_THINKING ||
                    liveTurnState.phase == LiveSessionPhase.LIVE_SPEAKING
                ) {
                  liveSessionController.returnToStandby("লাইভ টার্ন Standby-তে ফেরানো হয়েছে।")
                } else if (hasMicPermForChat) {
                  isTerminated = false
                  actionGuard.isKillSwitchEnabled = false
                  ActionGuard.shared.resetKillSwitch()
                  loopAndKillGuard.resetKillSwitch()
                  coreSafetyGuard.deactivateKillSwitch()
                  stepOneGuard.resumeSystem()
                  OutsideControlBus.clearKillSwitch()
                  OutsideSignalBus.clearKill()
                  OutsideActionHub.clearKillForListen()
                  ContinuousVoiceForegroundService.stopService(context)
                  liveSessionController.startLiveTurn(languageTag = selectedLanguageTag)
                } else {
                  pendingLiveTurnStart = true
                  permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                }
              },
              onKillLiveTurn = {
                liveSessionController.killLiveImmediately()
              },
            )
          }

          AppTab.DASHBOARD ->
            DashboardTabContent(
              voiceGuard = voiceGuard,
              serviceConnected = serviceConnected,
              bgVoiceServiceRunning = bgVoiceServiceRunning,
              outsideControlRunning =
                outsideControlState.isServiceRunning || dualOutsideState.isServiceRunning,
              outsideControlStatus =
                if (dualOutsideState.isServiceRunning) {
                  if (dualOutsideState.overlayVisible) "Notification + Floating Overlay চালু"
                  else "Notification Action চালু"
                } else {
                  outsideControlState.statusText
                },
              voiceScore = voiceScore,
              ownerPhrase = ownerPhrase,
              currentEmotion = currentEmotion,
              voiceProfile = moodConfig.voiceProfile,
              voiceSpeed = moodConfig.speechRateMultiplier,
              ambienceMode = ambienceMode,
              onPreviewVoice = previewCurrentVoice,
              autoFlowState = autoFlowState,
              activeTalkMode =
                when {
                  isLiveCallActive -> TalkMode.LIVE_CALL
                  assistantMode == AssistantMode.HANGOUT_CHAT -> TalkMode.HANGOUT_CHAT
                  else -> TalkMode.COMMAND_ONLY
                },
              talkTimeoutSecOverride =
                when {
                  isLiveCallActive -> liveCallTimeoutSec
                  assistantMode == AssistantMode.HANGOUT_CHAT -> hangoutTimeoutSec
                  else -> commandTimeoutSec
                },
              isLiveListening = liveAssistantUi.phase == LiveSessionPhase.LIVE_LISTENING,
              pendingAutoSummaryBn = safeVoiceExecutor.getPendingCommand()?.summaryBn,
              hasPendingAutoConfirmation = pendingAutoCommandId != null,
              lastAutoFlowNote = lastAutoFlowNote,
              lastPatchProposal = lastPatchProposal,
              onRescanAutoFlow = {
                autoFlowState = autoFlowController.onScreenOpened()
                lastAutoFlowNote = "রিড-অনলি স্ক্যান আপডেট হয়েছে।"
              },
              onRequestOrganizeAutoFlow = {
                val cmdId = "org_${System.currentTimeMillis()}"
                val nextState =
                  autoFlowController.onVoiceOrTextCommand(
                    rawText = "organize review files",
                    similarityScore = voiceScore,
                    isLiveSpeech = true,
                    isHangoutMode = assistantMode == AssistantMode.HANGOUT_CHAT,
                    risk = ActionRisk.HIGH,
                    commandId = cmdId,
                  )
                autoFlowState = nextState
                when (nextState) {
                  is AutoActionState.NeedsConfirmation -> {
                    pendingAutoCommandId = cmdId
                    lastAutoFlowNote = "ফাইল গোছাতে নিচের Confirm বাটনে চাপুন।"
                  }
                  is AutoActionState.Blocked -> {
                    pendingAutoCommandId = null
                    lastAutoFlowNote = nextState.reasonBn
                  }
                  else -> {
                    pendingAutoCommandId = null
                  }
                }
              },
              onConfirmAutoFlow = {
                val cmdId = pendingAutoCommandId
                if (cmdId != null) {
                  val note = autoFlowController.confirmAndOrganizeFiles(cmdId)
                  pendingAutoCommandId = null
                  lastAutoFlowNote = note
                  autoFlowState = autoFlowController.onScreenOpened()
                  pushLog("AUTO_FLOW", "সিস্টেম", note)
                }
              },
              onDashListenClick = {
                selectedTab = AppTab.HANDS_FREE
                val hasMic =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                  isTerminated = false
                  actionGuard.isKillSwitchEnabled = false
                  ActionGuard.shared.resetKillSwitch()
                  loopAndKillGuard.resetKillSwitch()
                  coreSafetyGuard.deactivateKillSwitch()
                  stepOneGuard.resumeSystem()
                  step1Guard.resume()
                  liveSessionController.startLiveTurn()
                } else {
                  permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                }
              },
              onDashKillClick = {
                isLiveCallActive = false
                liveCallPausedForPhone = false
                liveCallTurnCount = 0
                pendingAutoCommandId = null
                safeVoiceExecutor.clearPending()
                isTerminated = true
                actionGuard.isKillSwitchEnabled = true
                ActionGuard.shared.engageKillSwitch("Dashboard control bar kill switch")
                loopAndKillGuard.tripKillSwitch()
                coreSafetyGuard.activateKillSwitch()
                stepOneGuard.tripKillSwitch()
                step1Guard.tripKillSwitch()
                handsFreeOn = false
                wakeListener.setEnabled(false)
                voiceCycleManager.stopAllVoice()
                neuralVoiceEngine?.stop()
                step2TtsManager.stopSpeaking()
                voiceEngine.stopVoice()
                ambiencePlayer.stop()
                ContinuousVoiceForegroundService.stopService(context)
                OutsideControlBus.triggerKillSwitch()
                OutsideSignalBus.triggerKill()
                OutsideActionHub.tripKillSwitch()
                liveSessionController.killLiveImmediately()
                pushLog("TERMINATE", "সিস্টেম", "Kill Switch সক্রিয় করা হয়েছে।")
              },
              latestPipelineTrace = latestPipelineTrace,
              latestToolJson = latestToolJson,
              overviewConfirmEnabled = overviewConfirmEnabled,
              messageOption = messageOption,
              notificationPerm = notificationPerm,
              isTerminated = isTerminated,
              onToggleBgVoiceService = { enable ->
                if (enable) {
                  val hasMic =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                      PackageManager.PERMISSION_GRANTED
                  val hasNotif = OutsidePermissionHelper.hasNotificationPermission(context)
                  if (hasMic && hasNotif) {
                    handsFreeOn = false
                    wakeListener.setEnabled(false)
                    voiceCycleManager.stopAllVoice()
                    ContinuousVoiceForegroundService.startService(context)
                    speak("ব্যাকগ্রাউন্ড ভয়েস সার্ভিস চালু হয়েছে।")
                  } else {
                    pendingBgVoiceStart = true
                    pendingOutsideControlStart = false
                    val perms = buildList {
                      add(Manifest.permission.RECORD_AUDIO)
                      add(Manifest.permission.READ_CONTACTS)
                      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                      }
                    }
                    permissionLauncher.launch(perms.toTypedArray())
                  }
                } else {
                  ContinuousVoiceForegroundService.stopService(context)
                  speak("ব্যাকগ্রাউন্ড ভয়েস সার্ভিস বন্ধ করা হয়েছে।")
                }
              },
              onToggleOutsideControl = { enable ->
                if (enable) {
                  val hasMic =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                      PackageManager.PERMISSION_GRANTED
                  val hasNotif = OutsidePermissionHelper.hasNotificationPermission(context)
                  if (hasMic && hasNotif) {
                    DualOutsideControlService.start(context)
                    pushLog("OUTSIDE", "সিস্টেম", "Outside Control নোটিফিকেশন বার চালু হয়েছে।")
                    speak("আউটসাইড কন্ট্রোল চালু হয়েছে।")
                  } else {
                    pendingOutsideControlStart = true
                    pendingBgVoiceStart = false
                    val perms = buildList {
                      add(Manifest.permission.RECORD_AUDIO)
                      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                      }
                    }
                    permissionLauncher.launch(perms.toTypedArray())
                  }
                } else {
                  DualOutsideControlService.stop(context)
                  OutsideControlForegroundService.stopOutsideControl(context)
                  pushLog("OUTSIDE", "সিস্টেম", "Outside Control বন্ধ করা হয়েছে।")
                  speak("আউটসাইড কন্ট্রোল বন্ধ করা হয়েছে।")
                }
              },
              onVoiceScoreChange = {
                voiceScore = it
                voiceGuard.currentMatchScore = it
              },
              onOwnerPhraseChange = {
                ownerPhrase = it
                voiceGuard.enrolledPhrase = it
              },
              onOverviewConfirmChange = { overviewConfirmEnabled = it },
              onMessageOptionChange = { messageOption = it },
              onNotificationPermChange = {
                notificationPerm = it
                if (it) {
                  context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              },
              onOpenAccessibilitySettings = {
                FeaturePermissionController.openAccessibilitySettings(context)
              },
              permissionItems = permissionItems,
              onFixPermissionItem = { item ->
                when (item.id) {
                  "mic" -> {
                    pendingBgVoiceStart = false
                    pendingOutsideControlStart = false
                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                  }
                  "accessibility" -> FeaturePermissionController.openAccessibilitySettings(context)
                  "notifications" ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                      permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    } else {
                      FeaturePermissionController.openNotificationSettings(context)
                    }
                  "overlay" -> FeaturePermissionController.openOverlaySettings(context)
                  "battery" -> FeaturePermissionController.openBatteryOptimizationSettings(context)
                  "contacts" ->
                    permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                }
              },
              onToggleTerminate = { terminate ->
                isTerminated = terminate
                actionGuard.isKillSwitchEnabled = terminate
                if (terminate) {
                  ActionGuard.shared.engageKillSwitch("Dashboard terminate toggle")
                  loopAndKillGuard.tripKillSwitch()
                  coreSafetyGuard.activateKillSwitch()
                  stepOneGuard.tripKillSwitch()
                  handsFreeOn = false
                  wakeListener.setEnabled(false)
                  voiceCycleManager.stopAllVoice()
                  ContinuousVoiceForegroundService.stopService(context)
                  OutsideControlBus.triggerKillSwitch()
                  OutsideSignalBus.triggerKill()
                  OutsideActionHub.tripKillSwitch()
                  voiceEngine.stopVoice()
                  ambiencePlayer.stop()
                  pushLog("TERMINATE", "সিস্টেম", "TERMINATE সক্রিয় করা হয়েছে।")
                } else {
                  ActionGuard.shared.resetKillSwitch()
                  loopAndKillGuard.resetKillSwitch()
                  coreSafetyGuard.deactivateKillSwitch()
                  stepOneGuard.resumeSystem()
                  OutsideControlBus.clearKillSwitch()
                  OutsideSignalBus.clearKill()
                  OutsideActionHub.clearKillForListen()
                  pushLog("RESUME", "সিস্টেম", "সিস্টেম আবার চালু হয়েছে।")
                }
              },
              notesContent = {
                val liveCloudContents =
                  (cloudNotesState as? CloudUiState.Success)
                    ?.data
                    .orEmpty()
                    .map { it.content.trim() }
                    .filter { it.isNotEmpty() }
                val olderCloudContents =
                  olderCloudNotes.map { it.content.trim() }.filter { it.isNotEmpty() }
                val displayNotes =
                  if (cloudSyncViewModel != null) {
                    (liveCloudContents + olderCloudContents + savedNotes).distinct()
                  } else {
                    savedNotes
                  }
                PaginatedNotesCard(
                  notes = displayNotes,
                  isCloudConnected = cloudSyncViewModel != null,
                  hasMoreNotes = hasMoreCloudNotes,
                  isLoadingOlderNotes = isLoadingOlderNotes,
                  onAddNote = { note ->
                    val updated = (savedNotes + note).takeLast(30)
                    savedNotes = updated
                    appPrefs.saveNotes(updated)
                    cloudSyncViewModel?.addNote(note)
                  },
                  onDeleteNote = { note ->
                    val updated = savedNotes.filterNot { it == note }
                    savedNotes = updated
                    appPrefs.saveNotes(updated)
                    cloudSyncViewModel?.deleteNoteByContent(note)
                  },
                  onLoadMore = { cloudSyncViewModel?.loadOlderNotes() },
                )
              },
            )

          AppTab.SETTINGS ->
            if (showPersonaSecuritySettings) {
              PersonaAndSecuritySettingsScreen(
                initialState =
                  PersonaSecuritySettingsState(
                    voiceProfile = moodConfig.voiceProfile,
                    voiceSpeed = moodConfig.speechRateMultiplier,
                    ambienceMode = ambienceMode,
                    ttsProxyUrl = ttsProxyUrl,
                    commandTimeoutSec = commandTimeoutSec,
                    hangoutTimeoutSec = hangoutTimeoutSec,
                    liveCallTimeoutSec = liveCallTimeoutSec,
                    mediumTrustThreshold = mediumTrustThreshold,
                    highTrustThreshold = highTrustThreshold,
                  ),
                onSave = { updated ->
                  runWithVoiceLock(ProtectedAction.SECURITY_SETTINGS) {
                    val targetRole =
                      if (updated.voiceProfile == VoiceProfile.FEMALE) CharacterRole.RISHA
                      else CharacterRole.RIHAD
                    selectCharacterRole(targetRole)
                    val clampedSpeed = updated.voiceSpeed.coerceIn(0.9f, 1.2f)
                    moodConfig = moodConfig.copy(speechRateMultiplier = clampedSpeed)
                    appPrefs.setVoiceSpeed(clampedSpeed)
                    ambienceMode = updated.ambienceMode
                    appPrefs.setAmbienceMode(updated.ambienceMode.storageKey)
                    if (!isTerminated) {
                      ambiencePlayer.applyMode(updated.ambienceMode)
                    }
                    ttsProxyUrl = updated.ttsProxyUrl
                    appPrefs.setTtsProxyUrl(updated.ttsProxyUrl)
                    commandTimeoutSec = updated.commandTimeoutSec
                    hangoutTimeoutSec = updated.hangoutTimeoutSec
                    liveCallTimeoutSec = updated.liveCallTimeoutSec
                    appPrefs.setCommandTimeoutSec(updated.commandTimeoutSec)
                    appPrefs.setHangoutTimeoutSec(updated.hangoutTimeoutSec)
                    appPrefs.setLiveCallTimeoutSec(updated.liveCallTimeoutSec)
                    mediumTrustThreshold = updated.mediumTrustThreshold
                    highTrustThreshold = updated.highTrustThreshold
                    appPrefs.setMediumTrustThreshold(updated.mediumTrustThreshold)
                    appPrefs.setHighTrustThreshold(updated.highTrustThreshold)
                    safeVoiceExecutor.updateThresholds(
                      medium = updated.mediumTrustThreshold,
                      high = updated.highTrustThreshold,
                    )
                    cloudSyncViewModel?.pushPreferencesSnapshot(appPrefs, isDarkTheme)
                    pushLog("SETTINGS", "সিস্টেম", "Persona, Proxy, Timeout ও Security থ্রেশহোল্ড সংরক্ষিত হয়েছে।")
                  }
                },
                onPreviewVoice = { profile, speed ->
                  val previewCfg = moodConfig.copy(voiceProfile = profile, speechRateMultiplier = speed)
                  val text =
                    if (profile == VoiceProfile.FEMALE) {
                      "হ্যালো! আমি Elena। আপনার নতুন ভয়েস সেটিংস টেস্ট করা হচ্ছে।"
                    } else {
                      "হ্যালো! আমি Ethan। আপনার নতুন ভয়েস সেটিংস টেস্ট করা হচ্ছে।"
                    }
                  step2TtsManager.speak(text, previewCfg)
                },
                onBack = { showPersonaSecuritySettings = false },
                onApplyThresholdsLive = { newMedium, newHigh ->
                  runWithVoiceLock(ProtectedAction.SECURITY_SETTINGS) {
                    mediumTrustThreshold = newMedium
                    highTrustThreshold = newHigh
                    appPrefs.setMediumTrustThreshold(newMedium)
                    appPrefs.setHighTrustThreshold(newHigh)
                    safeVoiceExecutor.updateThresholds(medium = newMedium, high = newHigh)
                    cloudSyncViewModel?.pushPreferencesSnapshot(appPrefs, isDarkTheme)
                    pushLog(
                      "SECURITY",
                      "সিস্টেম",
                      "থ্রেশহোল্ড রিয়েল-টাইমে আপডেট হয়েছে: ${(newMedium * 100).toInt()}% / ${(newHigh * 100).toInt()}%।",
                    )
                  }
                },
                biometricEnrollmentContent =
                  cloudSyncViewModel?.let { vm ->
                    {
                      VoiceBiometricEnrollmentCard(
                        userId = vm.currentUserId,
                        activePersonaKey = moodConfig.voiceProfile.name,
                        enrollmentState = voiceEnrollmentState,
                        biometricStatusMessage = biometricStatusMessage,
                        isSyncing = isCloudSyncing,
                        onEnrollSample = { persona, samplePhrase ->
                          vm.enrollVoiceSample(
                            persona = persona,
                            samplePhrase = samplePhrase,
                            onEnrolled = { sampleCount ->
                              voiceEnrollmentStore.recordEnrollmentSample()
                              pushLog(
                                "VOICE_BIO",
                                "নিরাপত্তা",
                                "Firebase ভয়েস স্যাম্পল এনরোল হয়েছে ($persona • মোট $sampleCount)।",
                              )
                            },
                          )
                        },
                        onVerifySample = { persona, samplePhrase ->
                          vm.verifyVoiceSample(persona = persona, samplePhrase = samplePhrase)
                        },
                        onRevokeEnrollment = {
                          vm.revokeVoiceEnrollment(
                            onCleared = {
                              voiceEnrollmentStore.clear()
                              pushLog(
                                "VOICE_BIO",
                                "নিরাপত্তা",
                                "Firebase ভয়েস বায়োমেট্রিক এনরোলমেন্ট মুছে ফেলা হয়েছে।",
                              )
                            }
                          )
                        },
                        verificationSyncStatus = verificationSyncStatus,
                        onSyncVerificationState = { persona ->
                          vm.syncEncryptedVerificationStateNow(persona)
                        },
                        onRotateKeyAndVerify = { persona, samplePhrase ->
                          vm.rotateKeyAndVerify(persona = persona, samplePhrase = samplePhrase)
                        },
                        selectedTtlMinutes = voiceLockTtlMinutes,
                        onSelectTtlMinutes = { mins ->
                          voiceLockTtlMinutes = mins
                          appPrefs.setVoiceLockTtlMinutes(mins)
                          vm.pushPreferencesSnapshot(appPrefs, isDarkTheme)
                          val label = if (mins == 0) "প্রতিবার" else "${mins}m"
                          pushLog("SECURITY", "নিরাপত্তা", "Voice Lock সেশন টাইমআউট সেট হয়েছে: $label।")
                        },
                      )
                    }
                  },
              )
            } else {
              SettingsTabContent(
                onOpenPersonaSecuritySettings = { showPersonaSecuritySettings = true },
                voiceLockTtlMinutes = voiceLockTtlMinutes,
                onSelectVoiceLockTtlMinutes = { mins ->
                  voiceLockTtlMinutes = mins
                  appPrefs.setVoiceLockTtlMinutes(mins)
                  cloudSyncViewModel?.pushPreferencesSnapshot(appPrefs, isDarkTheme)
                  val label = if (mins == 0) "প্রতিবার" else "${mins}m"
                  pushLog("SECURITY", "নিরাপত্তা", "Voice Lock সেশন টাইমআউট সেট হয়েছে: $label।")
                },
                showCloudAccountCard = cloudSyncViewModel != null,
                cloudUserEmail = currentUserEmail,
                cloudUserDisplayName = currentUserDisplayName,
                cloudSyncMessage = cloudSyncMessage,
                isCloudSyncing = isCloudSyncing,
                onCloudSyncNow = {
                  cloudSyncViewModel?.pushPreferencesSnapshot(appPrefs, isDarkTheme)
                },
                onSignOut = onSignOut,
                activeProvider = activeProvider,
                apiKeys = apiKeys,
                isDarkTheme = isDarkTheme,
                selectedLanguageTag = selectedLanguageTag,
                voiceProfile = moodConfig.voiceProfile,
                voiceSpeed = moodConfig.speechRateMultiplier,
                ambienceMode = ambienceMode,
              assistantMode = assistantMode,
              onSelectAssistantMode = { mode ->
                assistantMode = mode
                appPrefs.setAssistantModeName(mode.name)
              },
              onToggleDarkTheme = onToggleDarkTheme,
              onSelectLanguage = { tag ->
                selectedLanguageTag = tag
                appPrefs.setLanguageTag(tag)
              },
              onSelectVoiceProfile = { profile ->
                val targetRole =
                  if (profile == VoiceProfile.FEMALE) CharacterRole.RISHA else CharacterRole.RIHAD
                selectCharacterRole(targetRole)
              },
              onChangeVoiceSpeed = { speed ->
                val clamped = speed.coerceIn(0.9f, 1.2f)
                moodConfig = moodConfig.copy(speechRateMultiplier = clamped)
                appPrefs.setVoiceSpeed(clamped)
              },
              onSelectAmbienceMode = { mode ->
                ambienceMode = mode
                appPrefs.setAmbienceMode(mode.storageKey)
                if (!isTerminated) {
                  ambiencePlayer.applyMode(mode)
                }
              },
              onPreviewVoice = previewCurrentVoice,
              ttsProxyUrl = ttsProxyUrl,
              onSaveTtsProxyUrl = { url ->
                ttsProxyUrl = url
                appPrefs.setTtsProxyUrl(url)
              },
              memUserName = memUserName,
              memBirthday = memBirthday,
              memFavoriteFood = memFavoriteFood,
              memNote = memNote,
              onUpdateMemory = { name, birthday, food, note ->
                memUserName = name
                memBirthday = birthday
                memFavoriteFood = food
                memNote = note
                appPrefs.setUserName(name)
                appPrefs.setUserBirthday(birthday)
                appPrefs.setFavoriteFood(food)
                appPrefs.setMemoryNote(note)
              },
              onSelectProvider = { opt ->
                activeProvider = opt
                keyRepo.saveActiveProvider(opt)
              },
              onUpdateKey = { opt, key ->
                apiKeys[opt] = key
                if (key.isNotBlank()) activeProvider = opt
              },
              onOpenKeyPortal = { url ->
                runCatching {
                  context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              },
              onSaveSettings = {
                keyRepo.saveActiveProvider(activeProvider)
                AiProviderOption.entries.forEach { opt ->
                  keyRepo.saveKey(opt, apiKeys[opt].orEmpty())
                }
              },
            )
            }
        }
        }
      }
    }

    val req = pendingConfirm
    if (req != null) {
      RiskyActionConfirmDialog(
        summaryText = req.summary,
        isBusy = isConfirmSubmitting,
        onConfirm = {
          if (!isConfirmSubmitting) {
            isConfirmSubmitting = true
            val dec = actionGuard.approve(req)
            pendingConfirm = null
            if (dec is MasterGuardDecision.Allow) {
              val protectedType =
                when (req.type) {
                  MasterAgentActionType.MAKE_CALL -> ProtectedAction.OUTBOUND_CALL
                  MasterAgentActionType.SEND_MESSAGE -> ProtectedAction.OUTBOUND_SMS
                  else -> null
                }
              val execute: () -> Unit = {
                val out = executeApprovedRequest(req)
                pushLog("APPROVED", activeRole.banglaName, out)
                speak(out)
              }
              if (protectedType != null) runWithVoiceLock(protectedType, execute)
              else execute()
            }
            isConfirmSubmitting = false
          }
        },
        onCancel = {
          pendingConfirm = null
          isConfirmSubmitting = false
        },
      )
    }

    val callConfirm = pendingCallConfirmation
    if (callConfirm != null) {
      OutboundCallConfirmDialog(
        confirmation = callConfirm,
        onSelectCandidate = { idx ->
          pendingCallConfirmation = callConfirm.copy(selectedIndex = idx)
        },
        onToggleSpeaker = { enabled ->
          pendingCallConfirmation = callConfirm.copy(useSpeaker = enabled)
        },
        onGrantContacts = {
          permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
          pendingCallConfirmation = null
        },
        onConfirm = {
          val selected = callConfirm.candidates.getOrNull(callConfirm.selectedIndex)
          val isWhatsApp = callConfirm.isWhatsApp
          val useSpeaker = callConfirm.useSpeaker
          pendingCallConfirmation = null
          if (selected != null) {
            runWithVoiceLock(ProtectedAction.OUTBOUND_CALL) {
              val result =
                if (isWhatsApp) {
                  VoiceCallControlManager.openWhatsAppDeepLink(
                    context.applicationContext,
                    selected.number,
                  )
                } else {
                  VoiceCallControlManager.openSafeDialer(
                    context.applicationContext,
                    selected.number,
                    useSpeaker,
                  )
                }
              appendLiveLog(result)
              pushLog("CALL", "সিস্টেম", result)
              step2TtsManager.speak(result, moodConfig)
            }
          }
        },
        onCancel = {
          pendingCallConfirmation = null
          appendLiveLog("কল কমান্ড বাতিল করা হয়েছে।")
        },
      )
    }

    val msgConfirm = pendingMessageConfirmation
    if (msgConfirm != null) {
      OutboundMessageConfirmDialog(
        confirmation = msgConfirm,
        onSelectCandidate = { idx ->
          pendingMessageConfirmation = msgConfirm.copy(selectedIndex = idx)
        },
        onEditBody = { edited ->
          pendingMessageConfirmation = msgConfirm.copy(bodyText = edited)
        },
        onGrantContacts = {
          permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
          pendingMessageConfirmation = null
        },
        onConfirm = {
          val selectedNum = msgConfirm.candidates.getOrNull(msgConfirm.selectedIndex)?.number.orEmpty()
          val platform = msgConfirm.platform
          val bodyText = msgConfirm.bodyText
          pendingMessageConfirmation = null
          runWithVoiceLock(ProtectedAction.OUTBOUND_SMS) {
            val result =
              when (platform) {
                MessagePlatform.WHATSAPP ->
                  SmartMessagingManager.openWhatsAppComposer(
                    context.applicationContext,
                    selectedNum,
                    bodyText,
                  )
                MessagePlatform.MESSENGER ->
                  SmartMessagingManager.openMessengerShare(
                    context.applicationContext,
                    bodyText,
                  )
                MessagePlatform.SMS ->
                  SmartMessagingManager.openSmsComposer(
                    context.applicationContext,
                    selectedNum,
                    bodyText,
                  )
              }
            appendLiveLog(result)
            pushLog("MSG", "সিস্টেম", result)
            step2TtsManager.speak(result, moodConfig)
          }
        },
        onCancel = {
          pendingMessageConfirmation = null
          appendLiveLog("মেসেজ কমান্ড বাতিল করা হয়েছে।")
        },
      )
    }

    val activeLock = pendingVoiceLock
    if (activeLock != null && cloudSyncViewModel != null) {
      val (decision, onUnlockedAction) = activeLock
      VoiceLockVerificationDialog(
        action = decision.action,
        reasonBn = decision.reasonBn,
        activePersonaKey = moodConfig.voiceProfile.name,
        needsKeyRotation = decision.needsKeyRotation,
        isLockedOut = decision.isLockedOut,
        lockoutRemainingSec = decision.lockoutRemainingSec,
        isSyncing = isCloudSyncing,
        onVerifyPhrase = { persona, phrase, onSuccess, onError ->
          cloudSyncViewModel.verifyVoiceSample(
            persona = persona,
            samplePhrase = phrase,
            onVerified = onSuccess,
            onFailed = onError,
          )
        },
        onRotateAndVerify = { persona, phrase, onSuccess, onError ->
          cloudSyncViewModel.rotateKeyAndVerify(
            persona = persona,
            samplePhrase = phrase,
            onSuccess = onSuccess,
            onFailure = onError,
          )
        },
        onUnlocked = {
          pendingVoiceLock = null
          pushLog("VOICE_LOCK", "নিরাপত্তা", "Voice Lock যাচাই সফল (${decision.action.techLabelEn})।")
          onUnlockedAction()
        },
        onDismiss = {
          pendingVoiceLock = null
          pushLog("VOICE_LOCK", "নিরাপত্তা", "${decision.action.techLabelEn} যাচাই বাতিল করা হয়েছে।")
        },
      )
    }

    if (showSmartReplySheet) {
      SmartReplyBottomSheet(
        suggestions = smartReplySuggestions,
        isGenerating = isGeneratingSmartReplies,
        onPasteClipboard = { SmartMessagingManager.readClipboardText(context.applicationContext) },
        onGenerateReplies = { incoming ->
          isGeneratingSmartReplies = true
          scope.launch {
            val aiResp =
              runCatching {
                firebaseAiAssistant.streamReply(
                  userMessage = SmartMessagingManager.buildSmartReplyPrompt(incoming),
                  persona = AgentPersona.CALM_STRATEGIST,
                  userName = "",
                  pinnedMemory = "",
                  currentPackage = null,
                  onPartialText = {},
                )
              }
            val parsedList =
              aiResp.getOrNull()?.let { SmartMessagingManager.parseNumberedSuggestions(it) }.orEmpty()
            smartReplySuggestions =
              if (parsedList.isNotEmpty()) parsedList
              else SmartMessagingManager.localSmartReplyFallbacks(incoming)
            isGeneratingSmartReplies = false
          }
        },
        onCopyText = { text ->
          val ok = SmartMessagingManager.copyToClipboard(context, "Smart Reply", text)
          appendLiveLog(if (ok) "রিপ্লাই কপি করা হয়েছে।" else "কপি করা যায়নি।")
        },
        onShareText = { text ->
          SmartMessagingManager.sharePlainText(context, "রিপ্লাই শেয়ার করুন", text)
        },
        onDismiss = { showSmartReplySheet = false },
      )
    }
  }
}

@Composable
private fun ChatTabContent(
  activeRole: CharacterRole,
  isSpeaking: Boolean,
  logs: List<MasterChatEntry>,
  commandText: String,
  liveTurnState: LiveTurnUiState,
  onSelectRole: (CharacterRole) -> Unit,
  onCommandTextChange: (String) -> Unit,
  onSendCommand: () -> Unit,
  onToggleLiveTurn: () -> Unit,
  onKillLiveTurn: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = activeRole == CharacterRole.RISHA,
        onClick = { onSelectRole(CharacterRole.RISHA) },
        label = { Text("Elena (Female)") },
        modifier = Modifier.heightIn(min = 48.dp).testTag("role_chip_risha"),
      )
      FilterChip(
        selected = activeRole == CharacterRole.RIHAD,
        onClick = { onSelectRole(CharacterRole.RIHAD) },
        label = { Text("Ethan (Male)") },
        modifier = Modifier.heightIn(min = 48.dp).testTag("role_chip_rihad"),
      )
      Spacer(modifier = Modifier.weight(1f))
      val liveActive =
        liveTurnState.phase == LiveSessionPhase.LIVE_LISTENING ||
          liveTurnState.phase == LiveSessionPhase.LIVE_THINKING ||
          liveTurnState.phase == LiveSessionPhase.LIVE_SPEAKING
      Button(
        onClick = onToggleLiveTurn,
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (liveActive) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.primary
          ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("live_conversation_button"),
      ) {
        Text(if (liveActive) "Standby" else "লাইভ কথা")
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = MaterialTheme.shapes.small,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = liveTurnState.statusNoteBn,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
          )
          if (liveTurnState.livePartial.isNotBlank()) {
            Text(
              text = "\"${liveTurnState.livePartial}\"",
              color = MaterialTheme.colorScheme.primary,
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
        if (liveTurnState.phase != LiveSessionPhase.STANDBY &&
          liveTurnState.phase != LiveSessionPhase.LIVE_STOPPED
        ) {
          TextButton(
            onClick = onKillLiveTurn,
            modifier = Modifier.heightIn(min = 48.dp).testTag("live_kill_button"),
          ) {
            Text("Stop", color = MaterialTheme.colorScheme.error)
          }
        }
      }
    }

    RihadOrRishaStage(
      gender = activeRole.voiceGender,
      activity = if (isSpeaking) CharacterActivity.TALKING else CharacterActivity.IDLE,
      tier = RenderTier.HIGH_2K,
      isSpeaking = isSpeaking,
      modifier = Modifier.fillMaxWidth().height(120.dp),
    )

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
      LazyColumn(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(logs) { item ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "${item.sender} [${item.tag}]",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelSmall,
              )
              Text(
                text = item.message,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = commandText,
        onValueChange = onCommandTextChange,
        placeholder = { Text("Elena বা Ethan-কে কমান্ড দিন...") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { onSendCommand() }),
        modifier = Modifier.weight(1f).testTag("chat_input_field"),
      )
      IconButton(
        onClick = onSendCommand,
        modifier = Modifier.size(48.dp).testTag("chat_send_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Send,
          contentDescription = "পাঠান",
          tint = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun DashboardTabContent(
  voiceGuard: OwnerVoiceGuard,
  serviceConnected: Boolean,
  bgVoiceServiceRunning: Boolean,
  outsideControlRunning: Boolean,
  outsideControlStatus: String,
  voiceScore: Float,
  ownerPhrase: String,
  currentEmotion: RisaEmotion = RisaEmotion.INFINITE_PATIENCE,
  voiceProfile: VoiceProfile = VoiceProfile.FEMALE,
  voiceSpeed: Float = 1.0f,
  ambienceMode: AmbienceMode = AmbienceMode.OFF,
  onPreviewVoice: () -> Unit = {},
  autoFlowState: AutoActionState = AutoActionState.Idle,
  activeTalkMode: TalkMode = TalkMode.COMMAND_ONLY,
  talkTimeoutSecOverride: Int? = null,
  isLiveListening: Boolean = false,
  pendingAutoSummaryBn: String? = null,
  hasPendingAutoConfirmation: Boolean = false,
  lastAutoFlowNote: String? = null,
  lastPatchProposal: PatchProposal? = null,
  onRescanAutoFlow: () -> Unit = {},
  onRequestOrganizeAutoFlow: () -> Unit = {},
  onConfirmAutoFlow: () -> Unit = {},
  onDashListenClick: () -> Unit = {},
  onDashKillClick: () -> Unit = {},
  latestPipelineTrace: List<PipelineTraceStep> = emptyList(),
  latestToolJson: String = "",
  overviewConfirmEnabled: Boolean,
  messageOption: Boolean,
  notificationPerm: Boolean,
  isTerminated: Boolean,
  onToggleBgVoiceService: (Boolean) -> Unit,
  onToggleOutsideControl: (Boolean) -> Unit,
  onVoiceScoreChange: (Float) -> Unit,
  onOwnerPhraseChange: (String) -> Unit,
  onOverviewConfirmChange: (Boolean) -> Unit,
  onMessageOptionChange: (Boolean) -> Unit,
  onNotificationPermChange: (Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  permissionItems: List<PermissionItemStatus> = emptyList(),
  onFixPermissionItem: (PermissionItemStatus) -> Unit = {},
  onToggleTerminate: (Boolean) -> Unit,
  notesContent: @Composable () -> Unit = {},
) {
  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "Dashboard & Guards",
      color = MaterialTheme.colorScheme.onBackground,
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
    )

    AutoFlowSafetyCard(
      autoState = autoFlowState,
      activeTalkMode = activeTalkMode,
      talkTimeoutSecOverride = talkTimeoutSecOverride,
      isListening = isLiveListening,
      hasPendingConfirmation = hasPendingAutoConfirmation,
      pendingSummaryBn = pendingAutoSummaryBn,
      lastStatusNote = lastAutoFlowNote,
      lastPatchProposal = lastPatchProposal,
      onRescan = onRescanAutoFlow,
      onRequestOrganize = onRequestOrganizeAutoFlow,
      onListenClick = onDashListenClick,
      onConfirmClick = onConfirmAutoFlow,
      onKillClick = onDashKillClick,
    )

    OwnerVoiceAndSelfUpdateCard(
      voiceGuard = voiceGuard,
      ownerPhrase = ownerPhrase,
      onOwnerPhraseChange = onOwnerPhraseChange,
    )

    notesContent()

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
          Text("ব্যাকগ্রাউন্ড ভয়েস সার্ভিস", color = MaterialTheme.colorScheme.onSurface)
          Switch(
            checked = bgVoiceServiceRunning,
            onCheckedChange = onToggleBgVoiceService,
            modifier = Modifier.testTag("background_voice_service_switch"),
          )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("আউটসাইড কন্ট্রোল ও নোটিফিকেশন", color = MaterialTheme.colorScheme.onSurface)
            Text(
              text = outsideControlStatus,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              style = MaterialTheme.typography.labelSmall,
            )
          }
          Switch(
            checked = outsideControlRunning,
            onCheckedChange = onToggleOutsideControl,
            modifier = Modifier.testTag("outside_control_service_switch"),
          )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
          Text("অ্যাকশন ওভারভিউ কনফার্মেশন", color = MaterialTheme.colorScheme.onSurface)
          Switch(
            checked = overviewConfirmEnabled,
            onCheckedChange = onOverviewConfirmChange,
            modifier = Modifier.testTag("overview_confirm_switch"),
          )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
          Text("মেসেজ অপশন", color = MaterialTheme.colorScheme.onSurface)
          Switch(
            checked = messageOption,
            onCheckedChange = onMessageOptionChange,
            modifier = Modifier.testTag("message_option_switch"),
          )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
          Text("নোটিফিকেশন অপশন", color = MaterialTheme.colorScheme.onSurface)
          Switch(
            checked = notificationPerm,
            onCheckedChange = onNotificationPermChange,
            modifier = Modifier.testTag("notification_option_switch"),
          )
        }
        OutlinedButton(
          onClick = onOpenAccessibilitySettings,
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("accessibility_settings_button"),
        ) {
          Text("Accessibility Settings খুলুন")
        }
      }
    }

    if (permissionItems.isNotEmpty()) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "পারমিশন ও সিস্টেম অ্যাক্সেস",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          permissionItems.forEach { item ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = item.titleBn,
                  color = MaterialTheme.colorScheme.onSurface,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = item.reasonBn,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  style = MaterialTheme.typography.labelSmall,
                )
              }
              if (item.granted) {
                Text(
                  text = "চালু",
                  color = MaterialTheme.colorScheme.tertiary,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
              } else {
                OutlinedButton(
                  onClick = { onFixPermissionItem(item) },
                  modifier =
                    Modifier.heightIn(min = 48.dp).testTag("perm_fix_${item.id}"),
                ) {
                  Text(if (item.requiresManualSettings) "সেটিংস" else "চালু করুন")
                }
              }
            }
          }
        }
      }
    }

    CollapsibleSpecsSection(cardCount = 13) {
      RishaRealCapabilitiesCard()

      CallControlSpecCard()

      MessagingSpecCard()

      SystemDoorsStatusCard()

      FourBridgeControlCard()

      RisaPermissionGuideCard()

      SupportedAppsDirectoryCard()

      NoCodeVoiceSetupCard(
        voiceProfile = voiceProfile,
        voiceSpeed = voiceSpeed,
        ambienceMode = ambienceMode,
        onPreviewVoice = onPreviewVoice,
      )

      CustomerSupportFlowCard()

      EmotionEngineCard(currentEmotion = currentEmotion)

      PipelineTraceCard(trace = latestPipelineTrace, toolJson = latestToolJson)

      RishaArchitectureCard()

      TodayRishaSpecCard()
    }

    if (!isTerminated) {
      Button(
        onClick = { onToggleTerminate(true) },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("kill_switch_button"),
      ) {
        Text("TERMINATE (সব বন্ধ করুন)", fontWeight = FontWeight.Bold)
      }
    } else {
      Button(
        onClick = { onToggleTerminate(false) },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("kill_switch_button"),
      ) {
        Text("RESUME SYSTEM", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun SettingsTabContent(
  onOpenPersonaSecuritySettings: () -> Unit = {},
  voiceLockTtlMinutes: Int = 15,
  onSelectVoiceLockTtlMinutes: (Int) -> Unit = {},
  showCloudAccountCard: Boolean = false,
  cloudUserEmail: String = "",
  cloudUserDisplayName: String = "",
  cloudSyncMessage: String = "",
  isCloudSyncing: Boolean = false,
  onCloudSyncNow: () -> Unit = {},
  onSignOut: () -> Unit = {},
  activeProvider: AiProviderOption,
  apiKeys: Map<AiProviderOption, String>,
  isDarkTheme: Boolean,
  selectedLanguageTag: String,
  voiceProfile: VoiceProfile,
  voiceSpeed: Float = 1.0f,
  ambienceMode: AmbienceMode = AmbienceMode.OFF,
  assistantMode: AssistantMode = AssistantMode.COMMAND_ONLY,
  onSelectAssistantMode: (AssistantMode) -> Unit = {},
  onToggleDarkTheme: (Boolean) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onSelectVoiceProfile: (VoiceProfile) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit = {},
  onSelectAmbienceMode: (AmbienceMode) -> Unit = {},
  onPreviewVoice: () -> Unit = {},
  ttsProxyUrl: String = "",
  onSaveTtsProxyUrl: (String) -> Unit = {},
  memUserName: String = "",
  memBirthday: String = "",
  memFavoriteFood: String = "",
  memNote: String = "",
  onUpdateMemory: (String, String, String, String) -> Unit = { _, _, _, _ -> },
  onSelectProvider: (AiProviderOption) -> Unit,
  onUpdateKey: (AiProviderOption, String) -> Unit,
  onOpenKeyPortal: (String) -> Unit,
  onSaveSettings: () -> Unit,
) {
  var revealKeys by remember { mutableStateOf(false) }
  var dropdownOpen by remember { mutableStateOf(false) }
  var savedBanner by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      Text(
        text = "AI Companion Settings",
        color = MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      TextButton(
        onClick = { revealKeys = !revealKeys },
        modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_key_visibility_button"),
      ) {
        Text(if (revealKeys) "কী লুকান" else "কী দেখুন")
      }
    }

    if (showCloudAccountCard) {
      CloudAccountCard(
        userEmail = cloudUserEmail,
        userDisplayName = cloudUserDisplayName,
        syncMessage = cloudSyncMessage,
        isSyncing = isCloudSyncing,
        onSyncNow = onCloudSyncNow,
        onSignOut = onSignOut,
      )
    }

    Button(
      onClick = onOpenPersonaSecuritySettings,
      modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("open_persona_security_settings_button"),
    ) {
      Text("Persona, Proxy, Timeouts & Security Settings", fontWeight = FontWeight.SemiBold)
    }

    VoiceLockTimeoutPickerCard(
      selectedTtlMinutes = voiceLockTtlMinutes,
      onSelectTtlMinutes = onSelectVoiceLockTtlMinutes,
    )

    // ব্যক্তিগত মেমোরি কার্ড (লোকাল ডিভাইস স্টোরেজ — নাম, জন্মদিন, পছন্দের খাবার)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "ব্যক্তিগত মেমোরি (Local Profile)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "আপনার ডিভাইসে লোকালি সেভ থাকে এবং প্রতিটি উত্তরে Elena / Ethan এটি মনে রাখে।",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = memUserName,
          onValueChange = { onUpdateMemory(it, memBirthday, memFavoriteFood, memNote) },
          label = { Text("আপনার নাম") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_mem_name_input"),
        )
        OutlinedTextField(
          value = memBirthday,
          onValueChange = { onUpdateMemory(memUserName, it, memFavoriteFood, memNote) },
          label = { Text("জন্মদিন") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_mem_birthday_input"),
        )
        OutlinedTextField(
          value = memFavoriteFood,
          onValueChange = { onUpdateMemory(memUserName, memBirthday, it, memNote) },
          label = { Text("পছন্দের খাবার") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_mem_food_input"),
        )
        OutlinedTextField(
          value = memNote,
          onValueChange = { onUpdateMemory(memUserName, memBirthday, memFavoriteFood, it) },
          label = { Text("অতিরিক্ত মেমোরি নোট") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("settings_mem_note_input"),
        )
      }
    }

    // কণ্ঠস্বর, ভাষা ও ডার্ক/লাইট থিম কার্ড
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "কণ্ঠস্বর, ভাষা ও থিম",
          color = MaterialTheme.colorScheme.onSurface,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isDarkTheme) "ডার্ক থিম (Dark)" else "লাইট থিম (Light)",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
          )
          Switch(
            checked = isDarkTheme,
            onCheckedChange = onToggleDarkTheme,
            modifier = Modifier.testTag("settings_dark_theme_switch"),
          )
        }
        VoiceCustomizationControls(
          voiceProfile = voiceProfile,
          voiceSpeed = voiceSpeed,
          ambienceMode = ambienceMode,
          onSelectVoiceProfile = onSelectVoiceProfile,
          onChangeVoiceSpeed = onChangeVoiceSpeed,
          onSelectAmbienceMode = onSelectAmbienceMode,
          onPreviewVoice = onPreviewVoice,
          ttsProxyUrl = ttsProxyUrl,
          onSaveTtsProxyUrl = onSaveTtsProxyUrl,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = selectedLanguageTag == "bn-BD",
            onClick = { onSelectLanguage("bn-BD") },
            label = { Text("বাংলা (bn-BD)") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_lang_bn_chip"),
          )
          FilterChip(
            selected = selectedLanguageTag == "en-US",
            onClick = { onSelectLanguage("en-US") },
            label = { Text("English (en-US)") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_lang_en_chip"),
          )
        }
        Text(
          text = "সহকারী মোড (Hangout Mode Gate)",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AssistantMode.entries.forEach { mode ->
            FilterChip(
              selected = assistantMode == mode,
              onClick = { onSelectAssistantMode(mode) },
              label = { Text(mode.labelBn) },
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("settings_mode_${mode.name.lowercase()}_chip"),
            )
          }
        }
        val activeModePolicy = HangoutModeGate.policyFor(assistantMode)
        Text(
          text =
            if (activeModePolicy.allowDeviceActions)
              "কমান্ড মোড: ডিভাইস অ্যাকশন চালু • সর্বোচ্চ ${activeModePolicy.maxReplySentences} বাক্যে উত্তর।"
            else
              "আড্ডা / চ্যাট মোড: ডিভাইস অ্যাকশন বন্ধ • সর্বোচ্চ ${activeModePolicy.maxReplySentences} বাক্যে স্বাভাবিক আলাপ।",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Box(Modifier.fillMaxWidth()) {
      OutlinedButton(
        onClick = { dropdownOpen = true },
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("provider_selector_button"),
      ) {
        Text("Active AI Provider: ${activeProvider.displayName}")
      }
      DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
        AiProviderOption.entries.forEach { opt ->
          DropdownMenuItem(
            text = { Text(opt.displayName) },
            onClick = {
              onSelectProvider(opt)
              dropdownOpen = false
            },
          )
        }
      }
    }

    AiProviderOption.entries.forEach { opt ->
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border =
          BorderStroke(
            width = 1.dp,
            color =
              if (activeProvider == opt) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outline,
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = opt.labelText,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
          )
          OutlinedTextField(
            value = apiKeys[opt].orEmpty(),
            onValueChange = { onUpdateKey(opt, it) },
            placeholder = { Text(opt.placeholder) },
            visualTransformation =
              if (revealKeys) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("api_key_input_${opt.name.lowercase()}"),
          )
          OutlinedButton(
            onClick = { onOpenKeyPortal(opt.apiKeyUrl) },
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("get_key_button_${opt.name.lowercase()}"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.OpenInNew,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(opt.keyPageButtonText, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }

    savedBanner?.let {
      Text(
        text = it,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodySmall,
      )
    }

    Button(
      onClick = {
        onSaveSettings()
        savedBanner = "সব সেটিংস সংরক্ষিত হয়েছে (${activeProvider.displayName})।"
      },
      modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_settings_button"),
    ) {
      Text("Save Settings")
    }
  }
}
