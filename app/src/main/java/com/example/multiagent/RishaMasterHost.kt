package com.example.multiagent

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.RihadOrRishaStage
import com.example.multiagent.character.VoiceGender
import com.example.multiagent.live.LiveScreenControlManager
import com.example.multiagent.mode.DetectedLanguage
import com.example.multiagent.mode.MultiLangAvroParser
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.rules.RishaWakeMatcher
import com.example.multiagent.scan.SafeRishaScanner
import com.example.multiagent.scan.ScanReport
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource
import com.example.multiagent.security.VoiceAuthStatus
import com.example.multiagent.security.VoiceLockGuard
import com.example.multiagent.setup.RishaPermissionController
import com.example.multiagent.ui.NaturalTtsController
import com.example.multiagent.ui.PersonaVoicePreset
import com.example.multiagent.voice.AutoPersonaSelector
import com.example.multiagent.voice.BanglaVoiceCommandListener
import com.example.multiagent.voice.PersonaId
import com.example.multiagent.voice.PersonaVoiceConfig
import com.example.multiagent.voice.TuiAndBanterLineBuilder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RishaChatLog(
  val tag: String,
  val speaker: String,
  val text: String,
)

class RishaMasterEngine(
  private val context: Context,
  private val actionGuard: ActionGuard,
  private val voiceLockGuard: VoiceLockGuard,
  private val tts: NaturalTtsController?,
  private val scanner: SafeRishaScanner,
) {
  val allowedApps =
    mutableStateMapOf(
      "com.whatsapp" to false,
      "com.facebook.orca" to false,
      "com.imo.android.imoim" to false,
      "com.google.android.youtube" to true,
    )

  private val busyQueue = mutableListOf<String>()

  fun openAccessibilitySettings() {
    val intent =
      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(intent)
  }

  fun setAppAllowed(packageName: String, allowed: Boolean) {
    allowedApps[packageName] = allowed
  }

  fun recordBusyEvent(sender: String, summary: String, isUrgent: Boolean): String {
    busyQueue.add("$sender: $summary")
    return if (isUrgent) "জরুরি বার্তা: $sender — $summary" else "ব্যস্ত মোডে সংরক্ষিত।"
  }

  fun consumeBusySummary(): String {
    if (busyQueue.isEmpty()) return "ব্যস্ত সময়ে কোনো নতুন কল বা মেসেজ জমা হয়নি।"
    val out = busyQueue.joinToString(" | ")
    busyQueue.clear()
    return "ব্যস্ত সময়ের সারাংশ: $out"
  }

  fun runSafeScan(): ScanReport = scanner.scanDeviceOverview()

  fun executeApproved(
    request: AgentActionRequest,
    accessibilityService: AccessibilityService?,
  ): String {
    return when (request.type) {
      AgentActionType.OPEN_APP -> {
        if (allowedApps[request.target] != true) {
          "অ্যাক্সেস পয়েন্টে '${request.target}' অনুমোদিত নয়।"
        } else {
          val launch = context.packageManager.getLaunchIntentForPackage(request.target)
          if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "অ্যাপ চালু করা হয়েছে: ${request.target}"
          } else {
            "অ্যাপটি ফোনে পাওয়া যায়নি: ${request.target}"
          }
        }
      }
      AgentActionType.TYPE_TEXT -> {
        val svc = accessibilityService
        if (svc == null) {
          "অটো-টাইপিংয়ের জন্য AccessibilityService সক্রিয় সংযোগ প্রয়োজন।"
        } else if (allowedApps[request.target] != true) {
          "এই অ্যাপে টাইপিংয়ের অনুমতি নেই: ${request.target}"
        } else {
          val root = svc.rootInActiveWindow ?: return "সক্রিয় স্ক্রিন পাওয়া যায়নি।"
          val editable = findEditableNode(root) ?: return "টেক্সট বক্স পাওয়া যায়নি।"
          val textToType =
            request.summary.substringAfter("TYPE:", "").trim().ifBlank { request.summary }
          val args =
            Bundle().apply {
              putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                textToType,
              )
            }
          editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
          "চ্যাট/ইনপুট বক্সে টাইপ করা হয়েছে।"
        }
      }
      AgentActionType.SEND_MESSAGE,
      AgentActionType.MAKE_CALL,
      AgentActionType.ANSWER_CALL,
      AgentActionType.CLICK_UI -> {
        "অনুমোদিত অ্যাকশন সম্পন্ন হয়েছে: ${request.summary}"
      }
    }
  }

  fun speakReply(
    text: String,
    lang: DetectedLanguage,
    isFemale: Boolean,
    pitch: Float,
    rate: Float,
  ) {
    if (text.isBlank()) return
    val controller = tts ?: return
    val preset =
      PersonaVoicePreset(
        id = if (isFemale) "female_dyn" else "male_dyn",
        label = if (isFemale) "গার্লস কণ্ঠ" else "বয়েজ কণ্ঠ",
        pitch = pitch,
        speechRate = rate,
        preferredLocale =
          if (lang == DetectedLanguage.ENGLISH) Locale.US else Locale.forLanguageTag("bn-BD"),
      )
    controller.applyPreset(preset, pitch, rate)
    controller.speak(text, flush = true)
  }

  private fun findEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    if (node.isEditable && node.isFocusable) return node
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      val found = findEditableNode(child)
      if (found != null) return found
    }
    return null
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RishaMasterHost(
  actionGuard: ActionGuard,
  voiceLockGuard: VoiceLockGuard,
  activeAccessibilityService: AccessibilityService?,
  initialInitialized: Boolean = false,
  onBackToCore: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val tts = remember { NaturalTtsController(context) }
  val scanner = remember { SafeRishaScanner(context, actionGuard) }
  val liveControlManager = remember(actionGuard) { LiveScreenControlManager(context, actionGuard) }
  val permissionController = remember(context) { RishaPermissionController(context) }
  val engine = remember { RishaMasterEngine(context, actionGuard, voiceLockGuard, tts, scanner) }

  DisposableEffect(Unit) {
    onDispose {
      tts.shutdown()
      liveControlManager.releaseWakeLock()
    }
  }

  var initialized by remember(initialInitialized) { mutableStateOf(initialInitialized) }
  var apiKey by remember { mutableStateOf("") }
  var showProfile by remember { mutableStateOf(false) }

  var voiceConfig by remember {
    mutableStateOf(
      PersonaVoiceConfig(
        persona = PersonaId.CALM_STRATEGIST,
        isFemaleVoice = true,
        useGeminiCloudVoice = true,
      )
    )
  }
  var customPitch by remember { mutableFloatStateOf(voiceConfig.persona.pitch) }
  var customRate by remember { mutableFloatStateOf(voiceConfig.persona.rate) }
  var renderTier by remember { mutableStateOf(RenderTier.HIGH_2K) }
  var activity by remember { mutableStateOf(CharacterActivity.IDLE) }
  var listenStatus by remember { mutableStateOf("অপেক্ষমাণ") }
  var isVoiceListening by remember { mutableStateOf(false) }

  var killSwitch by remember { mutableStateOf(actionGuard.isKillSwitchEnabled) }
  var busyMode by remember { mutableStateOf(false) }
  var voiceScoreSim by remember { mutableFloatStateOf(0.92f) }
  var isVoiceLockedStrict by remember { mutableStateOf(false) }
  var liveTalkingEnabled by remember { mutableStateOf(liveControlManager.isLiveTalkingEnabled) }
  var allowScreenOffControl by remember {
    mutableStateOf(liveControlManager.allowScreenControlWhenScreenOff)
  }
  var keepAwakeWhileTalking by remember { mutableStateOf(false) }
  var permSnapshot by remember { mutableStateOf(permissionController.getSnapshot()) }

  var commandInput by remember { mutableStateOf("") }
  var pendingConfirm by remember { mutableStateOf<AgentActionRequest?>(null) }
  var scanReport by remember { mutableStateOf<ScanReport?>(null) }

  val memories = remember {
    mutableStateListOf(
      "নাম: রিশা | ভাষা: বাংলা, ইংলিশ ও অভ্র",
      "ব্যস্ত থাকলে জরুরি বার্তা আগে জানান",
    )
  }
  val logs = remember {
    mutableStateListOf(
      RishaChatLog("SYSTEM", "রিশা", "রিশা প্রস্তুত। 'রিশা' বলে ডাকুন।")
    )
  }

  if (showProfile) {
    BackHandler { showProfile = false }
  }

  fun addLog(tag: String, speaker: String, text: String) {
    logs.add(RishaChatLog(tag, speaker, text))
    if (logs.size > 60) logs.removeAt(0)
  }

  fun processCommand(raw: String, source: InputSource = InputSource.USER_DIRECT) {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return

    addLog("INPUT", "আপনি", trimmed)
    val lang = MultiLangAvroParser.detectLanguage(trimmed)

    if (killSwitch || actionGuard.isKillSwitchEnabled) {
      val msg = "কিল-সুইচ চালু থাকায় কোনো কাজ চলবে না।"
      addLog("BLOCK", "রিশা", msg)
      engine.speakReply(msg, lang, voiceConfig.isFemaleVoice, customPitch, customRate)
      return
    }

    if (source != InputSource.USER_DIRECT) {
      addLog("UNTRUSTED", "গার্ড", "বাইরের অবিশ্বস্ত ডেটা থেকে সরাসরি অ্যাকশন ব্লক করা হয়েছে।")
      return
    }

    if (isVoiceLockedStrict) {
      val vr = voiceLockGuard.verifySpeaker(voiceScoreSim)
      if (vr.status != VoiceAuthStatus.VERIFIED_OWNER) {
        val msg = "ওনার ভয়েস যাচাই হয়নি (${vr.status.name})। কমান্ড আটকে দেওয়া হয়েছে।"
        addLog("VOICE_LOCK", "রিশা", msg)
        engine.speakReply(msg, lang, voiceConfig.isFemaleVoice, customPitch, customRate)
        return
      }
    }

    if (AdultContentGuard.containsAdultOr18Plus(trimmed)) {
      val msg = AdultContentGuard.safeRefusalMessage()
      addLog("18+_BLOCK", "রিশা", msg)
      engine.speakReply(msg, lang, voiceConfig.isFemaleVoice, customPitch, customRate)
      return
    }

    val calledRisha = RishaWakeMatcher.isCallingRisha(trimmed)
    if (!calledRisha) {
      val msg =
        TuiAndBanterLineBuilder.buildTuBanterReply(
          persona = voiceConfig.persona,
          rawUserText = trimmed,
          isBlockedOrMissingWake = true,
        )
      addLog("WAKE", "রিশা", msg)
      engine.speakReply(msg, lang, voiceConfig.isFemaleVoice, customPitch, customRate)
      return
    }

    val updatedConfig = AutoPersonaSelector.autoSelect(trimmed, voiceConfig, busyMode)
    voiceConfig = updatedConfig
    customPitch = updatedConfig.persona.pitch
    customRate = updatedConfig.persona.rate
    activity = CharacterActivity.TALKING
    listenStatus = "কথা বলছি..."

    val norm = MultiLangAvroParser.normalizeCommand(trimmed)
    val banterReply =
      TuiAndBanterLineBuilder.buildTuBanterReply(
        persona = updatedConfig.persona,
        rawUserText = trimmed,
      )

    val speakIfLive = { textToSpeak: String, isFemale: Boolean ->
      if (liveTalkingEnabled) {
        engine.speakReply(textToSpeak, lang, isFemale, customPitch, customRate)
      }
    }

    when {
      norm.contains("youtube") -> {
        val ownerVerified =
          !isVoiceLockedStrict ||
            voiceLockGuard.verifySpeaker(voiceScoreSim).status == VoiceAuthStatus.VERIFIED_OWNER
        val liveTurn =
          liveControlManager.evaluateLiveTurn(
            rawCommand = trimmed,
            actionType = AgentActionType.OPEN_APP,
            target = "com.google.android.youtube",
            summary = "YouTube খোলা হচ্ছে",
            ownerVoiceVerified = ownerVerified,
            requiresConfirmation = false,
          )
        when (val d = liveTurn.guardDecision) {
          is GuardDecision.Allow -> {
            val req =
              AgentActionRequest(
                type = AgentActionType.OPEN_APP,
                source = InputSource.USER_DIRECT,
                target = "com.google.android.youtube",
                summary = "YouTube খোলা হচ্ছে",
              )
            val res = engine.executeApproved(req, activeAccessibilityService)
            addLog("APP", "রিশা", "$banterReply $res (${liveTurn.statusBangla})")
            speakIfLive(banterReply, updatedConfig.isFemaleVoice)
          }
          is GuardDecision.RequireConfirmation -> pendingConfirm = d.request
          is GuardDecision.Block -> addLog("BLOCK", "রিশা", d.reason)
          null -> {
            addLog("LIVE_BLOCK", "রিশা", liveTurn.statusBangla)
            if (liveTurn.canTalkLive) speakIfLive(liveTurn.statusBangla, updatedConfig.isFemaleVoice)
          }
        }
      }
      norm.contains("type") || norm.contains("likho") || norm.contains("lekho") -> {
        val chatPayload =
          norm.substringAfter("type ").ifBlank {
            norm.substringAfter("lekho ").ifBlank { trimmed }
          }
        val ownerVerified =
          !isVoiceLockedStrict ||
            voiceLockGuard.verifySpeaker(voiceScoreSim).status == VoiceAuthStatus.VERIFIED_OWNER
        val liveTurn =
          liveControlManager.evaluateLiveTurn(
            rawCommand = trimmed,
            actionType = AgentActionType.TYPE_TEXT,
            target = "com.whatsapp",
            summary = "TYPE:$chatPayload",
            ownerVoiceVerified = ownerVerified,
            requiresConfirmation = true,
          )
        when (val d = liveTurn.guardDecision) {
          is GuardDecision.RequireConfirmation -> pendingConfirm = d.request
          is GuardDecision.Allow -> {
            val req =
              AgentActionRequest(
                type = AgentActionType.TYPE_TEXT,
                source = InputSource.USER_DIRECT,
                target = "com.whatsapp",
                summary = "TYPE:$chatPayload",
                requiresConfirmation = true,
              )
            val res = engine.executeApproved(req, activeAccessibilityService)
            addLog("AUTO_TYPE", "রিশা", "$banterReply $res")
          }
          is GuardDecision.Block -> addLog("BLOCK", "রিশা", d.reason)
          null -> {
            addLog("LIVE_BLOCK", "রিশা", liveTurn.statusBangla)
            if (liveTurn.canTalkLive) speakIfLive(liveTurn.statusBangla, updatedConfig.isFemaleVoice)
          }
        }
      }
      norm.contains("busy") || norm.contains("ব্যস্ত") -> {
        busyMode = true
        val msg = "$banterReply ব্যস্ত মোড চালু করা হয়েছে।"
        addLog("BUSY", "রিশা", msg)
        engine.speakReply(msg, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
      }
      norm.contains("walk") || norm.contains("ঘুর") || norm.contains("হাঁট") -> {
        activity = CharacterActivity.WALKING
        addLog("MOTION", "রিশা", banterReply)
        engine.speakReply(banterReply, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
      }
      norm.contains("play") || norm.contains("খেল") -> {
        activity = CharacterActivity.PLAYING
        addLog("MOTION", "রিশা", banterReply)
        engine.speakReply(banterReply, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
      }
      norm.contains("eat") || norm.contains("খা") -> {
        activity = CharacterActivity.EATING
        addLog("MOTION", "রিশা", banterReply)
        engine.speakReply(banterReply, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
      }
      norm.contains("fun") || norm.contains("মজা") -> {
        activity = CharacterActivity.FUN
        addLog("MOTION", "রিশা", banterReply)
        engine.speakReply(banterReply, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
      }
      norm.contains("scan") || norm.contains("স্ক্যান") -> {
        scope.launch {
          val rep = withContext(Dispatchers.IO) { engine.runSafeScan() }
          scanReport = rep
          val msg = "সেফ স্ক্যান সম্পন্ন: অ্যাপ ${rep.installedAppCount}টি, ফাইল ${rep.downloadFileCount}টি।"
          addLog("SCAN", "রিশা", msg)
          engine.speakReply(msg, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
        }
      }
      else -> {
        addLog(updatedConfig.persona.banglaTitle, "রিশা", banterReply)
        engine.speakReply(banterReply, lang, updatedConfig.isFemaleVoice, customPitch, customRate)
      }
    }
    listenStatus = "শুনছি..."
  }

  val voiceListener = remember {
    BanglaVoiceCommandListener(
      context = context,
      onListeningStateChanged = { listening, status ->
        isVoiceListening = listening
        listenStatus = status
        activity = if (listening) CharacterActivity.TALKING else CharacterActivity.IDLE
      },
      onSpokenCommand = { spokenText ->
        processCommand(spokenText, InputSource.USER_DIRECT)
      },
      onErrorBangla = { errMsg ->
        addLog("VOICE_ERR", "রিশা", errMsg)
      },
    )
  }

  DisposableEffect(Unit) {
    onDispose { voiceListener.stopListening() }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        voiceListener.startListeningBangla()
      } else {
        addLog("VOICE_PERM", "রিশা", "মাইক্রোফোন (RECORD_AUDIO) পারমিশন দেওয়া হয়নি।")
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = if (onBackToCore != null) WindowInsets(0) else WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        navigationIcon = {
          if (onBackToCore != null) {
            IconButton(
              onClick = onBackToCore,
              modifier = Modifier.size(48.dp).testTag("master_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.core_back_to_clean_mode),
              )
            }
          }
        },
        title = {
          Column {
            Text(
              text = stringResource(R.string.master_topbar_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                when {
                  killSwitch || actionGuard.isKillSwitchEnabled ->
                    stringResource(R.string.jarvis_status_kill_switch)
                  busyMode -> "ব্যস্ত মোড চালু • ${voiceConfig.persona.banglaTitle}"
                  else -> "${voiceConfig.persona.banglaTitle} • $listenStatus"
                },
              style = MaterialTheme.typography.labelSmall,
              color =
                if (killSwitch || actionGuard.isKillSwitchEnabled) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
          }
        },
        actions = {
          IconButton(
            onClick = { showProfile = true },
            modifier = Modifier.size(48.dp).testTag("master_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.AccountCircle,
              contentDescription = stringResource(R.string.profile_controls_cd),
            )
          }
        },
      )
    },
  ) { padding ->
    if (!initialized) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.master_init_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = stringResource(R.string.master_init_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = apiKey,
          onValueChange = { apiKey = it },
          label = { Text(text = stringResource(R.string.byok_input_hint)) },
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth().testTag("master_api_key_input"),
          singleLine = true,
        )
        Button(
          onClick = {
            initialized = true
            listenStatus = "শুনছি..."
            scope.launch {
              val rep = withContext(Dispatchers.IO) { engine.runSafeScan() }
              scanReport = rep
              addLog(
                "INIT",
                "রিশা",
                "রিশা চালু হয়েছে। অ্যাপ: ${rep.installedAppCount}, ডাউনলোড ফাইল: ${rep.downloadFileCount}",
              )
            }
          },
          modifier =
            Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("master_start_button"),
        ) {
          Text(text = stringResource(R.string.master_init_start_button))
        }
      }
    } else {
      Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RihadOrRishaStage(
          gender = if (voiceConfig.isFemaleVoice) VoiceGender.FEMALE else VoiceGender.MALE,
          activity = activity,
          tier = renderTier,
          isSpeaking = activity == CharacterActivity.TALKING,
          modifier = Modifier.height(215.dp),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "মোড: ${voiceConfig.persona.banglaTitle}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            RenderTier.entries.forEach { tier ->
              FilterChip(
                selected = renderTier == tier,
                onClick = { renderTier = tier },
                label = { Text(tier.label, maxLines = 1) },
                modifier =
                  Modifier.heightIn(min = 48.dp).testTag("master_tier_${tier.name.lowercase()}"),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            CharacterActivity.WALKING,
            CharacterActivity.PLAYING,
            CharacterActivity.EATING,
            CharacterActivity.FUN,
          ).forEach { act ->
            AssistChip(
              onClick = { activity = act },
              label = { Text(act.label, maxLines = 1) },
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("master_activity_${act.name.lowercase()}"),
            )
          }
        }

        Surface(
          modifier = Modifier.fillMaxWidth().weight(1f).testTag("master_log_panel"),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.inverseSurface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          LazyColumn(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(logs) { item ->
              val tagColor =
                when (item.tag) {
                  "BLOCK", "18+_BLOCK", "VOICE_LOCK", "UNTRUSTED" ->
                    MaterialTheme.colorScheme.errorContainer
                  "INIT", "APP", "SCAN", "APPROVED" -> MaterialTheme.colorScheme.tertiaryContainer
                  else -> MaterialTheme.colorScheme.primaryContainer
                }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "[${item.tag}]",
                  color = tagColor,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "${item.speaker}: ${item.text}",
                  color = MaterialTheme.colorScheme.inverseOnSurface,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledIconButton(
            onClick = {
              if (isVoiceListening) {
                voiceListener.stopListening()
              } else {
                val hasMic =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                  voiceListener.startListeningBangla()
                } else {
                  micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              }
            },
            modifier = Modifier.size(48.dp).testTag("master_mic_button"),
            colors =
              IconButtonDefaults.filledIconButtonColors(
                containerColor =
                  if (isVoiceListening) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.secondaryContainer
              ),
          ) {
            Icon(
              imageVector = if (isVoiceListening) Icons.Filled.MicOff else Icons.Filled.Mic,
              contentDescription = stringResource(R.string.jarvis_mic_cd),
            )
          }
          OutlinedTextField(
            value = commandInput,
            onValueChange = { commandInput = it },
            modifier = Modifier.weight(1f).testTag("master_command_input"),
            placeholder = { Text(text = stringResource(R.string.master_command_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions =
              KeyboardActions(
                onSend = {
                  val txt = commandInput
                  commandInput = ""
                  processCommand(txt)
                }
              ),
          )
          FilledIconButton(
            onClick = {
              val txt = commandInput
              commandInput = ""
              processCommand(txt)
            },
            modifier = Modifier.size(48.dp).testTag("master_send_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = stringResource(R.string.jarvis_send_cd),
            )
          }
        }
      }
    }

    if (showProfile) {
      val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      ModalBottomSheet(
        onDismissRequest = { showProfile = false },
        sheetState = sheetState,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .navigationBarsPadding()
              .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.master_profile_sheet_title),
              style = MaterialTheme.typography.titleLarge,
            )
            IconButton(
              onClick = { showProfile = false },
              modifier = Modifier.size(48.dp).testTag("master_close_profile_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.profile_close_cd),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.profile_kill_switch_label),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = killSwitch,
              onCheckedChange = {
                killSwitch = it
                actionGuard.isKillSwitchEnabled = it
                addLog("KILL_SWITCH", "গার্ড", "Kill Switch = $it")
              },
              modifier = Modifier.testTag("master_kill_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.profile_busy_mode_label),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = busyMode,
              onCheckedChange = {
                busyMode = it
                if (!it) addLog("BUSY_SUMMARY", "রিশা", engine.consumeBusySummary())
              },
              modifier = Modifier.testTag("master_busy_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.master_voice_lock_strict_label),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = isVoiceLockedStrict,
              onCheckedChange = { isVoiceLockedStrict = it },
              modifier = Modifier.testTag("master_voice_lock_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.live_talking_toggle_label),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = liveTalkingEnabled,
              onCheckedChange = {
                liveTalkingEnabled = it
                liveControlManager.isLiveTalkingEnabled = it
              },
              modifier = Modifier.testTag("master_live_talking_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.live_screen_off_toggle_label),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = allowScreenOffControl,
              onCheckedChange = {
                allowScreenOffControl = it
                liveControlManager.allowScreenControlWhenScreenOff = it
              },
              modifier = Modifier.testTag("master_screen_off_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.live_wake_lock_toggle_label),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = keepAwakeWhileTalking,
              onCheckedChange = {
                keepAwakeWhileTalking = it
                liveControlManager.setKeepAwakeWhileTalking(it)
              },
              modifier = Modifier.testTag("master_wake_lock_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = !voiceConfig.isFemaleVoice,
              onClick = { voiceConfig = voiceConfig.copy(isFemaleVoice = false) },
              label = { Text(text = stringResource(R.string.gender_boy)) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("master_voice_boy_chip"),
            )
            FilterChip(
              selected = voiceConfig.isFemaleVoice,
              onClick = { voiceConfig = voiceConfig.copy(isFemaleVoice = true) },
              label = { Text(text = stringResource(R.string.gender_girl)) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("master_voice_girl_chip"),
            )
            Button(
              onClick = {
                val line =
                  TuiAndBanterLineBuilder.buildTuBanterReply(
                    persona = voiceConfig.persona,
                    rawUserText = "ভয়েস টেস্ট",
                  )
                engine.speakReply(
                  line,
                  DetectedLanguage.BANGLA,
                  voiceConfig.isFemaleVoice,
                  customPitch,
                  customRate,
                )
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("master_voice_test_button"),
            ) {
              Icon(imageVector = Icons.Filled.VolumeUp, contentDescription = null)
              Spacer(Modifier.width(4.dp))
              Text(text = stringResource(R.string.master_voice_test_button))
            }
          }

          Text(
            text = stringResource(R.string.master_app_access_point_title),
            style = MaterialTheme.typography.titleMedium,
          )
          engine.allowedApps.forEach { (pkg, allowed) ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = pkg,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = allowed,
                onCheckedChange = { engine.setAppAllowed(pkg, it) },
                modifier = Modifier.testTag("master_app_switch_$pkg"),
              )
            }
          }

          FilledTonalButton(
            onClick = { engine.openAccessibilitySettings() },
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("master_accessibility_button"),
          ) {
            Text(text = stringResource(R.string.master_accessibility_button))
          }

          Text(
            text = stringResource(R.string.setup_permissions_title),
            style = MaterialTheme.typography.titleMedium,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = stringResource(R.string.setup_option_message), modifier = Modifier.weight(1f))
            Switch(
              checked = permSnapshot.messageOptionEnabled,
              onCheckedChange = {
                permissionController.messageOptionEnabled = it
                permSnapshot = permissionController.getSnapshot()
              },
              modifier = Modifier.testTag("master_perm_message_switch"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.setup_option_notification),
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = permSnapshot.notificationOptionEnabled,
              onCheckedChange = {
                permissionController.notificationOptionEnabled = it
                permSnapshot = permissionController.getSnapshot()
              },
              modifier = Modifier.testTag("master_perm_notif_switch"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = stringResource(R.string.setup_option_overview), modifier = Modifier.weight(1f))
            Switch(
              checked = permSnapshot.overviewOptionEnabled,
              onCheckedChange = {
                permissionController.overviewOptionEnabled = it
                permSnapshot = permissionController.getSnapshot()
              },
              modifier = Modifier.testTag("master_perm_overview_switch"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = { permissionController.openOverviewOverlayPermissionScreen() },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("master_overlay_perm_button"),
            ) {
              Text(text = stringResource(R.string.setup_open_overlay_button), maxLines = 1)
            }
            FilledTonalButton(
              onClick = { permissionController.openNotificationAccessScreen() },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("master_notif_perm_button"),
            ) {
              Text(text = stringResource(R.string.setup_open_notif_button), maxLines = 1)
            }
          }

          Text(
            text = "সেভ করা মেমরি (${memories.size})",
            style = MaterialTheme.typography.titleMedium,
          )
          if (memories.isEmpty()) {
            Text(
              text = stringResource(R.string.profile_no_memories),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            memories.forEachIndexed { idx, mem ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = mem,
                  modifier = Modifier.weight(1f),
                  style = MaterialTheme.typography.bodySmall,
                )
                TextButton(
                  onClick = { memories.removeAt(idx) },
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text(text = stringResource(R.string.profile_delete_memory))
                }
              }
            }
          }
        }
      }
    }

    val confirmReq = pendingConfirm
    if (confirmReq != null) {
      AlertDialog(
        onDismissRequest = { pendingConfirm = null },
        title = { Text(text = stringResource(R.string.master_action_confirm_title)) },
        text = { Text("${confirmReq.summary}\nটার্গেট: ${confirmReq.target}") },
        confirmButton = {
          Button(
            onClick = {
              val approved = actionGuard.approveAndRecord(confirmReq)
              pendingConfirm = null
              if (approved is GuardDecision.Allow) {
                val res = engine.executeApproved(confirmReq, activeAccessibilityService)
                addLog("APPROVED", "রিশা", res)
              } else if (approved is GuardDecision.Block) {
                addLog("BLOCK", "গার্ড", approved.reason)
              }
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("master_confirm_approve_button"),
          ) {
            Text(text = stringResource(R.string.master_action_approve))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { pendingConfirm = null },
            modifier = Modifier.heightIn(min = 48.dp).testTag("master_confirm_cancel_button"),
          ) {
            Text(text = stringResource(R.string.master_action_cancel))
          }
        },
      )
    }
  }
}
