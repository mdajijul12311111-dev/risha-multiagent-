package com.example.multiagent

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiagent.access.AppAccessRegistry
import com.example.multiagent.access.ControlledAppItem
import com.example.multiagent.access.KnownAppsCatalog
import com.example.multiagent.access.ScreenAutomationController
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.CharacterIdentity
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.RihadRishaWakeMatcher
import com.example.multiagent.character.VoiceGender as CharacterVoiceGender
import com.example.multiagent.features.AppSwitchAndTypingFeature
import com.example.multiagent.features.BusyModeFeature
import com.example.multiagent.features.CartoonQuality
import com.example.multiagent.features.OutgoingCommFeature
import com.example.multiagent.flow.RishaCoreState
import com.example.multiagent.flow.RishaStage
import com.example.multiagent.live.LiveScreenControlManager
import com.example.multiagent.mode.AppExecutionContext
import com.example.multiagent.mode.DetectedLanguage
import com.example.multiagent.mode.MultiLangAvroParser
import com.example.multiagent.mode.RishaUnifiedCommandProcessor
import com.example.multiagent.network.AiNetworkClient
import com.example.multiagent.network.AiProviderOption
import com.example.multiagent.network.SecureKeyRepository
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.rules.RishaCommandGate
import com.example.multiagent.rules.RishaWakeMatcher
import com.example.multiagent.rules.UniversalAppAccessManager
import com.example.multiagent.scan.SafeRishaScanner
import com.example.multiagent.scan.ScanReport
import com.example.multiagent.security.ActionGuard as SecurityActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision as SecurityGuardDecision
import com.example.multiagent.security.InputSource
import com.example.multiagent.security.VoiceAcousticProfiler
import com.example.multiagent.security.VoiceAuthStatus
import com.example.multiagent.security.VoiceLockGuard
import com.example.multiagent.security.VoiceVerificationResult
import com.example.multiagent.setup.OwnerVoiceChecker
import com.example.multiagent.setup.PermissionStatusSnapshot
import com.example.multiagent.setup.RishaPermissionController
import com.example.multiagent.setup.SetupStep
import com.example.multiagent.setup.StrictVoiceGatedCommandRunner
import com.example.multiagent.ui.PersonaVoicePreset
import com.example.multiagent.ui.RishaVoicePresets
import com.example.multiagent.unified.RishaStyleMode
import com.example.multiagent.unified.StyleAutoDetector
import com.example.multiagent.voice.AutoPersonaSelector
import com.example.multiagent.voice.PersonaId
import com.example.multiagent.voice.PersonaVoiceConfig
import com.example.multiagent.voice.TuiAndBanterLineBuilder
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MultiAgentViewModel"
private const val LEGACY_DEFAULT_PINNED_MEMORY = "ব্যবহারকারীর নাম: নিহান | মোড: BYOK এজেন্ট"
private const val DEFAULT_PINNED_MEMORY = "প্রধান AI: $AGENT_NAME | মোড: Firebase AI"
private val DEFAULT_MEMORY_ITEMS =
  listOf("ব্যস্ত থাকলে জরুরি কল/মেসেজ আগে জানান", "কাজ শেষে সারাংশ বলুন")

data class ApiKeyUiState(
  val input: String = "",
  val isAuthenticated: Boolean = true,
  val isVerifying: Boolean = false,
  val statusMessage: String = "Firebase AI Logic সক্রিয় আছে — কোনো API Key প্রয়োজন নেই।",
  val isSuccess: Boolean = true,
)

data class MultiAgentUiState(
  val killSwitchEngaged: Boolean = false,
  val sessionActionCount: Int = 0,
  val serviceConnected: Boolean = false,
  val currentPackage: String? = null,
  val selectedPersona: AgentPersona = AgentPersona.CALM_STRATEGIST,
  val selectedGender: VoiceGender = VoiceGender.BOY,
  val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
  val useCloudGeminiTts: Boolean = true,
  val isSynthesizingCloudTts: Boolean = false,
  val isSpeaking: Boolean = false,
  val isListening: Boolean = false,
  val activeVoiceLabel: String = "",
  val commandInput: String = "",
  val userName: String = "",
  val pinnedMemory: String = DEFAULT_PINNED_MEMORY,
  val memoryItems: List<String> = DEFAULT_MEMORY_ITEMS,
  val busyModeEnabled: Boolean = false,
  val busyPendingCount: Int = 0,
  val cartoonQuality: CartoonQuality = CartoonQuality.HIGH_2K,
  val characterActivity: CharacterActivity = CharacterActivity.IDLE,
  val voicePitch: Float = 0.98f,
  val voiceSpeechRate: Float = 0.96f,
  val statusMessage: String = "প্রস্তুত",
  val aiVisualState: AiVisualState = AiVisualState.IDLE,
  val aiResponseState: AiResponseState = AiResponseState.Idle,
  val aiChatTurns: List<AiChatTurn> = emptyList(),
  val pendingActionConfirmation: SecurityGuardDecision.RequireConfirmation? = null,
  val voiceLockState: VoiceLockUiState = VoiceLockUiState(),
  val controlledApps: List<ControlledAppItem> = KnownAppsCatalog.defaultApps,
  val wakeWordOnlyVoice: Boolean = true,
  val permittedUniversalApps: List<String> = emptyList(),
  val rishaStage: RishaStage = RishaStage.CALIBRATING,
  val executionContext: AppExecutionContext = AppExecutionContext.INSIDE_APP,
  val lastDetectedLanguage: DetectedLanguage = DetectedLanguage.BANGLA,
  val scanReport: ScanReport? = null,
  val isScanningDevice: Boolean = false,
  val liveTalkingEnabled: Boolean = true,
  val allowScreenControlWhenScreenOff: Boolean = false,
  val keepAwakeWhileTalking: Boolean = false,
  val setupStep: SetupStep = SetupStep.READY,
  val permissionSnapshot: PermissionStatusSnapshot =
    PermissionStatusSnapshot(
      canDrawOverlayOverview = false,
      isNotificationAccessEnabled = false,
      messageOptionEnabled = false,
      notificationOptionEnabled = false,
      overviewOptionEnabled = false,
    ),
  val apiKeyState: ApiKeyUiState = ApiKeyUiState(),
  val activeAiProvider: AiProviderOption = AiProviderOption.GEMINI,
  val savedProviderKeys: Map<AiProviderOption, Boolean> = emptyMap(),
  val auditEntries: List<AuditLogEntry> = emptyList(),
) {
  fun toRishaCoreState(): RishaCoreState {
    val charGender =
      if (selectedGender == VoiceGender.GIRL) CharacterVoiceGender.FEMALE
      else CharacterVoiceGender.MALE
    val charTier =
      when (cartoonQuality) {
        CartoonQuality.ULTRA_4K -> RenderTier.ULTRA_4K
        CartoonQuality.HIGH_2K -> RenderTier.HIGH_2K
        CartoonQuality.LITE -> RenderTier.LITE
      }
    val activeActivity = if (isSpeaking) CharacterActivity.TALKING else characterActivity
    val stageStatus =
      if (rishaStage == RishaStage.CALIBRATING && statusMessage == "প্রস্তুত") {
        "রিশা প্রস্তুত হচ্ছে..."
      } else {
        statusMessage
      }
    return RishaCoreState(
      assistantName = AGENT_NAME_BN,
      userCallName = userName.trim().ifBlank { "আপনি" },
      stage = rishaStage,
      gender = charGender,
      activity = activeActivity,
      tier = charTier,
      statusText = stageStatus,
    )
  }

  private companion object {
    const val AGENT_NAME_BN = "রিশা"
  }
}

data class VoiceLockUiState(
  val enabled: Boolean = false,
  val isEnrolled: Boolean = false,
  val sampleCount: Int = 0,
  val isRecordingSample: Boolean = false,
  val lastVerification: VoiceVerificationResult? = null,
)

private data class VoiceAndMemoryState(
  val persona: AgentPersona,
  val gender: VoiceGender,
  val ttsStatus: TtsStatus,
  val useCloudGeminiTts: Boolean,
  val isSynthesizingCloudTts: Boolean,
  val isSpeaking: Boolean,
  val isListening: Boolean,
  val activeVoiceLabel: String,
  val commandInput: String,
  val userName: String,
  val pinnedMemory: String,
  val memoryItems: List<String>,
  val busyModeEnabled: Boolean,
  val busyPendingCount: Int,
  val cartoonQuality: CartoonQuality,
  val voicePitch: Float,
  val voiceSpeechRate: Float,
  val statusMessage: String,
)

private data class SystemGuardState(
  val killSwitch: Boolean,
  val sessionActionCount: Int,
  val connected: Boolean,
  val currentPackage: String?,
  val entries: List<AuditLogEntry>,
  val liveSettings: Triple<Boolean, Boolean, Boolean>,
)

class MultiAgentViewModel(application: Application) : AndroidViewModel(application) {

  private val ttsManager = TtsPersonaManager(application)
  private val excitedSpeaker = PlayfulExcitedSpeaker(ttsManager)
  private val audioPlayer = AudioBytesPlayer(application)
  private val voiceRecognizer = VoiceCommandRecognizer(application)
  private val apiKeyGate = ApiKeyGate(application)
  private val firebaseAiAssistant = FirebaseAiAssistant()
  private val securityGuard = SecurityActionGuard()
  private val voiceLockGuard = VoiceLockGuard()
  private val enrolledVoiceVectors = mutableListOf<FloatArray>()
  private val appAccessRegistry = AppAccessRegistry()
  private val screenAutomationController =
    ScreenAutomationController(application, appAccessRegistry, securityGuard)
  private val universalAppAccessManager = UniversalAppAccessManager(application, securityGuard)
  private val rishaCommandGate = RishaCommandGate(securityGuard)
  private val unifiedCommandProcessor = RishaUnifiedCommandProcessor(securityGuard)
  private val safeScanner = SafeRishaScanner(application, securityGuard)
  private val liveScreenControlManager = LiveScreenControlManager(application, securityGuard)
  private val permissionController = RishaPermissionController(application)
  private val ownerVoiceChecker = OwnerVoiceChecker()
  private val strictVoiceCommandRunner = StrictVoiceGatedCommandRunner(securityGuard, ownerVoiceChecker)
  private val secureKeyRepository = SecureKeyRepository(application)
  private val busyModeFeature = BusyModeFeature()
  private val outgoingCommFeature = OutgoingCommFeature()
  private val appSwitchAndTypingFeature = AppSwitchAndTypingFeature { actionName, target, text ->
    val cleanedTarget = target.trim()
    val cleanedText = text?.trim().orEmpty()
    when (actionName) {
      "OPEN_APP" ->
        dispatchSecurityAction(
          AgentActionRequest(
            type = AgentActionType.OPEN_APP,
            source = InputSource.USER_DIRECT,
            target = cleanedTarget,
            summary = "অ্যাপ খোলা: $cleanedTarget",
          )
        )
      "TYPE_TEXT" ->
        dispatchSecurityAction(
          AgentActionRequest(
            type = AgentActionType.TYPE_TEXT,
            source = InputSource.USER_DIRECT,
            target = cleanedText,
            summary = "টেক্সট প্রস্তুত ($cleanedTarget): $cleanedText",
          )
        )
    }
  }
  private val appAccessPrefs =
    application.getSharedPreferences("multiagent_app_access", Context.MODE_PRIVATE)
  private val memoryPrefs =
    application.getSharedPreferences("multiagent_memory_prefs", Context.MODE_PRIVATE)
  private val userProfilePrefs =
    application.getSharedPreferences("multiagent_user_profile", Context.MODE_PRIVATE)

  private val selectedPersona = MutableStateFlow(AgentPersona.CALM_STRATEGIST)
  private val selectedGender = MutableStateFlow(VoiceGender.GIRL)
  private val useCloudGeminiTts = MutableStateFlow(true)
  private val isSynthesizingCloudTts = MutableStateFlow(false)
  private val busyModeEnabled = MutableStateFlow(false)
  private val busyPendingCount = MutableStateFlow(0)
  private val cartoonQuality = MutableStateFlow(CartoonQuality.HIGH_2K)
  private val voicePitch = MutableStateFlow(0.98f)
  private val voiceSpeechRate = MutableStateFlow(0.96f)
  private val memoryItems = MutableStateFlow(DEFAULT_MEMORY_ITEMS)
  private val commandInput = MutableStateFlow("")
  private var activeSpeechJob: Job? = null
  private var activeAiJob: Job? = null
  private val aiTurnIdGenerator = AtomicLong(1L)
  private val aiResponseState = MutableStateFlow<AiResponseState>(AiResponseState.Idle)
  private val aiChatTurns = MutableStateFlow<List<AiChatTurn>>(emptyList())
  private val pendingActionConfirmation =
    MutableStateFlow<SecurityGuardDecision.RequireConfirmation?>(null)
  private var pendingControlledTypePayload: Pair<String, String>? = null
  private var pendingCleanupFilePath: String? = null
  private val voiceLockState = MutableStateFlow(VoiceLockUiState())
  private val characterActivity = MutableStateFlow(CharacterActivity.IDLE)
  private val wakeWordOnlyVoice = MutableStateFlow(true)
  private val lastDetectedLanguage = MutableStateFlow(DetectedLanguage.BANGLA)
  private val scanReport = MutableStateFlow<ScanReport?>(null)
  private val isScanningDevice = MutableStateFlow(false)
  private val liveControlSettings = MutableStateFlow(Triple(true, false, false))
  private val permissionSnapshotFlow = MutableStateFlow(permissionController.getSnapshot())
  private val activeAiProviderFlow = MutableStateFlow(secureKeyRepository.getActiveProvider())
  private val savedProviderPresenceFlow =
    MutableStateFlow(
      secureKeyRepository.getAllKeys().mapValues { (_, v) -> v.isNotBlank() }
    )
  private val rishaStage =
    MutableStateFlow(
      if (userProfilePrefs.getBoolean(KEY_RISHA_CALIBRATED, false)) RishaStage.READY_MAIN
      else RishaStage.CALIBRATING
    )
  private val initialAllowedPackages: Set<String> =
    appAccessPrefs.getStringSet(KEY_ALLOWED_PACKAGES, emptySet()).orEmpty().also { saved ->
      KnownAppsCatalog.defaultApps.forEach { appItem ->
        appAccessRegistry.setAppAllowed(appItem.packageName, saved.contains(appItem.packageName))
      }
    }
  private val controlledApps =
    MutableStateFlow(
      KnownAppsCatalog.defaultApps.map { item ->
        item.copy(isAllowed = initialAllowedPackages.contains(item.packageName))
      }
    )
  private val initialUniversalPackages: List<String> =
    appAccessPrefs.getStringSet(KEY_UNIVERSAL_APPS, emptySet()).orEmpty().sorted().also { saved ->
      saved.forEach { pkg -> universalAppAccessManager.grantApp(pkg) }
    }
  private val permittedUniversalApps = MutableStateFlow(initialUniversalPackages)
  private val initialUserName = userProfilePrefs.getString(KEY_USER_NAME, "").orEmpty().trim()
  private val userName = MutableStateFlow(initialUserName)
  private val savedUserName = MutableStateFlow(initialUserName)
  private val pinnedMemory =
    MutableStateFlow(
      memoryPrefs
        .getString(KEY_PINNED_MEMORY, DEFAULT_PINNED_MEMORY)
        ?.takeUnless { it == LEGACY_DEFAULT_PINNED_MEMORY }
        ?: DEFAULT_PINNED_MEMORY
    )
  private val statusMessage = MutableStateFlow("প্রস্তুত")

  private val hasInitialKey = apiKeyGate.hasSavedKey()
  private val apiKeyState =
    MutableStateFlow(
      ApiKeyUiState(
        input = "",
        isAuthenticated = true,
        statusMessage =
          if (hasInitialKey) {
            "Firebase AI ও সংরক্ষিত Cloud Voice Key সক্রিয়।"
          } else {
            "Firebase AI Logic সক্রিয় আছে — কোনো API Key প্রয়োজন নেই।"
          },
        isSuccess = true,
      )
    )

  init {
    AuditLogger.log(
      source = "ControlCenter",
      message = "MultiAgent console initialized.",
      severity = AuditSeverity.INFO,
    )
  }

  private val voiceAndMemoryFlow =
    combine(
      combine(
        selectedPersona,
        selectedGender,
        ttsManager.status,
        combine(ttsManager.isSpeaking, audioPlayer.isPlaying) { ttsSpeaking, audioPlaying ->
          ttsSpeaking || audioPlaying
        },
        voiceRecognizer.isListening,
      ) { persona, gender, status, speaking, listening ->
        VoiceRuntime(persona, gender, status, speaking, listening)
      },
      combine(useCloudGeminiTts, isSynthesizingCloudTts, ttsManager.activeVoiceLabel) {
        cloudEnabled,
        synthesizing,
        voiceLabel ->
        Triple(cloudEnabled, synthesizing, voiceLabel)
      },
      commandInput,
      combine(userName, pinnedMemory, memoryItems) { name, memory, items ->
        Triple(name, memory, items)
      },
      combine(
        busyModeEnabled,
        voicePitch,
        voiceSpeechRate,
        statusMessage,
        combine(cartoonQuality, busyPendingCount) { quality, pendingCount ->
          quality to pendingCount
        },
      ) { busy, pitch, rate, status, featurePair ->
        ProfileTuning(busy, pitch, rate, status, featurePair.first, featurePair.second)
      },
    ) { voice, cloudAndLabel, input, profileAndMemory, tuning ->
      VoiceAndMemoryState(
        persona = voice.persona,
        gender = voice.gender,
        ttsStatus = voice.status,
        useCloudGeminiTts = cloudAndLabel.first,
        isSynthesizingCloudTts = cloudAndLabel.second,
        isSpeaking = voice.isSpeaking,
        isListening = voice.isListening,
        activeVoiceLabel = cloudAndLabel.third,
        commandInput = input,
        userName = profileAndMemory.first,
        pinnedMemory = profileAndMemory.second,
        memoryItems = profileAndMemory.third,
        busyModeEnabled = tuning.busy,
        busyPendingCount = tuning.busyPendingCount,
        cartoonQuality = tuning.cartoonQuality,
        voicePitch = tuning.pitch,
        voiceSpeechRate = tuning.rate,
        statusMessage = tuning.status,
      )
    }

  private val systemGuardFlow =
    combine(
      combine(ActionGuard.shared.killSwitchEngaged, liveControlSettings) { kill, live -> kill to live },
      ActionGuard.shared.sessionActionCount,
      AgentAccessibilityService.isConnected,
      AgentAccessibilityService.currentPackage,
      AuditLogger.entries,
    ) { killAndLive, count, connected, pkg, entries ->
      SystemGuardState(
        killSwitch = killAndLive.first,
        sessionActionCount = count,
        connected = connected,
        currentPackage = pkg,
        entries = entries,
        liveSettings = killAndLive.second,
      )
    }

  val uiState: StateFlow<MultiAgentUiState> =
    combine(
        voiceAndMemoryFlow,
        systemGuardFlow,
        apiKeyState,
        combine(
          aiResponseState,
          aiChatTurns,
          pendingActionConfirmation,
          voiceLockState,
          combine(
            characterActivity,
            controlledApps,
            wakeWordOnlyVoice,
            permittedUniversalApps,
            rishaStage,
          ) { activity, apps, wakeOnly, universalApps, stage ->
            RulesAndAppsState(activity, apps, wakeOnly, universalApps, stage)
          },
        ) { resp, turns, pending, lock, rulesAndApps ->
          OverlayState(
            resp,
            turns,
            pending,
            lock,
            rulesAndApps,
          )
        },
      ) { voice, system, keyState, overlay ->
        val (respState, turns, pendingConfirm, lockState, rulesAndApps) = overlay
        val isAiThinking =
          respState is AiResponseState.Loading || respState is AiResponseState.Streaming
        val visualState =
          when {
            system.killSwitch -> AiVisualState.KILLED
            keyState.isVerifying ||
              voice.isSynthesizingCloudTts ||
              lockState.isRecordingSample ||
              isAiThinking -> AiVisualState.THINKING
            !keyState.isAuthenticated -> AiVisualState.LOCKED
            voice.isListening -> AiVisualState.LISTENING
            voice.isSpeaking -> AiVisualState.SPEAKING
            else -> AiVisualState.IDLE
          }
        val activeExecCtx =
          if (
            system.currentPackage == null ||
              system.currentPackage == getApplication<Application>().packageName
          ) {
            AppExecutionContext.INSIDE_APP
          } else {
            AppExecutionContext.OUTSIDE_OVERLAY
          }
        val currentSnap = permissionSnapshotFlow.value
        val computedSetupStep =
          when {
            !keyState.isAuthenticated -> SetupStep.API_KEY
            lockState.enabled && !lockState.isEnrolled -> SetupStep.VOICE_ENROLLMENT
            !currentSnap.messageOptionEnabled &&
              !currentSnap.notificationOptionEnabled &&
              !currentSnap.overviewOptionEnabled &&
              !system.connected -> SetupStep.PERMISSIONS
            else -> SetupStep.READY
          }
        MultiAgentUiState(
          killSwitchEngaged = system.killSwitch,
          sessionActionCount = system.sessionActionCount,
          serviceConnected = system.connected,
          currentPackage = system.currentPackage,
          selectedPersona = voice.persona,
          selectedGender = voice.gender,
          ttsStatus = voice.ttsStatus,
          useCloudGeminiTts = voice.useCloudGeminiTts,
          isSynthesizingCloudTts = voice.isSynthesizingCloudTts,
          isSpeaking = voice.isSpeaking,
          isListening = voice.isListening,
          activeVoiceLabel = voice.activeVoiceLabel,
          commandInput = voice.commandInput,
          userName = voice.userName,
          pinnedMemory = voice.pinnedMemory,
          memoryItems = voice.memoryItems,
          busyModeEnabled = voice.busyModeEnabled,
          busyPendingCount = voice.busyPendingCount,
          cartoonQuality = voice.cartoonQuality,
          characterActivity = rulesAndApps.characterActivity,
          voicePitch = voice.voicePitch,
          voiceSpeechRate = voice.voiceSpeechRate,
          statusMessage = voice.statusMessage,
          aiVisualState = visualState,
          aiResponseState = respState,
          aiChatTurns = turns,
          pendingActionConfirmation = pendingConfirm,
          voiceLockState = lockState,
          controlledApps = rulesAndApps.controlledApps,
          wakeWordOnlyVoice = rulesAndApps.wakeWordOnlyVoice,
          permittedUniversalApps = rulesAndApps.permittedUniversalApps,
          rishaStage = rulesAndApps.rishaStage,
          executionContext = activeExecCtx,
          lastDetectedLanguage = lastDetectedLanguage.value,
          scanReport = scanReport.value,
          isScanningDevice = isScanningDevice.value,
          liveTalkingEnabled = system.liveSettings.first,
          allowScreenControlWhenScreenOff = system.liveSettings.second,
          keepAwakeWhileTalking = system.liveSettings.third,
          setupStep = computedSetupStep,
          permissionSnapshot = currentSnap,
          apiKeyState = keyState,
          activeAiProvider = activeAiProviderFlow.value,
          savedProviderKeys = savedProviderPresenceFlow.value,
          auditEntries = system.entries,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MultiAgentUiState(),
      )

  private fun greetingPrefix(): String {
    val displayUserName = savedUserName.value.trim()
    return if (displayUserName.isNotEmpty()) "$displayUserName, " else ""
  }

  fun onCommandInputChange(value: String) {
    commandInput.value = value
  }

  fun onUserNameChange(value: String) {
    userName.value = value
  }

  fun saveUserName() {
    val cleanedName = userName.value.trim()
    userProfilePrefs.edit().putString(KEY_USER_NAME, cleanedName).apply()
    userName.value = cleanedName
    savedUserName.value = cleanedName
    val msg =
      if (cleanedName.isNotEmpty()) {
        "ইউজারের নাম '$cleanedName' সংরক্ষিত হয়েছে।"
      } else {
        "ইউজারের নাম খালি রাখা হয়েছে।"
      }
    statusMessage.value = msg
    AuditLogger.log("UserProfile", msg, AuditSeverity.INFO)
    if (cleanedName.isNotEmpty()) {
      speakWithActiveVoice("${greetingPrefix()}তোমার নাম সংরক্ষণ করা হয়েছে।")
    }
  }

  fun onPinnedMemoryChange(value: String) {
    pinnedMemory.value = value
    memoryPrefs.edit().putString(KEY_PINNED_MEMORY, value).apply()
  }

  fun clearPinnedMemory() {
    pinnedMemory.value = ""
    memoryPrefs.edit().putString(KEY_PINNED_MEMORY, "").apply()
    statusMessage.value = "পিনড মেমোরি মুছে ফেলা হয়েছে।"
    AuditLogger.log("Memory", "পিনড মেমোরি মুছে ফেলা হয়েছে।", AuditSeverity.INFO)
  }

  fun onApiKeyInputChange(value: String) {
    apiKeyState.value = apiKeyState.value.copy(input = value)
  }

  fun onOpenAiStudioGuide() {
    AuditLogger.log("ApiKeyGate", "Opened Google AI Studio guide link.", AuditSeverity.INFO)
    excitedSpeaker.speakExcited(
      "চলো! Google AI Studio খুলে দিচ্ছি, এখান থেকে API Key নিয়ে এসো!"
    )
  }

  fun verifyAndEnterWithApiKey() {
    val raw = apiKeyState.value.input
    if (apiKeyState.value.isVerifying) return
    apiKeyState.value =
      apiKeyState.value.copy(
        isVerifying = true,
        statusMessage = "API Key যাচাই করা হচ্ছে…",
      )

    viewModelScope.launch {
      val result = apiKeyGate.verifyKey(raw)
      result.fold(
        onSuccess = { msg ->
          apiKeyState.value =
            ApiKeyUiState(
              input = "",
              isAuthenticated = true,
              isVerifying = false,
              statusMessage = msg,
              isSuccess = true,
            )
          statusMessage.value = "প্রস্তুত"
          AuditLogger.log("ApiKeyGate", "নিজস্ব API Key দিয়ে লগইন সফল।", AuditSeverity.SUCCESS)
          excitedSpeaker.onApiKeySuccessThenPermissions(savedUserName.value)
        },
        onFailure = { error ->
          val msg = error.message ?: "যাচাই ব্যর্থ হয়েছে।"
          apiKeyState.value =
            apiKeyState.value.copy(
              isAuthenticated = false,
              isVerifying = false,
              statusMessage = msg,
              isSuccess = false,
            )
          AuditLogger.log("ApiKeyGate", msg, AuditSeverity.BLOCKED)
          excitedSpeaker.onWrongOption("API Key", savedUserName.value)
        },
      )
    }
  }

  fun enterWithFirebaseAi() {
    apiKeyState.value =
      ApiKeyUiState(
        input = "",
        isAuthenticated = true,
        isVerifying = false,
        statusMessage = "Firebase AI Logic সক্রিয় আছে — কোনো API Key প্রয়োজন নেই।",
        isSuccess = true,
      )
    statusMessage.value = "প্রস্তুত"
    AuditLogger.log("FirebaseAI", "Firebase AI Logic সেশন চালু হয়েছে।", AuditSeverity.SUCCESS)
  }

  fun logoutAndClearApiKey() {
    apiKeyGate.clearKey()
    activeAiJob?.cancel()
    voiceRecognizer.stopListening()
    audioPlayer.stop()
    ttsManager.stop()
    apiKeyState.value =
      ApiKeyUiState(
        input = "",
        isAuthenticated = false,
        isVerifying = false,
        statusMessage = "লগআউট হয়েছে। নতুন API Key দিন অথবা Firebase Gemini দিয়ে প্রবেশ করুন।",
        isSuccess = false,
      )
    AuditLogger.log("ApiKeyGate", "লগআউট হয়েছে; কাস্টম API Key মুছে ফেলা হয়েছে।", AuditSeverity.INFO)
  }

  fun selectPersona(persona: AgentPersona) {
    selectedPersona.value = persona
    val preset = presetForPersona(persona)
    voicePitch.value = preset.pitch
    voiceSpeechRate.value = preset.speechRate
    ttsManager.configure(persona, selectedGender.value, preset.pitch, preset.speechRate)
    AuditLogger.log(
      source = "Persona",
      message = "Switched persona -> ${persona.displayName}",
      severity = AuditSeverity.INFO,
    )
  }

  fun selectVoicePreset(preset: PersonaVoicePreset) {
    val persona =
      when (preset.id) {
        "calm" -> AgentPersona.CALM_STRATEGIST
        "romantic" -> AgentPersona.CUTE_ROMANTIC
        "scout" -> AgentPersona.ENERGETIC_SCOUT
        "villain" -> AgentPersona.VILLAIN
        else -> AgentPersona.CALM_STRATEGIST
      }
    selectedPersona.value = persona
    voicePitch.value = preset.pitch
    voiceSpeechRate.value = preset.speechRate
    ttsManager.configure(persona, selectedGender.value, preset.pitch, preset.speechRate)
    AuditLogger.log(
      source = "VoicePreset",
      message = "Selected preset -> ${preset.label}",
      severity = AuditSeverity.INFO,
    )
  }

  fun onVoicePitchChange(pitch: Float) {
    voicePitch.value = pitch
    ttsManager.configure(selectedPersona.value, selectedGender.value, pitch, voiceSpeechRate.value)
  }

  fun onVoiceRateChange(rate: Float) {
    voiceSpeechRate.value = rate
    ttsManager.configure(selectedPersona.value, selectedGender.value, voicePitch.value, rate)
  }

  fun selectCartoonQuality(quality: CartoonQuality) {
    cartoonQuality.value = quality
    val msg = "কার্টুন অ্যানিমেশন কোয়ালিটি ${quality.label} নির্বাচিত হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("CartoonStage", msg, AuditSeverity.INFO)
  }

  fun selectRenderTier(tier: RenderTier) {
    val quality =
      when (tier) {
        RenderTier.ULTRA_4K -> CartoonQuality.ULTRA_4K
        RenderTier.HIGH_2K -> CartoonQuality.HIGH_2K
        RenderTier.LITE -> CartoonQuality.LITE
      }
    selectCartoonQuality(quality)
  }

  fun selectCharacterActivity(activity: CharacterActivity) {
    characterActivity.value = activity
    val msg = "ক্যারেক্টার অ্যাক্টিভিটি: ${activity.label}"
    statusMessage.value = msg
    AuditLogger.log("CharacterStage", msg, AuditSeverity.INFO)
  }

  fun selectCharacterGender(gender: CharacterVoiceGender) {
    val mapped =
      when (gender) {
        CharacterVoiceGender.MALE -> VoiceGender.BOY
        CharacterVoiceGender.FEMALE -> VoiceGender.GIRL
      }
    selectGender(mapped)
  }

  fun requestOpenAppFeature(appNameOrPackage: String) {
    appSwitchAndTypingFeature.requestOpenApp(appNameOrPackage.trim())
  }

  fun requestTypeTextFeature(textToType: String) {
    appSwitchAndTypingFeature.requestTypeText("active_input", textToType.trim())
  }

  fun requestOutgoingCall(recipient: String) {
    val draft = outgoingCommFeature.prepareCall(recipient)
    dispatchSecurityAction(
      AgentActionRequest(
        type = AgentActionType.MAKE_CALL,
        source = InputSource.USER_DIRECT,
        target = draft.recipient,
        summary = "কল শুরু (${draft.channel}): ${draft.recipient}",
      )
    )
  }

  fun requestOutgoingMessage(recipient: String, body: String) {
    val draft = outgoingCommFeature.prepareMessage(recipient, body)
    if (draft.recipient.isBlank()) {
      dispatchSecurityAction(
        AgentActionRequest(
          type = AgentActionType.SEND_MESSAGE,
          source = InputSource.USER_DIRECT,
          target = "",
          summary = "মেসেজ পাঠানো",
        )
      )
      return
    }
    val combinedTarget =
      if (draft.messageBody.isBlank()) draft.recipient else "${draft.recipient} ${draft.messageBody}"
    dispatchSecurityAction(
      AgentActionRequest(
        type = AgentActionType.SEND_MESSAGE,
        source = InputSource.USER_DIRECT,
        target = combinedTarget,
        summary = "মেসেজ (${draft.recipient}): ${draft.messageBody.ifBlank { "(খালি বার্তা)" }}",
      )
    )
  }

  fun announceBusySummary() {
    val summary = busyModeFeature.buildFreeTimeSummary()
    busyPendingCount.value = busyModeFeature.pendingCount()
    statusMessage.value = summary
    AuditLogger.log("BusyMode", summary, AuditSeverity.INFO)
    speakWithActiveVoice("${greetingPrefix()}$summary")
  }

  fun toggleBusyMode(enabled: Boolean) {
    busyModeEnabled.value = enabled
    if (!enabled && busyModeFeature.pendingCount() > 0) {
      val summary = busyModeFeature.buildFreeTimeSummary()
      busyPendingCount.value = busyModeFeature.pendingCount()
      val fullMsg = "Busy Mode বন্ধ হয়েছে। $summary"
      statusMessage.value = fullMsg
      AuditLogger.log("BusyMode", fullMsg, AuditSeverity.INFO)
      speakWithActiveVoice("${greetingPrefix()}$fullMsg")
    } else {
      val msg = if (enabled) "Busy Mode চালু হয়েছে।" else "Busy Mode বন্ধ হয়েছে।"
      statusMessage.value = msg
      AuditLogger.log("BusyMode", "Busy Mode set to $enabled", AuditSeverity.INFO)
    }
  }

  fun setKillSwitchEnabled(enabled: Boolean) {
    if (enabled != ActionGuard.shared.killSwitchEngaged.value) {
      toggleKillSwitch()
    }
  }

  fun deleteMemoryItem(index: Int) {
    val current = memoryItems.value
    if (index in current.indices) {
      memoryItems.value = current.toMutableList().apply { removeAt(index) }
      AuditLogger.log("Memory", "Deleted pinned memory #$index", AuditSeverity.INFO)
    }
  }

  fun testVoiceFromProfile() {
    val preset = presetForPersona(selectedPersona.value)
    speakWithActiveVoice("${greetingPrefix()}এটি ${preset.label} ভয়েস টেস্ট।")
  }

  fun presetForPersona(persona: AgentPersona): PersonaVoicePreset {
    val id =
      when (persona) {
        AgentPersona.CALM_STRATEGIST -> "calm"
        AgentPersona.CUTE_ROMANTIC -> "romantic"
        AgentPersona.ENERGETIC_SCOUT -> "scout"
        AgentPersona.VILLAIN -> "villain"
      }
    return RishaVoicePresets.list.first { it.id == id }
  }

  fun selectGender(gender: VoiceGender) {
    selectedGender.value = gender
    ttsManager.configure(
      selectedPersona.value,
      gender,
      voicePitch.value,
      voiceSpeechRate.value,
    )
    AuditLogger.log(
      source = "Persona",
      message = "Switched voice timber -> ${gender.displayName}",
      severity = AuditSeverity.INFO,
    )
  }

  fun toggleCloudGeminiTts(enabled: Boolean) {
    useCloudGeminiTts.value = enabled
    AuditLogger.log(
      source = "TtsRouter",
      message =
        if (enabled) "Gemini Cloud TTS enabled (on-device fallback active)."
        else "Switched to on-device TtsPersonaManager.",
      severity = AuditSeverity.INFO,
    )
  }

  fun previewVoice() {
    speakWithActiveVoice("${greetingPrefix()}${selectedPersona.value.sampleLine}")
  }

  private fun speakWithActiveVoice(text: String) {
    if (!liveScreenControlManager.isLiveTalkingEnabled) {
      return
    }
    val persona = selectedPersona.value
    val gender = selectedGender.value
    val savedKey = apiKeyGate.getSavedKey()

    activeSpeechJob?.cancel()
    isSynthesizingCloudTts.value = false

    if (!useCloudGeminiTts.value || savedKey.isBlank()) {
      ttsManager.speak(text, persona, gender)
      return
    }

    activeSpeechJob =
      viewModelScope.launch {
        isSynthesizingCloudTts.value = true
        val result =
          GeminiTtsClient(savedKey).synthesizeSpeech(
            text = text,
            persona = persona,
            gender = gender,
            userName = savedUserName.value,
          )
        isSynthesizingCloudTts.value = false

        if (ActionGuard.shared.killSwitchEngaged.value) {
          return@launch
        }

        result.fold(
          onSuccess = { audio ->
            AuditLogger.log(
              source = "GeminiTtsClient",
              message =
                "Playing Gemini TTS (${persona.displayName}, ${gender.displayName}, ${audio.mimeType}).",
              severity = AuditSeverity.SUCCESS,
            )
            ttsManager.stop()
            audioPlayer.playAudio(audio.bytes, audio.mimeType)
          },
          onFailure = { err ->
            AuditLogger.log(
              source = "GeminiTtsClient",
              message = "Cloud TTS fallback (${err.message ?: "error"}); using local TTS.",
              severity = AuditSeverity.INFO,
            )
            ttsManager.speak(text, persona, gender)
          },
        )
      }
  }

  fun onMicrophonePermissionDenied() {
    val msg = "আগে মাইক্রোফোন পারমিশন Allow করুন।"
    statusMessage.value = msg
    AuditLogger.log("Permissions", msg, AuditSeverity.BLOCKED)
    excitedSpeaker.onPermissionNeeded("মাইক্রোফোন", savedUserName.value)
  }

  fun toggleVoiceLock(enabled: Boolean) {
    if (enabled && !voiceLockGuard.isEnrolled()) {
      voiceLockState.value = voiceLockState.value.copy(enabled = true)
      val msg = "Voice Lock সক্রিয় করা হয়েছে। আগে অন্তত ২টি ভয়েস স্যাম্পল রেকর্ড করুন।"
      statusMessage.value = msg
      AuditLogger.log("VoiceLock", msg, AuditSeverity.INFO)
      return
    }
    voiceLockState.value = voiceLockState.value.copy(enabled = enabled)
    val msg = if (enabled) "Voice Lock সুরক্ষা চালু হয়েছে।" else "Voice Lock সুরক্ষা বন্ধ হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("VoiceLock", msg, AuditSeverity.INFO)
  }

  fun enrollOwnerVoiceSample() {
    if (voiceLockState.value.isRecordingSample) return
    if (ActionGuard.shared.killSwitchEngaged.value) {
      val msg = "কিল সুইচ সক্রিয় আছে; ভয়েস এনরোলমেন্ট বন্ধ।"
      statusMessage.value = msg
      AuditLogger.log("VoiceLock", msg, AuditSeverity.BLOCKED)
      return
    }
    ttsManager.stop()
    voiceRecognizer.stopListening()
    voiceLockState.value = voiceLockState.value.copy(isRecordingSample = true)
    statusMessage.value = "ভয়েস স্যাম্পল রেকর্ড হচ্ছে… (~২ সেকেন্ড স্পষ্টভাবে কথা বলুন)"

    viewModelScope.launch {
      val captureResult = VoiceAcousticProfiler.captureFromMicrophone()
      captureResult.fold(
        onFailure = { err ->
          voiceLockState.value = voiceLockState.value.copy(isRecordingSample = false)
          val msg = err.localizedMessage ?: "মাইক্রোফোন অডিও রেকর্ড করা যায়নি।"
          statusMessage.value = msg
          AuditLogger.log("VoiceLock", msg, AuditSeverity.BLOCKED)
        },
        onSuccess = { sample ->
          if (sample.isTooShortOrNoisy || !voiceLockGuard.enrollSample(sample.fingerprint)) {
            val rejected =
              VoiceVerificationResult(
                status = VoiceAuthStatus.SPOOF_OR_NOISE_REJECTED,
                score = 0f,
                message = "Audio sample too short or noisy.",
              )
            voiceLockState.value =
              voiceLockState.value.copy(isRecordingSample = false, lastVerification = rejected)
            val msg = "শব্দ খুব কম বা ছোট ছিল। স্পষ্টভাবে কথা বলে আবার চেষ্টা করুন।"
            statusMessage.value = msg
            AuditLogger.log("VoiceLock", msg, AuditSeverity.BLOCKED)
          } else {
            enrolledVoiceVectors.add(sample.featureVector)
            ownerVoiceChecker.enrollOwnerVoiceSample(sample.fingerprint)
            val enrolledNow = voiceLockGuard.isEnrolled()
            val count = voiceLockGuard.sampleCount()
            voiceLockState.value =
              voiceLockState.value.copy(
                isRecordingSample = false,
                isEnrolled = enrolledNow,
                sampleCount = count,
                enabled = if (enrolledNow) true else voiceLockState.value.enabled,
                lastVerification = null,
              )
            val msg =
              if (enrolledNow) {
                "Owner ভয়েস প্রোফাইল সেভ হয়েছে ($count স্যাম্পল) এবং Voice Lock চালু।"
              } else {
                "ভয়েস স্যাম্পল ১/২ সংরক্ষিত হয়েছে। সম্পন্ন করতে আরেকটি স্যাম্পল দিন।"
              }
            statusMessage.value = msg
            AuditLogger.log("VoiceLock", msg, AuditSeverity.SUCCESS)
          }
        },
      )
    }
  }

  fun verifyOwnerVoiceSample() {
    if (voiceLockState.value.isRecordingSample) return
    if (ActionGuard.shared.killSwitchEngaged.value) {
      val msg = "কিল সুইচ সক্রিয় আছে; ভয়েস ভেরিফিকেশন বন্ধ।"
      statusMessage.value = msg
      AuditLogger.log("VoiceLock", msg, AuditSeverity.BLOCKED)
      return
    }
    if (!voiceLockGuard.isEnrolled()) {
      val notEnrolled = voiceLockGuard.verifySpeaker(0f)
      voiceLockState.value = voiceLockState.value.copy(lastVerification = notEnrolled)
      statusMessage.value = notEnrolled.message
      AuditLogger.log("VoiceLock", notEnrolled.message, AuditSeverity.BLOCKED)
      return
    }

    ttsManager.stop()
    voiceRecognizer.stopListening()
    voiceLockState.value = voiceLockState.value.copy(isRecordingSample = true)
    statusMessage.value = "ভয়েস যাচাই চলছে… (~২ সেকেন্ড কথা বলুন)"

    viewModelScope.launch {
      val captureResult = VoiceAcousticProfiler.captureFromMicrophone()
      captureResult.fold(
        onFailure = { err ->
          voiceLockState.value = voiceLockState.value.copy(isRecordingSample = false)
          val msg = err.localizedMessage ?: "ভয়েস ভেরিফিকেশন ব্যর্থ হয়েছে।"
          statusMessage.value = msg
          AuditLogger.log("VoiceLock", msg, AuditSeverity.BLOCKED)
        },
        onSuccess = { sample ->
          val similarity =
            VoiceAcousticProfiler.computeSimilarity(enrolledVoiceVectors, sample.featureVector)
          val verification =
            voiceLockGuard.verifySpeaker(
              similarityScore = similarity,
              isSingleUtteranceTooShort = sample.isTooShortOrNoisy,
            )
          voiceLockState.value =
            voiceLockState.value.copy(
              isRecordingSample = false,
              lastVerification = verification,
            )
          statusMessage.value = verification.message
          val severity =
            if (verification.status == VoiceAuthStatus.VERIFIED_OWNER) AuditSeverity.SUCCESS
            else AuditSeverity.BLOCKED
          AuditLogger.log("VoiceLock", verification.message, severity)
          if (verification.status == VoiceAuthStatus.VERIFIED_OWNER) {
            speakWithActiveVoice("${greetingPrefix()}আপনার কণ্ঠস্বর সফলভাবে যাচাই হয়েছে।")
          }
        },
      )
    }
  }

  fun clearVoiceLockEnrollment() {
    voiceLockGuard.clearEnrollment()
    ownerVoiceChecker.resetOwnerVoice()
    enrolledVoiceVectors.clear()
    voiceLockState.value = VoiceLockUiState()
    val msg = "Voice Lock এনরোলমেন্ট মুছে ফেলা হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("VoiceLock", msg, AuditSeverity.INFO)
  }

  fun startVoiceCommand() {
    if (!apiKeyState.value.isAuthenticated) {
      statusMessage.value = "প্রথমে নিজের API Key দিয়ে লগইন করুন।"
      return
    }
    if (ActionGuard.shared.killSwitchEngaged.value) {
      val msg = "কিল সুইচ সক্রিয় আছে; ভয়েস কমান্ড বন্ধ।"
      statusMessage.value = msg
      AuditLogger.log("ActionGuard", msg, AuditSeverity.BLOCKED)
      return
    }

    ttsManager.stop()
    statusMessage.value = "শুনছে… কমান্ড বলুন"
    AuditLogger.log("VoiceInput", "Listening for voice command…", AuditSeverity.INFO)

    voiceRecognizer.startListening(
      onResult = { spokenText, acousticSample ->
        if (voiceLockState.value.enabled) {
          val similarity =
            VoiceAcousticProfiler.computeSimilarity(
              enrolledVectors = enrolledVoiceVectors,
              candidate = acousticSample.featureVector,
            )
          val verification =
            voiceLockGuard.verifySpeaker(
              similarityScore = similarity,
              isSingleUtteranceTooShort = acousticSample.isTooShortOrNoisy,
            )
          voiceLockState.value = voiceLockState.value.copy(lastVerification = verification)
          if (verification.status != VoiceAuthStatus.VERIFIED_OWNER) {
            val blockedMsg = "Voice Lock ব্লকড: ${verification.message}"
            statusMessage.value = blockedMsg
            AuditLogger.log("VoiceLock", blockedMsg, AuditSeverity.BLOCKED)
            speakWithActiveVoice("${greetingPrefix()}কণ্ঠস্বর যাচাই হয়নি, কমান্ড বন্ধ রাখা হয়েছে।")
            return@startListening
          }
          val (strictAllowed, strictMsg) =
            strictVoiceCommandRunner.runIfOwnerVoiceVerified(
              commandText = spokenText,
              source = InputSource.USER_DIRECT,
              voiceSimilarityScore = similarity,
              isTooShortOrNoise = acousticSample.isTooShortOrNoisy,
            )
          if (!strictAllowed) {
            statusMessage.value = strictMsg
            AuditLogger.log("StrictVoice", strictMsg, AuditSeverity.BLOCKED)
            speakWithActiveVoice("${greetingPrefix()}$strictMsg")
            return@startListening
          }
          AuditLogger.log("VoiceLock", verification.message, AuditSeverity.SUCCESS)
        }

        val calledIdentity = RihadRishaWakeMatcher.detectCalledIdentity(spokenText)
        if (calledIdentity != null) {
          selectCharacterGender(calledIdentity.gender)
        }

        if (wakeWordOnlyVoice.value) {
          if (calledIdentity == CharacterIdentity.RIHAD) {
            val stripped = RihadRishaWakeMatcher.stripCharacterName(spokenText)
            if (stripped.isEmpty()) {
              val greeting = "হ্যাঁ, আমি রিহাদ। কী করতে হবে বলুন?"
              statusMessage.value = greeting
              AuditLogger.log("RihadGate", "Wake word triggered: \"$spokenText\"", AuditSeverity.SUCCESS)
              speakWithActiveVoice("${greetingPrefix()}$greeting")
              return@startListening
            }
            AuditLogger.log("VoiceInput", "Rihad wake verified: \"$stripped\"", AuditSeverity.SUCCESS)
            commandInput.value = stripped
            submitCommand()
            return@startListening
          }
          val outcome = rishaCommandGate.processUserInput(spokenText, InputSource.USER_DIRECT)
          val cleanCmd = outcome.cleanCommand
          if (cleanCmd == null) {
            val displayMsg =
              if (outcome.replyOrBlockReason.contains("Wake word")) {
                TuiAndBanterLineBuilder.buildTuBanterReply(
                  persona = toPersonaId(selectedPersona.value),
                  rawUserText = spokenText,
                  isBlockedOrMissingWake = true,
                )
              } else {
                outcome.replyOrBlockReason
              }
            statusMessage.value = displayMsg
            AuditLogger.log("RishaGate", displayMsg, AuditSeverity.BLOCKED)
            if (outcome.shouldSpeak) {
              speakWithActiveVoice("${greetingPrefix()}$displayMsg")
            }
            return@startListening
          }
          if (cleanCmd == "হ্যাঁ, আমি রিশা। কী করতে হবে বলুন?") {
            statusMessage.value = cleanCmd
            AuditLogger.log("RishaGate", "Wake word triggered: \"$spokenText\"", AuditSeverity.SUCCESS)
            speakWithActiveVoice("${greetingPrefix()}$cleanCmd")
            return@startListening
          }
          AuditLogger.log("VoiceInput", "Wake verified: \"$cleanCmd\"", AuditSeverity.SUCCESS)
          commandInput.value = cleanCmd
          submitCommand()
          return@startListening
        }

        AuditLogger.log("VoiceInput", "Recognized: \"$spokenText\"", AuditSeverity.SUCCESS)
        commandInput.value = spokenText
        submitCommand()
      },
      onError = { errorMsg ->
        statusMessage.value = errorMsg
        AuditLogger.log("VoiceInput", errorMsg, AuditSeverity.BLOCKED)
      },
    )
  }

  fun stopVoiceCommand() {
    voiceRecognizer.stopListening()
    statusMessage.value = "ভয়েস ইনপুট বন্ধ হয়েছে।"
  }

  fun toggleKillSwitch() {
    if (ActionGuard.shared.killSwitchEngaged.value) {
      ActionGuard.shared.resetKillSwitch()
      securityGuard.isKillSwitchEnabled = false
      statusMessage.value = "নতুন সেশন শুরু হয়েছে।"
      ttsManager.speak(
        "${greetingPrefix()}নতুন সেশন শুরু হয়েছে।",
        selectedPersona.value,
        selectedGender.value,
      )
    } else {
      activeAiJob?.cancel()
      activeSpeechJob?.cancel()
      isSynthesizingCloudTts.value = false
      pendingActionConfirmation.value = null
      voiceRecognizer.stopListening()
      audioPlayer.stop()
      ActionGuard.shared.engageKillSwitch("কিল সুইচ চালু হয়েছে!")
      securityGuard.isKillSwitchEnabled = true
      statusMessage.value = "কিল সুইচ চালু হয়েছে!"
      excitedSpeaker.onKillSwitchPressed(savedUserName.value)
    }
  }

  fun triggerSafeAction(action: SafeAction) {
    if (!apiKeyState.value.isAuthenticated) {
      statusMessage.value = "প্রথমে কন্ট্রোল প্যানেলে প্রবেশ করুন।"
      return
    }

    if (action == SafeAction.STOP) {
      activeAiJob?.cancel()
      activeSpeechJob?.cancel()
      isSynthesizingCloudTts.value = false
      pendingActionConfirmation.value = null
      voiceRecognizer.stopListening()
      audioPlayer.stop()
      ActionGuard.shared.engageKillSwitch("কিল সুইচ চালু হয়েছে!")
      securityGuard.isKillSwitchEnabled = true
      statusMessage.value = "কিল সুইচ চালু হয়েছে!"
      excitedSpeaker.onKillSwitchPressed(savedUserName.value)
      return
    }

    val greetingPrefix = greetingPrefix()
    val service = AgentAccessibilityService.getInstance()
    if (service != null) {
      when (val result = service.performSafeAction(action)) {
        is SafeActionResult.Denied -> {
          statusMessage.value = result.reason
          speakWithActiveVoice("${greetingPrefix}${result.reason}")
        }
        is SafeActionResult.Executed -> {
          val ok = result.succeeded
          val reply =
            if (ok) {
              "$AGENT_NAME: ${greetingPrefix}${action.name} সম্পন্ন হয়েছে।"
            } else {
              "$AGENT_NAME: ${greetingPrefix}অ্যাকশন সম্পন্ন করা যায়নি।"
            }
          statusMessage.value = reply
          speakWithActiveVoice(reply)
        }
      }
      return
    }

    val decision =
      ActionGuard.shared.evaluate(action, AgentAccessibilityService.currentPackage.value)
    when (decision) {
      is GuardDecision.Denied -> {
        statusMessage.value = decision.reason
        speakWithActiveVoice("${greetingPrefix}${decision.reason}")
      }
      is GuardDecision.Allowed -> {
        val notice = "আগে Accessibility সেটিংস থেকে Allow করুন।"
        statusMessage.value = notice
        AuditLogger.log(
          source = "Dispatcher",
          message = notice,
          severity = AuditSeverity.BLOCKED,
        )
        excitedSpeaker.onPermissionNeeded("Accessibility", savedUserName.value)
      }
    }
  }

  fun submitCommand() {
    if (!apiKeyState.value.isAuthenticated) {
      statusMessage.value = "প্রথমে নিজের API Key দিয়ে লগইন করুন।"
      return
    }

    val rawInput = commandInput.value.trim()
    commandInput.value = ""

    if (rawInput.isEmpty()) {
      statusMessage.value = "কমান্ড চেনা যায়নি। সঠিক অপশন বা কমান্ড বেছে নিন।"
      excitedSpeaker.onWrongOption("কমান্ড", savedUserName.value)
      return
    }

    val detectedLang = MultiLangAvroParser.detectLanguage(rawInput)
    lastDetectedLanguage.value = detectedLang

    if (AdultContentGuard.containsAdultOr18Plus(rawInput)) {
      val refusal =
        if (detectedLang == DetectedLanguage.ENGLISH) {
          "I cannot discuss or handle 18+ content."
        } else {
          AdultContentGuard.safeRefusalMessage()
        }
      statusMessage.value = refusal
      AuditLogger.log("AdultContentGuard", "Blocked 18+/adult input.", AuditSeverity.BLOCKED)
      speakWithActiveVoice(refusal)
      return
    }

    val currentPkg = AgentAccessibilityService.currentPackage.value
    val execCtx =
      if (currentPkg == null || currentPkg == getApplication<Application>().packageName) {
        AppExecutionContext.INSIDE_APP
      } else {
        AppExecutionContext.OUTSIDE_OVERLAY
      }

    val currentVoiceConfig =
      PersonaVoiceConfig(
        persona = toPersonaId(selectedPersona.value),
        isFemaleVoice = selectedGender.value == VoiceGender.GIRL,
        useGeminiCloudVoice = useCloudGeminiTts.value,
      )
    val autoVoice =
      AutoPersonaSelector.autoSelect(
        commandOrContext = rawInput,
        currentConfig = currentVoiceConfig,
        isBusyMode = busyModeEnabled.value,
      )
    if (autoVoice.isFemaleVoice != currentVoiceConfig.isFemaleVoice) {
      selectGender(if (autoVoice.isFemaleVoice) VoiceGender.GIRL else VoiceGender.BOY)
    }
    if (autoVoice.persona != currentVoiceConfig.persona) {
      selectPersona(fromPersonaId(autoVoice.persona))
    } else {
      val currentStyle =
        when (selectedPersona.value) {
          AgentPersona.VILLAIN -> RishaStyleMode.VILLAIN
          AgentPersona.CUTE_ROMANTIC -> RishaStyleMode.CUTE_ROMANTIC
          AgentPersona.CALM_STRATEGIST -> RishaStyleMode.CALM_STRATEGIST
          AgentPersona.ENERGETIC_SCOUT -> RishaStyleMode.ENERGETIC
        }
      val detectedStyle = StyleAutoDetector.detectStyle(rawInput, currentStyle)
      if (detectedStyle != currentStyle) {
        val mappedPersona =
          when (detectedStyle) {
            RishaStyleMode.VILLAIN -> AgentPersona.VILLAIN
            RishaStyleMode.CUTE_ROMANTIC -> AgentPersona.CUTE_ROMANTIC
            RishaStyleMode.CALM_STRATEGIST -> AgentPersona.CALM_STRATEGIST
            RishaStyleMode.ENERGETIC -> AgentPersona.ENERGETIC_SCOUT
          }
        selectPersona(mappedPersona)
      }
    }

    val calledIdentity = RihadRishaWakeMatcher.detectCalledIdentity(rawInput)
    if (calledIdentity != null) {
      selectCharacterGender(calledIdentity.gender)
    }

    val raw =
      if (RishaWakeMatcher.isCallingRisha(rawInput) || RihadRishaWakeMatcher.isCallingEither(rawInput)) {
        val unified =
          unifiedCommandProcessor.process(
            rawInput = rawInput,
            source = InputSource.USER_DIRECT,
            executionContext = execCtx,
            ownerVoiceVerified = true,
          )
        val stripped =
          if (calledIdentity == CharacterIdentity.RIHAD) {
            RihadRishaWakeMatcher.stripCharacterName(rawInput)
          } else {
            RishaWakeMatcher.stripWakeName(rawInput)
          }
        if (stripped.isEmpty()) {
          val identityName = (calledIdentity ?: CharacterIdentity.RISHA).banglaName
          val wakeReply =
            if (calledIdentity == CharacterIdentity.RIHAD) {
              "হ্যাঁ, আমি $identityName। কী করতে হবে বলুন?"
            } else {
              unified.responseText.ifBlank { "হ্যাঁ, আমি রিশা। কী করতে হবে বলুন?" }
            }
          statusMessage.value = wakeReply
          AuditLogger.log("RishaGate", "Wake greeting (${detectedLang.label}, ${execCtx.banglaLabel}).", AuditSeverity.SUCCESS)
          speakWithActiveVoice("${greetingPrefix()}$wakeReply")
          return
        }
        stripped
      } else {
        rawInput
      }

    val normalized = MultiLangAvroParser.normalizeCommand(raw)
    AuditLogger.log(
      "Command",
      "Dispatched [${detectedLang.label} | ${execCtx.banglaLabel}]: \"$raw\"",
      AuditSeverity.INFO,
    )

    when {
      normalized.contains("stop") || normalized.contains("থাম") || normalized.contains("kill") ->
        triggerSafeAction(SafeAction.STOP)
      normalized.contains("back") || normalized.contains("পিছ") || normalized.contains("ব্যাক") ->
        triggerSafeAction(SafeAction.BACK)
      normalized.contains("home") || normalized.contains("হোম") ->
        triggerSafeAction(SafeAction.HOME)
      normalized.contains("notif") ||
        normalized.contains("নোটিফ") ||
        normalized.contains("alerts") -> triggerSafeAction(SafeAction.NOTIFICATIONS)
      normalized.startsWith("speak ") || normalized.startsWith("say ") -> {
        if (ActionGuard.shared.killSwitchEngaged.value) {
          val msg = "কিল সুইচ সক্রিয় আছে; সব অ্যাকশন বন্ধ।"
          statusMessage.value = msg
          AuditLogger.log("ActionGuard", msg, AuditSeverity.BLOCKED)
          return
        }
        val spokenPayload = raw.substringAfter(' ').trim()
        if (spokenPayload.isEmpty()) {
          statusMessage.value = "কমান্ড চেনা যায়নি। সঠিক অপশন বা কমান্ড বেছে নিন।"
          excitedSpeaker.onWrongOption(raw, savedUserName.value)
        } else {
          statusMessage.value = "কথা বলা হচ্ছে: $spokenPayload"
          speakWithActiveVoice("${greetingPrefix()}$spokenPayload")
        }
      }
      normalized.contains("ব্যস্ত") || normalized.contains("busy") -> {
        toggleBusyMode(true)
        speakWithActiveVoice("${greetingPrefix()}ব্যস্ত মোড চালু করা হয়েছে।")
      }
      normalized.contains("ঘুর") || normalized.contains("হাঁট") || normalized == "walk" -> {
        selectCharacterActivity(CharacterActivity.WALKING)
        speakWithActiveVoice("${greetingPrefix()}আমি এখন ঘুরে বেড়াচ্ছি।")
      }
      normalized.contains("খেল") || normalized == "play" -> {
        selectCharacterActivity(CharacterActivity.PLAYING)
        speakWithActiveVoice("${greetingPrefix()}চলো, একটু খেলি!")
      }
      normalized.contains("খা") || normalized == "eat" -> {
        selectCharacterActivity(CharacterActivity.EATING)
        speakWithActiveVoice("${greetingPrefix()}আমি এখন খাচ্ছি।")
      }
      normalized.contains("মজা") || normalized == "fun" -> {
        selectCharacterActivity(CharacterActivity.FUN)
        speakWithActiveVoice("${greetingPrefix()}দারুণ মজা হচ্ছে!")
      }
      normalized.contains("scan") || normalized.contains("স্ক্যান") -> {
        runSafeDeviceScan()
      }
      else -> {
        val intentRequest = parseIntentActionRequest(raw, normalized)
        if (intentRequest != null) {
          dispatchSecurityAction(intentRequest)
        } else {
          askGemini(raw)
        }
      }
    }
  }

  private fun parseIntentActionRequest(raw: String, normalizedAvro: String = raw.lowercase(Locale.getDefault())): AgentActionRequest? {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase(Locale.getDefault())
    return when {
      lower.startsWith("open ") || lower.startsWith("অ্যাপ খোলো ") || normalizedAvro.startsWith("open ") -> {
        val target =
          if (lower.startsWith("open ") || lower.startsWith("অ্যাপ খোলো ")) {
            trimmed.substringAfter(' ').removePrefix("খোলো ").trim()
          } else {
            normalizedAvro.removePrefix("open ").trim()
          }
        AgentActionRequest(
          type = AgentActionType.OPEN_APP,
          source = InputSource.USER_DIRECT,
          target = target,
          summary = "অ্যাপ খোলা: $target",
        )
      }
      normalizedAvro.endsWith(" open") || lower.endsWith(" খোলো") -> {
        val target =
          if (lower.endsWith(" খোলো")) trimmed.removeSuffix(" খোলো").trim()
          else normalizedAvro.removeSuffix(" open").trim()
        if (target.isBlank()) null
        else
          AgentActionRequest(
            type = AgentActionType.OPEN_APP,
            source = InputSource.USER_DIRECT,
            target = target,
            summary = "অ্যাপ খোলা: $target",
          )
      }
      lower.startsWith("call ") || lower.startsWith("কল করো ") || normalizedAvro.startsWith("call ") -> {
        val target =
          if (lower.startsWith("call ") || lower.startsWith("কল করো ")) {
            trimmed.substringAfter(' ').removePrefix("করো ").trim()
          } else {
            normalizedAvro.removePrefix("call ").trim()
          }
        AgentActionRequest(
          type = AgentActionType.MAKE_CALL,
          source = InputSource.USER_DIRECT,
          target = target,
          summary = "কল শুরু: $target",
        )
      }
      lower == "answer call" || lower == "কল ধরো" -> {
        AgentActionRequest(
          type = AgentActionType.ANSWER_CALL,
          source = InputSource.USER_DIRECT,
          target = "incoming_call",
          summary = "ইনকামিং কল রিসিভ করা",
        )
      }
      lower.startsWith("send message ") || lower.startsWith("মেসেজ পাঠাও ") -> {
        val target =
          if (lower.startsWith("send message ")) {
            trimmed.removeRange(0, "send message ".length).trim()
          } else {
            trimmed.removeRange(0, "মেসেজ পাঠাও ".length).trim()
          }
        AgentActionRequest(
          type = AgentActionType.SEND_MESSAGE,
          source = InputSource.USER_DIRECT,
          target = target,
          summary = "মেসেজ পাঠানো: $target",
        )
      }
      lower.startsWith("type ") || lower.startsWith("লেখো ") || normalizedAvro.startsWith("type ") -> {
        val target = trimmed.substringAfter(' ').trim()
        AgentActionRequest(
          type = AgentActionType.TYPE_TEXT,
          source = InputSource.USER_DIRECT,
          target = target,
          summary = "টেক্সট লেখা: $target",
        )
      }
      lower.startsWith("click ") || lower.startsWith("ক্লিক করো ") -> {
        val target = trimmed.substringAfter(' ').removePrefix("করো ").trim()
        AgentActionRequest(
          type = AgentActionType.CLICK_UI,
          source = InputSource.USER_DIRECT,
          target = target,
          summary = "UI ক্লিক: $target",
        )
      }
      else -> null
    }
  }

  private fun dispatchSecurityAction(request: AgentActionRequest) {
    if (
      !liveScreenControlManager.isScreenInteractive() &&
        !liveScreenControlManager.allowScreenControlWhenScreenOff
    ) {
      val msg = "স্ক্রিন অফ অবস্থায় স্ক্রিন কন্ট্রোল বন্ধ রাখা হয়েছে। স্ক্রিন অন করুন বা অপশন চালু করুন।"
      statusMessage.value = msg
      AuditLogger.log("LiveScreen", msg, AuditSeverity.BLOCKED)
      speakWithActiveVoice("${greetingPrefix()}$msg")
      return
    }
    when (val decision = securityGuard.evaluate(request)) {
      SecurityGuardDecision.Allow -> {
        AuditLogger.log("SecurityGuard", "Allowed ${request.type}: ${request.target}", AuditSeverity.SUCCESS)
        executeApprovedSecurityAction(request)
      }
      is SecurityGuardDecision.RequireConfirmation -> {
        pendingActionConfirmation.value = decision
        val msg = "নিরাপত্তা নিশ্চিতকরণ প্রয়োজন: ${request.summary}"
        statusMessage.value = msg
        AuditLogger.log("SecurityGuard", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}এই কাজটি করার আগে আপনার অনুমোদন প্রয়োজন।")
      }
      is SecurityGuardDecision.Block -> {
        val displayReason =
          if (decision.reason.contains("Repeated action", ignoreCase = true)) {
            TuiAndBanterLineBuilder.buildTuBanterReply(
              persona = toPersonaId(selectedPersona.value),
              rawUserText = request.summary,
              isRepeatedOrSlow = true,
            )
          } else {
            decision.reason
          }
        statusMessage.value = displayReason
        AuditLogger.log("SecurityGuard", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}$displayReason")
      }
    }
  }

  private fun toPersonaId(persona: AgentPersona): PersonaId =
    when (persona) {
      AgentPersona.VILLAIN -> PersonaId.VILLAIN
      AgentPersona.CUTE_ROMANTIC -> PersonaId.CUTE_ROMANTIC
      AgentPersona.CALM_STRATEGIST -> PersonaId.CALM_STRATEGIST
      AgentPersona.ENERGETIC_SCOUT -> PersonaId.ENERGETIC_SCOUT
    }

  private fun fromPersonaId(id: PersonaId): AgentPersona =
    when (id) {
      PersonaId.VILLAIN -> AgentPersona.VILLAIN
      PersonaId.CUTE_ROMANTIC -> AgentPersona.CUTE_ROMANTIC
      PersonaId.CALM_STRATEGIST -> AgentPersona.CALM_STRATEGIST
      PersonaId.ENERGETIC_SCOUT -> AgentPersona.ENERGETIC_SCOUT
    }

  fun approvePendingSecurityAction() {
    val pending = pendingActionConfirmation.value ?: return
    pendingActionConfirmation.value = null
    when (val decision = securityGuard.approveAndRecord(pending.request)) {
      SecurityGuardDecision.Allow -> {
        AuditLogger.log(
          "SecurityGuard",
          "User approved ${pending.request.type}: ${pending.request.target}",
          AuditSeverity.SUCCESS,
        )
        executeApprovedSecurityAction(pending.request)
      }
      is SecurityGuardDecision.Block -> {
        statusMessage.value = decision.reason
        AuditLogger.log("SecurityGuard", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}${decision.reason}")
      }
      is SecurityGuardDecision.RequireConfirmation -> Unit
    }
  }

  val securityActionGuard: SecurityActionGuard
    get() = securityGuard

  val securityVoiceLockGuard: VoiceLockGuard
    get() = voiceLockGuard

  val securityOwnerVoiceChecker: OwnerVoiceChecker
    get() = ownerVoiceChecker

  val setupPermissionController: RishaPermissionController
    get() = permissionController

  val multiProviderKeyRepository: SecureKeyRepository
    get() = secureKeyRepository

  fun selectAiProvider(provider: AiProviderOption) {
    secureKeyRepository.saveActiveProvider(provider)
    activeAiProviderFlow.value = provider
    val msg = "এআই প্রোভাইডার পরিবর্তন: ${provider.displayName}"
    statusMessage.value = msg
    AuditLogger.log("AiProvider", msg, AuditSeverity.INFO)
  }

  fun saveProviderApiKey(provider: AiProviderOption, key: String) {
    secureKeyRepository.saveKey(provider, key)
    secureKeyRepository.saveActiveProvider(provider)
    activeAiProviderFlow.value = provider
    savedProviderPresenceFlow.value =
      secureKeyRepository.getAllKeys().mapValues { (_, v) -> v.isNotBlank() }
    val msg = "${provider.displayName}-এর API Key সেভ হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("AiProvider", msg, AuditSeverity.SUCCESS)
  }

  fun completeSetupWizard(apiKey: String) {
    val cleanKey = apiKey.trim()
    permissionSnapshotFlow.value = permissionController.getSnapshot()
    activeAiProviderFlow.value = secureKeyRepository.getActiveProvider()
    savedProviderPresenceFlow.value =
      secureKeyRepository.getAllKeys().mapValues { (_, v) -> v.isNotBlank() }
    val enrolledByChecker = ownerVoiceChecker.isOwnerEnrolled()
    if (enrolledByChecker && !voiceLockState.value.isEnrolled) {
      voiceLockState.value =
        voiceLockState.value.copy(
          enabled = true,
          isEnrolled = true,
          sampleCount = maxOf(2, voiceLockState.value.sampleCount),
        )
    }
    if (cleanKey.isNotBlank()) {
      val currentProvider = secureKeyRepository.getActiveProvider()
      secureKeyRepository.saveKey(currentProvider, cleanKey)
      savedProviderPresenceFlow.value =
        secureKeyRepository.getAllKeys().mapValues { (_, v) -> v.isNotBlank() }
      if (currentProvider == AiProviderOption.GEMINI) {
        onApiKeyInputChange(cleanKey)
        verifyAndEnterWithApiKey()
      } else {
        enterWithFirebaseAi()
      }
    } else {
      enterWithFirebaseAi()
    }
    rishaStage.value = RishaStage.READY_MAIN
    userProfilePrefs.edit().putBoolean(KEY_RISHA_CALIBRATED, true).apply()
    val msg = "রিশা সেটআপ ও ভয়েস গেট সম্পন্ন হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("SetupWizard", msg, AuditSeverity.SUCCESS)
  }

  fun executeApprovedActionFromUi(request: AgentActionRequest) {
    AuditLogger.log("RishaJarvis", "Executing approved action: ${request.summary}", AuditSeverity.SUCCESS)
    executeApprovedSecurityAction(request)
  }

  fun speakReplyFromUi(reply: String) {
    val clean = reply.trim()
    if (clean.isNotEmpty()) {
      statusMessage.value = clean
      speakWithActiveVoice("${greetingPrefix()}$clean")
    }
  }

  fun askGeminiFromUi(prompt: String) {
    val clean = prompt.trim()
    if (clean.isNotEmpty()) {
      askGemini(clean)
    }
  }

  fun finishRishaCalibration() {
    rishaStage.value = RishaStage.READY_MAIN
    userProfilePrefs.edit().putBoolean(KEY_RISHA_CALIBRATED, true).apply()
    val msg = "ক্যালিব্রেশন সম্পন্ন হয়েছে। রিশা এখন কমান্ডের জন্য প্রস্তুত!"
    statusMessage.value = msg
    AuditLogger.log("RishaCore", msg, AuditSeverity.SUCCESS)
    speakWithActiveVoice("${greetingPrefix()}আমি রিশা, এখন পুরোপুরি প্রস্তুত। বলুন কীভাবে সাহায্য করতে পারি?")
  }

  fun runCoreCommand(rawCommand: String) {
    val clean = rawCommand.trim()
    if (clean.isEmpty()) return
    commandInput.value = clean
    submitCommand()
  }

  fun toggleWakeWordOnlyVoice(enabled: Boolean) {
    wakeWordOnlyVoice.value = enabled
    val msg =
      if (enabled) "শুধু 'রিশা' ডাকে ভয়েস সাড়া দেওয়ার নিয়ম চালু হয়েছে।"
      else "রিশা ওয়েক-ওয়ার্ড ছাড়াই সব ভয়েস কমান্ড শোনা হবে।"
    statusMessage.value = msg
    AuditLogger.log("RishaGate", msg, AuditSeverity.INFO)
  }

  fun toggleLiveTalking(enabled: Boolean) {
    liveScreenControlManager.isLiveTalkingEnabled = enabled
    val current = liveControlSettings.value
    liveControlSettings.value = current.copy(first = enabled)
    val msg = if (enabled) "লাইভ টকিং চালু হয়েছে।" else "লাইভ টকিং মিউট করা হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("LiveScreen", msg, AuditSeverity.INFO)
  }

  fun toggleScreenOffControl(enabled: Boolean) {
    liveScreenControlManager.allowScreenControlWhenScreenOff = enabled
    val current = liveControlSettings.value
    liveControlSettings.value = current.copy(second = enabled)
    val msg =
      if (enabled) "স্ক্রিন অফ অবস্থাতেও অনুমোদিত কন্ট্রোল সক্রিয় হয়েছে।"
      else "স্ক্রিন অফ অবস্থায় স্ক্রিন কন্ট্রোল বন্ধ রাখা হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("LiveScreen", msg, AuditSeverity.INFO)
  }

  fun toggleKeepAwakeWhileTalking(enabled: Boolean) {
    liveScreenControlManager.setKeepAwakeWhileTalking(enabled)
    val current = liveControlSettings.value
    liveControlSettings.value = current.copy(third = enabled)
    val msg =
      if (enabled) "কথা বলার সময় WakeLock চালু করা হয়েছে (সর্বোচ্চ ১০ মিনিট)।"
      else "WakeLock বন্ধ করা হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("LiveScreen", msg, AuditSeverity.INFO)
  }

  fun refreshPermissionSnapshot() {
    val snap = permissionController.getSnapshot()
    permissionSnapshotFlow.value = snap
    val msg =
      "পারমিশন স্ট্যাটাস: Overlay=${snap.canDrawOverlayOverview}, Notification=${snap.isNotificationAccessEnabled}"
    statusMessage.value = msg
    AuditLogger.log("Permissions", msg, AuditSeverity.INFO)
  }

  fun toggleMessageOption(enabled: Boolean) {
    permissionController.messageOptionEnabled = enabled
    permissionSnapshotFlow.value = permissionController.getSnapshot()
    statusMessage.value =
      if (enabled) "মেসেজ অপশন চালু হয়েছে।" else "মেসেজ অপশন বন্ধ হয়েছে।"
  }

  fun toggleNotificationOption(enabled: Boolean) {
    permissionController.notificationOptionEnabled = enabled
    permissionSnapshotFlow.value = permissionController.getSnapshot()
    statusMessage.value =
      if (enabled) "নোটিফিকেশন অপশন চালু হয়েছে।" else "নোটিফিকেশন অপশন বন্ধ হয়েছে।"
  }

  fun toggleOverviewOption(enabled: Boolean) {
    permissionController.overviewOptionEnabled = enabled
    permissionSnapshotFlow.value = permissionController.getSnapshot()
    statusMessage.value =
      if (enabled) "ওভারভিউ/ওভারলে অপশন চালু হয়েছে।" else "ওভারভিউ/ওভারলে অপশন বন্ধ হয়েছে।"
  }

  fun openOverlayPermissionSettings() {
    permissionController.openOverviewOverlayPermissionScreen()
    refreshPermissionSnapshot()
  }

  fun openNotificationPermissionSettings() {
    permissionController.openNotificationAccessScreen()
    refreshPermissionSnapshot()
  }

  fun openAccessibilityPermissionSettings() {
    permissionController.openAccessibilityPermissionScreen()
  }

  fun grantUniversalApp(packageOrAppName: String) {
    val clean = packageOrAppName.trim()
    if (clean.isEmpty()) {
      statusMessage.value = "অ্যাপের নাম বা প্যাকেজ লিখুন।"
      return
    }
    val app = getApplication<Application>()
    val pm = app.packageManager
    val resolvedPkg =
      if (clean.contains(".") && pm.getLaunchIntentForPackage(clean) != null) {
        clean
      } else {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val lower = clean.lowercase(Locale.getDefault())
        pm.queryIntentActivities(mainIntent, 0)
          .firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.getDefault())
            val pkg = info.activityInfo.packageName.lowercase(Locale.getDefault())
            label.contains(lower) || pkg.contains(lower)
          }
          ?.activityInfo
          ?.packageName ?: clean
      }
    universalAppAccessManager.grantApp(resolvedPkg)
    persistUniversalApps()
    val msg = "$resolvedPkg ইউনিভার্সাল অ্যাক্সেসে অনুমোদিত হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("UniversalAccess", msg, AuditSeverity.SUCCESS)
  }

  fun revokeUniversalApp(packageName: String) {
    universalAppAccessManager.revokeApp(packageName)
    persistUniversalApps()
    val msg = "$packageName ইউনিভার্সাল অ্যাক্সেস থেকে সরানো হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("UniversalAccess", msg, AuditSeverity.INFO)
  }

  fun grantAllInstalledApps() {
    universalAppAccessManager.grantAllInstalledApps()
    persistUniversalApps()
    val count = permittedUniversalApps.value.size
    val msg = "ডিভাইসের মোট $count টি ইনস্টলড অ্যাপ অনুমোদিত হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("UniversalAccess", msg, AuditSeverity.SUCCESS)
  }

  fun revokeAllUniversalApps() {
    universalAppAccessManager.clearAll()
    persistUniversalApps()
    val msg = "সব ইউনিভার্সাল অ্যাপ অনুমোদন বাতিল করা হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("UniversalAccess", msg, AuditSeverity.INFO)
  }

  fun openUniversalPermittedApp(packageOrAppName: String) {
    val clean = packageOrAppName.trim()
    if (clean.isEmpty()) {
      statusMessage.value = "খোলার জন্য অ্যাপের প্যাকেজ বা নাম লিখুন।"
      return
    }
    val targetPkg =
      universalAppAccessManager.getPermittedPackages().firstOrNull {
        it.equals(clean, ignoreCase = true) || it.lowercase(Locale.getDefault()).contains(clean.lowercase(Locale.getDefault()))
      } ?: clean

    when (val decision = universalAppAccessManager.openAnyPermittedApp(targetPkg)) {
      SecurityGuardDecision.Allow -> {
        val msg = "$AGENT_NAME: ${greetingPrefix()}$targetPkg খোলা হয়েছে।"
        statusMessage.value = msg
        AuditLogger.log("UniversalAccess", msg, AuditSeverity.SUCCESS)
        speakWithActiveVoice(msg)
      }
      is SecurityGuardDecision.RequireConfirmation -> {
        pendingActionConfirmation.value = decision
        statusMessage.value = "নিরাপত্তা নিশ্চিতকরণ প্রয়োজন: $targetPkg"
        AuditLogger.log("UniversalAccess", decision.reason, AuditSeverity.BLOCKED)
      }
      is SecurityGuardDecision.Block -> {
        statusMessage.value = decision.reason
        AuditLogger.log("UniversalAccess", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}${decision.reason}")
      }
    }
  }

  private fun persistUniversalApps() {
    val sorted = universalAppAccessManager.getPermittedPackages().sorted()
    permittedUniversalApps.value = sorted
    appAccessPrefs.edit().putStringSet(KEY_UNIVERSAL_APPS, sorted.toSet()).apply()
  }

  fun toggleControlledAppAccess(packageName: String, allowed: Boolean) {
    appAccessRegistry.setAppAllowed(packageName, allowed)
    appAccessPrefs
      .edit()
      .putStringSet(KEY_ALLOWED_PACKAGES, appAccessRegistry.getAllowedPackages())
      .apply()
    controlledApps.value =
      controlledApps.value.map { item ->
        if (item.packageName == packageName) item.copy(isAllowed = allowed) else item
      }
    val label =
      controlledApps.value.firstOrNull { it.packageName == packageName }?.label ?: packageName
    val msg =
      if (allowed) "$label ($packageName) অটোমেশনের জন্য অনুমোদিত হয়েছে।"
      else "$label ($packageName)-এর অ্যাক্সেস বন্ধ করা হয়েছে।"
    statusMessage.value = msg
    AuditLogger.log("AppAccess", msg, if (allowed) AuditSeverity.SUCCESS else AuditSeverity.INFO)
  }

  fun openControlledApp(packageName: String) {
    val label =
      controlledApps.value.firstOrNull { it.packageName == packageName }?.label ?: packageName
    when (val decision = screenAutomationController.openAllowedApp(packageName)) {
      SecurityGuardDecision.Allow -> {
        val msg = "$AGENT_NAME: ${greetingPrefix()}$label খোলা হয়েছে।"
        statusMessage.value = msg
        AuditLogger.log("AppAccess", msg, AuditSeverity.SUCCESS)
        speakWithActiveVoice(msg)
      }
      is SecurityGuardDecision.RequireConfirmation -> {
        pendingActionConfirmation.value = decision
        statusMessage.value = "নিরাপত্তা নিশ্চিতকরণ প্রয়োজন: $label"
        AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
      }
      is SecurityGuardDecision.Block -> {
        statusMessage.value = decision.reason
        AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}${decision.reason}")
      }
    }
  }

  fun requestControlledType(packageName: String, text: String) {
    val cleanText = text.trim()
    if (cleanText.isEmpty()) {
      val msg = "টাইপ করার জন্য টেক্সট লিখুন।"
      statusMessage.value = msg
      AuditLogger.log("AppAccess", msg, AuditSeverity.BLOCKED)
      return
    }
    val service = AgentAccessibilityService.getInstance()
    if (service == null) {
      val msg = "স্ক্রিনে টাইপ করতে আগে Accessibility Service চালু করুন।"
      statusMessage.value = msg
      AuditLogger.log("AppAccess", msg, AuditSeverity.BLOCKED)
      excitedSpeaker.onPermissionNeeded("Accessibility", savedUserName.value)
      return
    }

    when (
      val decision = screenAutomationController.typeInActiveField(service, packageName, cleanText)
    ) {
      SecurityGuardDecision.Allow -> {
        val msg = "$AGENT_NAME: ${greetingPrefix()}টেক্সট টাইপ সম্পন্ন হয়েছে।"
        statusMessage.value = msg
        AuditLogger.log("AppAccess", msg, AuditSeverity.SUCCESS)
        speakWithActiveVoice(msg)
      }
      is SecurityGuardDecision.RequireConfirmation -> {
        pendingControlledTypePayload = packageName to cleanText
        pendingActionConfirmation.value = decision
        val msg = "নিরাপত্তা নিশ্চিতকরণ প্রয়োজন: ${decision.request.summary}"
        statusMessage.value = msg
        AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}এই টেক্সটটি টাইপ করার আগে অনুমোদন দিন।")
      }
      is SecurityGuardDecision.Block -> {
        statusMessage.value = decision.reason
        AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}${decision.reason}")
      }
    }
  }

  fun requestControlledClick(packageName: String, buttonText: String) {
    val cleanLabel = buttonText.trim()
    if (cleanLabel.isEmpty()) {
      val msg = "ক্লিক করার জন্য বাটনের নাম লিখুন।"
      statusMessage.value = msg
      AuditLogger.log("AppAccess", msg, AuditSeverity.BLOCKED)
      return
    }
    val service = AgentAccessibilityService.getInstance()
    if (service == null) {
      val msg = "বাটন ক্লিক করতে আগে Accessibility Service চালু করুন।"
      statusMessage.value = msg
      AuditLogger.log("AppAccess", msg, AuditSeverity.BLOCKED)
      excitedSpeaker.onPermissionNeeded("Accessibility", savedUserName.value)
      return
    }

    when (val decision = screenAutomationController.clickByText(service, packageName, cleanLabel)) {
      SecurityGuardDecision.Allow -> {
        val msg = "$AGENT_NAME: ${greetingPrefix()}'$cleanLabel' ক্লিক করা হয়েছে।"
        statusMessage.value = msg
        AuditLogger.log("AppAccess", msg, AuditSeverity.SUCCESS)
        speakWithActiveVoice(msg)
      }
      is SecurityGuardDecision.RequireConfirmation -> {
        pendingActionConfirmation.value = decision
        statusMessage.value = "নিরাপত্তা নিশ্চিতকরণ প্রয়োজন: ${decision.request.summary}"
        AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
      }
      is SecurityGuardDecision.Block -> {
        statusMessage.value = decision.reason
        AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}${decision.reason}")
      }
    }
  }

  fun runSafeDeviceScan() {
    if (isScanningDevice.value) return
    isScanningDevice.value = true
    statusMessage.value = "ডিভাইস ও ফাইল স্ক্যান চলছে…"
    AuditLogger.log("SafeScanner", "Started safe device & file scan.", AuditSeverity.INFO)

    viewModelScope.launch {
      val report = withContext(Dispatchers.IO) { safeScanner.scanDeviceOverview() }
      scanReport.value = report
      isScanningDevice.value = false
      val msg =
        "স্ক্যান সম্পন্ন: ${report.installedAppCount}টি অ্যাপ ও ${report.downloadFileCount}টি ফাইল পরীক্ষা হয়েছে।"
      statusMessage.value = msg
      AuditLogger.log("SafeScanner", msg, AuditSeverity.SUCCESS)
      speakWithActiveVoice("${greetingPrefix()}$msg")
    }
  }

  fun requestFileCleanup(filePath: String) {
    val cleanPath = filePath.trim()
    if (cleanPath.isEmpty()) return
    when (val decision = safeScanner.requestFileCleanupConfirmation(cleanPath)) {
      SecurityGuardDecision.Allow -> {
        pendingCleanupFilePath = cleanPath
        executeApprovedSecurityAction(
          AgentActionRequest(
            type = AgentActionType.CLICK_UI,
            source = InputSource.USER_DIRECT,
            target = cleanPath,
            summary = "নির্বাচিত ফাইলটি মুছে ফেলা: $cleanPath",
          )
        )
      }
      is SecurityGuardDecision.RequireConfirmation -> {
        pendingCleanupFilePath = cleanPath
        pendingActionConfirmation.value = decision
        val msg = "ফাইল মুছতে অনুমোদন প্রয়োজন: $cleanPath"
        statusMessage.value = msg
        AuditLogger.log("SafeScanner", msg, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}ফাইলটি মুছে ফেলার আগে অনুমোদন দিন।")
      }
      is SecurityGuardDecision.Block -> {
        statusMessage.value = decision.reason
        AuditLogger.log("SafeScanner", decision.reason, AuditSeverity.BLOCKED)
        speakWithActiveVoice("${greetingPrefix()}${decision.reason}")
      }
    }
  }

  fun cancelPendingSecurityAction() {
    val pending = pendingActionConfirmation.value ?: return
    pendingActionConfirmation.value = null
    pendingControlledTypePayload = null
    pendingCleanupFilePath = null
    val msg = "অ্যাকশনটি বাতিল করা হয়েছে (${pending.request.type.name})।"
    statusMessage.value = msg
    AuditLogger.log("SecurityGuard", msg, AuditSeverity.INFO)
    speakWithActiveVoice("${greetingPrefix()}ঠিক আছে, অ্যাকশনটি বাতিল করা হয়েছে।")
  }

  private fun executeApprovedSecurityAction(request: AgentActionRequest) {
    val app = getApplication<Application>()
    val greeting = greetingPrefix()
    when (request.type) {
      AgentActionType.OPEN_APP -> {
        val pm = app.packageManager
        val directIntent = pm.getLaunchIntentForPackage(request.target)
        val matchedIntent =
          directIntent
            ?: run {
              val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
              val resolved = pm.queryIntentActivities(mainIntent, 0)
              val targetLower = request.target.lowercase(Locale.getDefault())
              val match =
                resolved.firstOrNull { info ->
                  val label = info.loadLabel(pm).toString().lowercase(Locale.getDefault())
                  val pkg = info.activityInfo.packageName.lowercase(Locale.getDefault())
                  label.contains(targetLower) || pkg.contains(targetLower)
                }
              match?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
            }
        if (matchedIntent != null) {
          matchedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          app.startActivity(matchedIntent)
          val msg = "$AGENT_NAME: ${greeting}${request.target} খোলা হয়েছে।"
          statusMessage.value = msg
          speakWithActiveVoice(msg)
        } else {
          val msg = "$AGENT_NAME: ${greeting}'${request.target}' অ্যাপটি পাওয়া যায়নি।"
          statusMessage.value = msg
          AuditLogger.log("Dispatcher", msg, AuditSeverity.BLOCKED)
          speakWithActiveVoice(msg)
        }
      }
      AgentActionType.MAKE_CALL -> {
        val dialIntent =
          Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(request.target)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        val started = runCatching { app.startActivity(dialIntent) }.isSuccess
        val msg =
          if (started) "$AGENT_NAME: ${greeting}${request.target}-এর জন্য ডায়ালার খোলা হয়েছে।"
          else "$AGENT_NAME: ${greeting}ডায়ালার খোলা যায়নি।"
        statusMessage.value = msg
        speakWithActiveVoice(msg)
      }
      AgentActionType.SEND_MESSAGE -> {
        val parts = request.target.split(" ", limit = 2)
        val recipient = parts.getOrNull(0).orEmpty()
        val body = parts.getOrNull(1).orEmpty()
        val smsIntent =
          Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(recipient)}")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        val started = runCatching { app.startActivity(smsIntent) }.isSuccess
        val msg =
          if (started) "$AGENT_NAME: ${greeting}মেসেজ অ্যাপ খোলা হয়েছে।"
          else "$AGENT_NAME: ${greeting}মেসেজ অ্যাপ খোলা যায়নি।"
        statusMessage.value = msg
        speakWithActiveVoice(msg)
      }
      AgentActionType.TYPE_TEXT -> {
        val controlledPayload = pendingControlledTypePayload
        if (controlledPayload != null && controlledPayload.first == request.target) {
          pendingControlledTypePayload = null
          val service = AgentAccessibilityService.getInstance()
          if (service != null) {
            when (
              val decision =
                screenAutomationController.performApprovedTypeInActiveField(
                  service = service,
                  packageName = controlledPayload.first,
                  text = controlledPayload.second,
                )
            ) {
              SecurityGuardDecision.Allow -> {
                val msg = "$AGENT_NAME: ${greeting}স্ক্রিনের ইনপুট ফিল্ডে লেখা হয়েছে।"
                statusMessage.value = msg
                AuditLogger.log("AppAccess", msg, AuditSeverity.SUCCESS)
                speakWithActiveVoice(msg)
              }
              is SecurityGuardDecision.Block -> {
                statusMessage.value = decision.reason
                AuditLogger.log("AppAccess", decision.reason, AuditSeverity.BLOCKED)
                speakWithActiveVoice("${greeting}${decision.reason}")
              }
              is SecurityGuardDecision.RequireConfirmation -> Unit
            }
            return
          }
        }
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("RishaText", request.target))
        val msg = "$AGENT_NAME: ${greeting}টেক্সট ক্লিপবোর্ডে প্রস্তুত করা হয়েছে।"
        statusMessage.value = msg
        speakWithActiveVoice(msg)
      }
      AgentActionType.CLICK_UI,
      AgentActionType.ANSWER_CALL -> {
        val cleanupPath = pendingCleanupFilePath
        if (cleanupPath != null && cleanupPath == request.target) {
          pendingCleanupFilePath = null
          val deleted = runCatching { File(cleanupPath).delete() }.getOrDefault(false)
          val msg =
            if (deleted) {
              "$AGENT_NAME: ${greeting}ফাইলটি নিরাপদভাবে মুছে ফেলা হয়েছে।"
            } else {
              "$AGENT_NAME: ${greeting}ফাইলটি মুছা যায়নি (সিস্টেম পারমিশন সীমাবদ্ধ)।"
            }
          statusMessage.value = msg
          AuditLogger.log(
            "SafeScanner",
            msg,
            if (deleted) AuditSeverity.SUCCESS else AuditSeverity.BLOCKED,
          )
          speakWithActiveVoice(msg)
          if (deleted) {
            runSafeDeviceScan()
          }
          return
        }
        val msg =
          "$AGENT_NAME: ${greeting}অনুমোদিত হয়েছে (${request.type.name}: ${request.target})।"
        statusMessage.value = msg
        speakWithActiveVoice(msg)
      }
    }
  }

  private fun askGemini(prompt: String) {
    if (ActionGuard.shared.killSwitchEngaged.value) {
      val msg = "কিল সুইচ সক্রিয় আছে; সব অ্যাকশন বন্ধ।"
      statusMessage.value = msg
      aiResponseState.value = AiResponseState.Error(msg)
      AuditLogger.log("ActionGuard", msg, AuditSeverity.BLOCKED)
      return
    }

    activeAiJob?.cancel()
    val userTurn =
      AiChatTurn(
        id = aiTurnIdGenerator.getAndIncrement(),
        isUser = true,
        text = prompt,
      )
    aiChatTurns.value = (aiChatTurns.value + userTurn).takeLast(12)
    aiResponseState.value = AiResponseState.Loading
    statusMessage.value = "Gemini উত্তর তৈরি করছে…"
    AuditLogger.log("FirebaseAI", "Sending prompt to Gemini (gemini-4-hydrogen)…", AuditSeverity.INFO)

    activeAiJob =
      viewModelScope.launch {
        try {
          val combinedMemory =
            (listOf(pinnedMemory.value) + memoryItems.value)
              .filter { it.isNotBlank() }
              .joinToString(" | ")
          val activeProvider = activeAiProviderFlow.value
          val customProviderKey = secureKeyRepository.getKey(activeProvider).trim()
          val useExternalClient =
            customProviderKey.isNotBlank() && activeProvider != AiProviderOption.GEMINI

          val replyText =
            if (useExternalClient) {
              val sysPrompt =
                "You are ${CharacterIdentity.fromGender(
                  if (selectedGender.value == VoiceGender.GIRL) CharacterVoiceGender.FEMALE
                  else CharacterVoiceGender.MALE
                ).banglaName}, a helpful Bengali/English Android AI assistant. Persona: ${selectedPersona.value.displayName}. Memory: $combinedMemory"
              AiNetworkClient
                .generateCompanionReply(
                  provider = activeProvider,
                  apiKey = customProviderKey,
                  systemInstruction = sysPrompt,
                  userMessage = prompt,
                )
                .getOrThrow()
            } else {
              firebaseAiAssistant.streamReply(
                userMessage = prompt,
                persona = selectedPersona.value,
                userName = savedUserName.value,
                pinnedMemory = combinedMemory,
                currentPackage = AgentAccessibilityService.currentPackage.value,
                busyModeEnabled = busyModeEnabled.value,
                onPartialText = { partial ->
                  aiResponseState.value = AiResponseState.Streaming(partial)
                },
              )
            }

          if (replyText.isNotBlank()) {
            aiResponseState.value = AiResponseState.Success(replyText)
            val modelTurn =
              AiChatTurn(
                id = aiTurnIdGenerator.getAndIncrement(),
                isUser = false,
                text = replyText,
              )
            aiChatTurns.value = (aiChatTurns.value + modelTurn).takeLast(12)
            statusMessage.value = "$AGENT_NAME উত্তর দিয়েছে।"
            AuditLogger.log(
              if (useExternalClient) activeProvider.displayName else "FirebaseAI",
              "Response received (${replyText.length} chars).",
              AuditSeverity.SUCCESS,
            )
            speakWithActiveVoice(replyText)
          } else {
            val emptyMsg = "AI কোনো উত্তর দেয়নি।"
            aiResponseState.value = AiResponseState.Error(emptyMsg)
            statusMessage.value = emptyMsg
            AuditLogger.log("AiEngine", emptyMsg, AuditSeverity.BLOCKED)
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "AI generation timed out after fallback attempt", e)
          val timeoutMsg = "সময় শেষ হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
          aiResponseState.value = AiResponseState.Error(timeoutMsg)
          statusMessage.value = timeoutMsg
          AuditLogger.log("AiEngine", timeoutMsg, AuditSeverity.BLOCKED)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "AI generation failed", e)
          val errMsg = e.localizedMessage ?: "AI অনুরোধ ব্যর্থ হয়েছে।"
          aiResponseState.value = AiResponseState.Error(errMsg)
          statusMessage.value = errMsg
          AuditLogger.log("AiEngine", errMsg, AuditSeverity.BLOCKED)
        }
      }
  }

  fun clearAiChat() {
    activeAiJob?.cancel()
    firebaseAiAssistant.clearHistory()
    aiChatTurns.value = emptyList()
    aiResponseState.value = AiResponseState.Idle
    statusMessage.value = "চ্যাট ইতিহাস মুছে ফেলা হয়েছে।"
    AuditLogger.log("FirebaseAI", "Cleared AI conversation history.", AuditSeverity.INFO)
  }

  fun clearAuditLog() {
    AuditLogger.clear()
  }

  override fun onCleared() {
    liveScreenControlManager.releaseWakeLock()
    voiceRecognizer.stopListening()
    audioPlayer.stop()
    excitedSpeaker.shutdown()
    ttsManager.release()
    super.onCleared()
  }

  private data class VoiceRuntime(
    val persona: AgentPersona,
    val gender: VoiceGender,
    val status: TtsStatus,
    val isSpeaking: Boolean,
    val isListening: Boolean,
  )

  private data class RulesAndAppsState(
    val characterActivity: CharacterActivity,
    val controlledApps: List<ControlledAppItem>,
    val wakeWordOnlyVoice: Boolean,
    val permittedUniversalApps: List<String>,
    val rishaStage: RishaStage,
  )

  private data class OverlayState(
    val responseState: AiResponseState,
    val chatTurns: List<AiChatTurn>,
    val pendingConfirmation: SecurityGuardDecision.RequireConfirmation?,
    val voiceLockState: VoiceLockUiState,
    val rulesAndApps: RulesAndAppsState,
  )

  private data class ProfileTuning(
    val busy: Boolean,
    val pitch: Float,
    val rate: Float,
    val status: String,
    val cartoonQuality: CartoonQuality,
    val busyPendingCount: Int,
  )

  companion object {
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_PINNED_MEMORY = "pinned_memory_text"
    private const val KEY_ALLOWED_PACKAGES = "allowed_packages"
    private const val KEY_UNIVERSAL_APPS = "universal_permitted_packages"
    private const val KEY_RISHA_CALIBRATED = "risha_calibrated"
  }
}
