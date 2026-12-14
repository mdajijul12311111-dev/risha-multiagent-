package com.example.multiagent

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.multiagent.access.ControlledAppItem
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.CharacterControlBar
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.RihadOrRishaStage
import com.example.multiagent.character.VoiceGender as CharacterVoiceGender
import com.example.multiagent.features.CartoonQuality
import com.example.multiagent.flow.RishaCleanCoreScreen
import com.example.multiagent.mode.AppExecutionContext
import com.example.multiagent.mode.DetectedLanguage
import com.example.multiagent.risha.RishaJarvisStyleScreen
import com.example.multiagent.risha.RishaListenState
import com.example.multiagent.risha.RishaUiState
import com.example.multiagent.scan.ScanReport
import com.example.multiagent.security.VoiceAuthStatus
import com.example.multiagent.setup.PermissionStatusSnapshot
import com.example.multiagent.setup.RishaSetupAndVoiceGateScreen
import com.example.multiagent.setup.SetupStep
import com.example.multiagent.ui.RishaProfileSheet
import com.example.multiagent.ui.RishaProfileTopBar
import com.example.ui.theme.MultiAgentTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ConsoleUiMode {
  CLEAN_CORE,
  SETUP_VOICE_GATE,
  MASTER_HOST,
  JARVIS_RISHA,
  FULL_CONSOLE,
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      MultiAgentTheme {
        MultiAgentConsoleRoot()
      }
    }
  }
}

@Composable
fun MultiAgentConsoleRoot(
  viewModel: MultiAgentViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  val openAccessibilitySettings = {
    val intent =
      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(intent)
  }

  var pendingMicPurpose by remember { mutableStateOf("COMMAND") }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        when (pendingMicPurpose) {
          "ENROLL" -> viewModel.enrollOwnerVoiceSample()
          "VERIFY" -> viewModel.verifyOwnerVoiceSample()
          else -> viewModel.startVoiceCommand()
        }
      } else {
        viewModel.onMicrophonePermissionDenied()
      }
    }

  val runWithMicPermission = { purpose: String, action: () -> Unit ->
    val hasMicPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (hasMicPermission) {
      action()
    } else {
      pendingMicPurpose = purpose
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  val onMicClicked = {
    if (uiState.isListening) {
      viewModel.stopVoiceCommand()
    } else {
      runWithMicPermission("COMMAND") { viewModel.startVoiceCommand() }
    }
  }

  val onEnrollVoiceLock = {
    runWithMicPermission("ENROLL") { viewModel.enrollOwnerVoiceSample() }
  }

  val onVerifyVoiceLock = {
    runWithMicPermission("VERIFY") { viewModel.verifyOwnerVoiceSample() }
  }

  var showProfileSheet by remember { mutableStateOf(false) }
  var uiMode by remember { mutableStateOf(ConsoleUiMode.CLEAN_CORE) }

  if (uiMode != ConsoleUiMode.CLEAN_CORE && uiState.apiKeyState.isAuthenticated) {
    BackHandler { uiMode = ConsoleUiMode.CLEAN_CORE }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      if (uiState.apiKeyState.isAuthenticated && uiMode == ConsoleUiMode.FULL_CONSOLE) {
        RishaProfileTopBar(
          title = AGENT_NAME,
          busyModeEnabled = uiState.busyModeEnabled,
          killSwitchEnabled = uiState.killSwitchEngaged,
          onOpenProfile = { showProfileSheet = true },
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.background,
                  MaterialTheme.colorScheme.surface,
                )
            )
          )
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      AnimatedContent(
        targetState = Pair(uiState.apiKeyState.isAuthenticated, uiMode),
        label = "authAndModeTransition",
      ) { (isAuthenticated, currentMode) ->
        if (!isAuthenticated) {
          ApiKeyLoginGateScreen(
            state = uiState.apiKeyState,
            visualState = uiState.aiVisualState,
            onInputChange = viewModel::onApiKeyInputChange,
            onVerifyAndEnter = viewModel::verifyAndEnterWithApiKey,
            onContinueWithFirebaseAi = viewModel::enterWithFirebaseAi,
            onOpenAiStudio = {
              runCatching {
                val intent =
                  Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  }
                context.startActivity(intent)
              }
              viewModel.onOpenAiStudioGuide()
            },
          )
        } else {
          when (currentMode) {
            ConsoleUiMode.CLEAN_CORE ->
              RishaCleanCoreScreen(
                state = remember(uiState) { uiState.toRishaCoreState() },
                onFinishCalibration = viewModel::finishRishaCalibration,
                onRunCommand = viewModel::runCoreCommand,
                onToggleGender = viewModel::selectCharacterGender,
                onChangeActivity = viewModel::selectCharacterActivity,
                onChangeTier = viewModel::selectRenderTier,
                onOpenProfile = { showProfileSheet = true },
                onMicClick = onMicClicked,
                onOpenSetupWizard = { uiMode = ConsoleUiMode.SETUP_VOICE_GATE },
                onOpenMaster = { uiMode = ConsoleUiMode.MASTER_HOST },
                onOpenJarvis = { uiMode = ConsoleUiMode.JARVIS_RISHA },
                onOpenConsole = { uiMode = ConsoleUiMode.FULL_CONSOLE },
                isListening = uiState.isListening,
              )

            ConsoleUiMode.SETUP_VOICE_GATE ->
              RishaSetupAndVoiceGateScreen(
                actionGuard = viewModel.securityActionGuard,
                voiceChecker = viewModel.securityOwnerVoiceChecker,
                permissionController = viewModel.setupPermissionController,
                keyRepository = viewModel.multiProviderKeyRepository,
                onSetupComplete = { key ->
                  viewModel.completeSetupWizard(key)
                  uiMode = ConsoleUiMode.CLEAN_CORE
                },
                onBack = {
                  viewModel.refreshPermissionSnapshot()
                  uiMode = ConsoleUiMode.CLEAN_CORE
                },
              )

            ConsoleUiMode.MASTER_HOST ->
              RishaMasterHost(
                actionGuard = viewModel.securityActionGuard,
                voiceLockGuard = viewModel.securityVoiceLockGuard,
                activeAccessibilityService = AgentAccessibilityService.getInstance(),
                initialInitialized = true,
                onBackToCore = { uiMode = ConsoleUiMode.CLEAN_CORE },
              )

            ConsoleUiMode.JARVIS_RISHA -> {
              val core = remember(uiState) { uiState.toRishaCoreState() }
              RishaJarvisStyleScreen(
                actionGuard = viewModel.securityActionGuard,
                onOpenProfile = { showProfileSheet = true },
                onExecuteApprovedAction = viewModel::executeApprovedActionFromUi,
                initialState =
                  RishaUiState(
                    isInitialized = true,
                    voiceState =
                      when {
                        uiState.isListening -> RishaListenState.LISTENING
                        uiState.isSpeaking -> RishaListenState.SPEAKING
                        else -> RishaListenState.IDLE
                      },
                    gender = core.gender,
                    activity = core.activity,
                    tier = core.tier,
                    busyMode = uiState.busyModeEnabled,
                    ownerVoiceVerified =
                      !uiState.voiceLockState.enabled ||
                        uiState.voiceLockState.lastVerification?.status ==
                          VoiceAuthStatus.VERIFIED_OWNER,
                  ),
                onSpeakReply = viewModel::speakReplyFromUi,
                onFallbackAiPrompt = viewModel::askGeminiFromUi,
                onSyncGender = viewModel::selectCharacterGender,
                onSyncTier = viewModel::selectRenderTier,
                onSyncActivity = viewModel::selectCharacterActivity,
                onBackToCore = { uiMode = ConsoleUiMode.CLEAN_CORE },
                onMicTrigger = onMicClicked,
              )
            }

            ConsoleUiMode.FULL_CONSOLE ->
              AuthenticatedConsoleContent(
                uiState = uiState,
                onBackToCleanMode = { uiMode = ConsoleUiMode.CLEAN_CORE },
                onOpenSettings = openAccessibilitySettings,
                onLogout = viewModel::logoutAndClearApiKey,
                onToggleKillSwitch = viewModel::toggleKillSwitch,
                onSelectCharacterGender = viewModel::selectCharacterGender,
                onSelectCharacterActivity = viewModel::selectCharacterActivity,
                onSelectRenderTier = viewModel::selectRenderTier,
                onSelectPersona = viewModel::selectPersona,
                onSelectGender = viewModel::selectGender,
                onToggleCloudTts = viewModel::toggleCloudGeminiTts,
                onPreviewVoice = viewModel::previewVoice,
                onUserNameChange = viewModel::onUserNameChange,
                onSaveUserName = viewModel::saveUserName,
                onPinnedMemoryChange = viewModel::onPinnedMemoryChange,
                onClearPinnedMemory = viewModel::clearPinnedMemory,
                onCommandInputChange = viewModel::onCommandInputChange,
                onDispatchCommand = viewModel::submitCommand,
                onMicClick = onMicClicked,
                onQuickAction = viewModel::triggerSafeAction,
                onOpenAppFeature = viewModel::requestOpenAppFeature,
                onTypeTextFeature = viewModel::requestTypeTextFeature,
                onPrepareCall = viewModel::requestOutgoingCall,
                onPrepareMessage = viewModel::requestOutgoingMessage,
                onAnnounceBusySummary = viewModel::announceBusySummary,
                onToggleVoiceLock = viewModel::toggleVoiceLock,
                onEnrollVoiceSample = onEnrollVoiceLock,
                onVerifyVoiceSample = onVerifyVoiceLock,
                onClearVoiceLock = viewModel::clearVoiceLockEnrollment,
                onToggleControlledApp = viewModel::toggleControlledAppAccess,
                onOpenControlledApp = viewModel::openControlledApp,
                onControlledType = viewModel::requestControlledType,
                onControlledClick = viewModel::requestControlledClick,
                onToggleWakeWordOnly = viewModel::toggleWakeWordOnlyVoice,
                onToggleLiveTalking = viewModel::toggleLiveTalking,
                onToggleScreenOffControl = viewModel::toggleScreenOffControl,
                onToggleKeepAwake = viewModel::toggleKeepAwakeWhileTalking,
                onGrantUniversalApp = viewModel::grantUniversalApp,
                onRevokeUniversalApp = viewModel::revokeUniversalApp,
                onGrantAllInstalledApps = viewModel::grantAllInstalledApps,
                onRevokeAllUniversalApps = viewModel::revokeAllUniversalApps,
                onOpenUniversalApp = viewModel::openUniversalPermittedApp,
                onRunSafeScan = viewModel::runSafeDeviceScan,
                onRequestFileCleanup = viewModel::requestFileCleanup,
                onRefreshPermissions = viewModel::refreshPermissionSnapshot,
                onToggleMessageOption = viewModel::toggleMessageOption,
                onToggleNotificationOption = viewModel::toggleNotificationOption,
                onToggleOverviewOption = viewModel::toggleOverviewOption,
                onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                onOpenNotificationSettings = viewModel::openNotificationPermissionSettings,
                onOpenSetupWizard = { uiMode = ConsoleUiMode.SETUP_VOICE_GATE },
                onClearAiChat = viewModel::clearAiChat,
                onClearAuditLog = viewModel::clearAuditLog,
              )
          }
        }
      }

      if (showProfileSheet && uiState.apiKeyState.isAuthenticated) {
        val activePreset = viewModel.presetForPersona(uiState.selectedPersona)
        val formattedLogs =
          remember(uiState.auditEntries) {
            uiState.auditEntries.map { "${it.source}: ${it.message}" }
          }
        RishaProfileSheet(
          selectedPreset = activePreset,
          pitch = uiState.voicePitch,
          speechRate = uiState.voiceSpeechRate,
          killSwitchEnabled = uiState.killSwitchEngaged,
          busyModeEnabled = uiState.busyModeEnabled,
          memories = uiState.memoryItems,
          auditLogs = formattedLogs,
          onDismiss = { showProfileSheet = false },
          onSelectPreset = viewModel::selectVoicePreset,
          onPitchChange = viewModel::onVoicePitchChange,
          onRateChange = viewModel::onVoiceRateChange,
          onToggleKillSwitch = viewModel::setKillSwitchEnabled,
          onToggleBusyMode = viewModel::toggleBusyMode,
          onDeleteMemory = viewModel::deleteMemoryItem,
          onClearLogs = viewModel::clearAuditLog,
          onTestVoice = viewModel::testVoiceFromProfile,
        )
      }

      uiState.pendingActionConfirmation?.let { pending ->
        AlertDialog(
          onDismissRequest = viewModel::cancelPendingSecurityAction,
          icon = {
            Icon(
              imageVector = Icons.Default.Security,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
          },
          title = { Text(text = stringResource(R.string.security_confirm_title)) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = pending.request.summary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = pending.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
          confirmButton = {
            Button(
              onClick = viewModel::approvePendingSecurityAction,
              modifier = Modifier.heightIn(min = 48.dp).testTag("approve_security_action_button"),
            ) {
              Text(text = stringResource(R.string.security_confirm_approve))
            }
          },
          dismissButton = {
            OutlinedButton(
              onClick = viewModel::cancelPendingSecurityAction,
              modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_security_action_button"),
            ) {
              Text(text = stringResource(R.string.security_confirm_cancel))
            }
          },
        )
      }
    }
  }
}

@Composable
private fun ApiKeyLoginGateScreen(
  state: ApiKeyUiState,
  visualState: AiVisualState,
  onInputChange: (String) -> Unit,
  onVerifyAndEnter: () -> Unit,
  onContinueWithFirebaseAi: () -> Unit,
  onOpenAiStudio: () -> Unit,
) {
  var showKey by remember { mutableStateOf(false) }

  Box(
    modifier =
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      shape = MaterialTheme.shapes.large,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          AiStatusOrb(state = visualState)
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusPill(
              label = visualState.label,
              color = MaterialTheme.colorScheme.primary,
              icon = Icons.Default.Lock,
            )
            Text(
              text = stringResource(R.string.byok_section_title),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Text(
          text = stringResource(R.string.byok_gate_subtitle),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FilledTonalButton(
          onClick = onContinueWithFirebaseAi,
          modifier =
            Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("firebase_ai_continue_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.byok_continue_firebase_ai),
            style = MaterialTheme.typography.titleSmall,
          )
        }

        Card(
          modifier = Modifier.fillMaxWidth(),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
          shape = MaterialTheme.shapes.small,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = stringResource(R.string.byok_guide_title),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = stringResource(R.string.byok_guide_step1),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = stringResource(R.string.byok_guide_step2),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = stringResource(R.string.byok_guide_step3),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
              onClick = onOpenAiStudio,
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("open_ai_studio_button"),
              shape = MaterialTheme.shapes.small,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = stringResource(R.string.byok_open_ai_studio))
            }
          }
        }

        OutlinedTextField(
          value = state.input,
          onValueChange = onInputChange,
          label = { Text(text = stringResource(R.string.byok_input_hint)) },
          singleLine = true,
          visualTransformation =
            if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(
              onClick = { showKey = !showKey },
              modifier = Modifier.testTag("byok_toggle_visibility_button"),
            ) {
              Icon(
                imageVector =
                  if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = stringResource(R.string.byok_toggle_visibility),
              )
            }
          },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { onVerifyAndEnter() }),
          modifier = Modifier.fillMaxWidth().testTag("byok_key_input"),
          shape = MaterialTheme.shapes.small,
        )

        Button(
          onClick = onVerifyAndEnter,
          enabled = state.input.isNotBlank() && !state.isVerifying,
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("byok_verify_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          if (state.isVerifying) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.byok_verifying_button),
              style = MaterialTheme.typography.titleSmall,
            )
          } else {
            Icon(
              imageVector = Icons.Default.Key,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.byok_verify_button),
              style = MaterialTheme.typography.titleSmall,
            )
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            text = state.statusMessage,
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (state.isSuccess) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun AuthenticatedConsoleContent(
  uiState: MultiAgentUiState,
  onBackToCleanMode: () -> Unit,
  onOpenSettings: () -> Unit,
  onLogout: () -> Unit,
  onToggleKillSwitch: () -> Unit,
  onSelectCharacterGender: (CharacterVoiceGender) -> Unit,
  onSelectCharacterActivity: (CharacterActivity) -> Unit,
  onSelectRenderTier: (RenderTier) -> Unit,
  onSelectPersona: (AgentPersona) -> Unit,
  onSelectGender: (VoiceGender) -> Unit,
  onToggleCloudTts: (Boolean) -> Unit,
  onPreviewVoice: () -> Unit,
  onUserNameChange: (String) -> Unit,
  onSaveUserName: () -> Unit,
  onPinnedMemoryChange: (String) -> Unit,
  onClearPinnedMemory: () -> Unit,
  onCommandInputChange: (String) -> Unit,
  onDispatchCommand: () -> Unit,
  onMicClick: () -> Unit,
  onQuickAction: (SafeAction) -> Unit,
  onOpenAppFeature: (String) -> Unit,
  onTypeTextFeature: (String) -> Unit,
  onPrepareCall: (String) -> Unit,
  onPrepareMessage: (String, String) -> Unit,
  onAnnounceBusySummary: () -> Unit,
  onToggleVoiceLock: (Boolean) -> Unit,
  onEnrollVoiceSample: () -> Unit,
  onVerifyVoiceSample: () -> Unit,
  onClearVoiceLock: () -> Unit,
  onToggleControlledApp: (String, Boolean) -> Unit,
  onOpenControlledApp: (String) -> Unit,
  onControlledType: (String, String) -> Unit,
  onControlledClick: (String, String) -> Unit,
  onToggleWakeWordOnly: (Boolean) -> Unit,
  onToggleLiveTalking: (Boolean) -> Unit,
  onToggleScreenOffControl: (Boolean) -> Unit,
  onToggleKeepAwake: (Boolean) -> Unit,
  onGrantUniversalApp: (String) -> Unit,
  onRevokeUniversalApp: (String) -> Unit,
  onGrantAllInstalledApps: () -> Unit,
  onRevokeAllUniversalApps: () -> Unit,
  onOpenUniversalApp: (String) -> Unit,
  onRunSafeScan: () -> Unit,
  onRequestFileCleanup: (String) -> Unit,
  onRefreshPermissions: () -> Unit,
  onToggleMessageOption: (Boolean) -> Unit,
  onToggleNotificationOption: (Boolean) -> Unit,
  onToggleOverviewOption: (Boolean) -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onOpenNotificationSettings: () -> Unit,
  onOpenSetupWizard: () -> Unit,
  onClearAiChat: () -> Unit,
  onClearAuditLog: () -> Unit,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWide = maxWidth >= 760.dp
    if (isWide) {
      Row(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 1120.dp)
            .align(Alignment.TopCenter)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        LazyColumn(
          modifier = Modifier.weight(1.1f).fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
        ) {
          item {
            OutlinedButton(
              onClick = onBackToCleanMode,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("back_to_clean_mode_button"),
              shape = MaterialTheme.shapes.small,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.core_back_to_clean_mode))
            }
          }
          item {
            ConsoleHeader(
              visualState = uiState.aiVisualState,
              onOpenSettings = onOpenSettings,
              onLogout = onLogout,
            )
          }
          item {
            CartoonStageCard(
              selectedGender = uiState.selectedGender,
              selectedActivity = uiState.characterActivity,
              quality = uiState.cartoonQuality,
              isSpeaking = uiState.isSpeaking,
              onGenderChange = onSelectCharacterGender,
              onActivityChange = onSelectCharacterActivity,
              onTierChange = onSelectRenderTier,
            )
          }
          item {
            KillSwitchGuardCard(
              uiState = uiState,
              onToggleKillSwitch = onToggleKillSwitch,
            )
          }
          item {
            PersonaGenderCard(
              uiState = uiState,
              onSelectPersona = onSelectPersona,
              onSelectGender = onSelectGender,
              onToggleCloudTts = onToggleCloudTts,
              onPreviewVoice = onPreviewVoice,
            )
          }
          item {
            UserProfileCard(
              userName = uiState.userName,
              onUserNameChange = onUserNameChange,
              onSaveUserName = onSaveUserName,
            )
          }
          item {
            PinnedMemoryCard(
              pinnedMemory = uiState.pinnedMemory,
              onMemoryChange = onPinnedMemoryChange,
              onClearMemory = onClearPinnedMemory,
            )
          }
          item {
            CommandDispatchCard(
              uiState = uiState,
              onInputChange = onCommandInputChange,
              onDispatch = onDispatchCommand,
              onMicClick = onMicClick,
              onQuickAction = onQuickAction,
            )
          }
          item {
            FeatureToolboxCard(
              busyModeEnabled = uiState.busyModeEnabled,
              busyPendingCount = uiState.busyPendingCount,
              onOpenAppFeature = onOpenAppFeature,
              onTypeTextFeature = onTypeTextFeature,
              onPrepareCall = onPrepareCall,
              onPrepareMessage = onPrepareMessage,
              onAnnounceBusySummary = onAnnounceBusySummary,
            )
          }
          item {
            VoiceLockCard(
              state = uiState.voiceLockState,
              onToggleEnabled = onToggleVoiceLock,
              onEnrollSample = onEnrollVoiceSample,
              onVerifySpeaker = onVerifyVoiceSample,
              onClearEnrollment = onClearVoiceLock,
            )
          }
          item {
            SetupPermissionsCard(
              setupStep = uiState.setupStep,
              snapshot = uiState.permissionSnapshot,
              onRefresh = onRefreshPermissions,
              onToggleMessageOption = onToggleMessageOption,
              onToggleNotificationOption = onToggleNotificationOption,
              onToggleOverviewOption = onToggleOverviewOption,
              onOpenOverlaySettings = onOpenOverlaySettings,
              onOpenNotificationSettings = onOpenNotificationSettings,
              onOpenAccessibilitySettings = onOpenSettings,
              onOpenSetupWizard = onOpenSetupWizard,
            )
          }
          item {
            AppAccessControlCard(
              apps = uiState.controlledApps,
              onToggleApp = onToggleControlledApp,
              onOpenApp = onOpenControlledApp,
              onTypeInApp = onControlledType,
              onClickInApp = onControlledClick,
            )
          }
          item {
            RishaRulesCard(
              wakeWordOnlyVoice = uiState.wakeWordOnlyVoice,
              liveTalkingEnabled = uiState.liveTalkingEnabled,
              allowScreenControlWhenScreenOff = uiState.allowScreenControlWhenScreenOff,
              keepAwakeWhileTalking = uiState.keepAwakeWhileTalking,
              executionContext = uiState.executionContext,
              detectedLanguage = uiState.lastDetectedLanguage,
              permittedUniversalApps = uiState.permittedUniversalApps,
              onToggleWakeWordOnly = onToggleWakeWordOnly,
              onToggleLiveTalking = onToggleLiveTalking,
              onToggleScreenOffControl = onToggleScreenOffControl,
              onToggleKeepAwake = onToggleKeepAwake,
              onGrantApp = onGrantUniversalApp,
              onRevokeApp = onRevokeUniversalApp,
              onGrantAllApps = onGrantAllInstalledApps,
              onRevokeAllApps = onRevokeAllUniversalApps,
              onOpenUniversalApp = onOpenUniversalApp,
            )
          }
          item {
            SafeScannerCard(
              report = uiState.scanReport,
              isScanning = uiState.isScanningDevice,
              onRunScan = onRunSafeScan,
              onRequestCleanup = onRequestFileCleanup,
            )
          }
          item {
            AiConversationCard(
              turns = uiState.aiChatTurns,
              responseState = uiState.aiResponseState,
              onClearChat = onClearAiChat,
            )
          }
        }

        AuditLogCard(
          entries = uiState.auditEntries,
          onClear = onClearAuditLog,
          modifier = Modifier.weight(0.9f).fillMaxSize(),
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.TopCenter),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          OutlinedButton(
            onClick = onBackToCleanMode,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("back_to_clean_mode_button"),
            shape = MaterialTheme.shapes.small,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.core_back_to_clean_mode))
          }
        }
        item {
          ConsoleHeader(
            visualState = uiState.aiVisualState,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
          )
        }
        item {
          CartoonStageCard(
            selectedGender = uiState.selectedGender,
            selectedActivity = uiState.characterActivity,
            quality = uiState.cartoonQuality,
            isSpeaking = uiState.isSpeaking,
            onGenderChange = onSelectCharacterGender,
            onActivityChange = onSelectCharacterActivity,
            onTierChange = onSelectRenderTier,
          )
        }
        item {
          KillSwitchGuardCard(
            uiState = uiState,
            onToggleKillSwitch = onToggleKillSwitch,
          )
        }
        item {
          PersonaGenderCard(
            uiState = uiState,
            onSelectPersona = onSelectPersona,
            onSelectGender = onSelectGender,
            onToggleCloudTts = onToggleCloudTts,
            onPreviewVoice = onPreviewVoice,
          )
        }
        item {
          UserProfileCard(
            userName = uiState.userName,
            onUserNameChange = onUserNameChange,
            onSaveUserName = onSaveUserName,
          )
        }
        item {
          PinnedMemoryCard(
            pinnedMemory = uiState.pinnedMemory,
            onMemoryChange = onPinnedMemoryChange,
            onClearMemory = onClearPinnedMemory,
          )
        }
        item {
          CommandDispatchCard(
            uiState = uiState,
            onInputChange = onCommandInputChange,
            onDispatch = onDispatchCommand,
            onMicClick = onMicClick,
            onQuickAction = onQuickAction,
          )
        }
        item {
          FeatureToolboxCard(
            busyModeEnabled = uiState.busyModeEnabled,
            busyPendingCount = uiState.busyPendingCount,
            onOpenAppFeature = onOpenAppFeature,
            onTypeTextFeature = onTypeTextFeature,
            onPrepareCall = onPrepareCall,
            onPrepareMessage = onPrepareMessage,
            onAnnounceBusySummary = onAnnounceBusySummary,
          )
        }
        item {
          VoiceLockCard(
            state = uiState.voiceLockState,
            onToggleEnabled = onToggleVoiceLock,
            onEnrollSample = onEnrollVoiceSample,
            onVerifySpeaker = onVerifyVoiceSample,
            onClearEnrollment = onClearVoiceLock,
          )
        }
        item {
          SetupPermissionsCard(
            setupStep = uiState.setupStep,
            snapshot = uiState.permissionSnapshot,
            onRefresh = onRefreshPermissions,
            onToggleMessageOption = onToggleMessageOption,
            onToggleNotificationOption = onToggleNotificationOption,
            onToggleOverviewOption = onToggleOverviewOption,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onOpenAccessibilitySettings = onOpenSettings,
            onOpenSetupWizard = onOpenSetupWizard,
          )
        }
        item {
          AppAccessControlCard(
            apps = uiState.controlledApps,
            onToggleApp = onToggleControlledApp,
            onOpenApp = onOpenControlledApp,
            onTypeInApp = onControlledType,
            onClickInApp = onControlledClick,
          )
        }
        item {
          RishaRulesCard(
            wakeWordOnlyVoice = uiState.wakeWordOnlyVoice,
            liveTalkingEnabled = uiState.liveTalkingEnabled,
            allowScreenControlWhenScreenOff = uiState.allowScreenControlWhenScreenOff,
            keepAwakeWhileTalking = uiState.keepAwakeWhileTalking,
            executionContext = uiState.executionContext,
            detectedLanguage = uiState.lastDetectedLanguage,
            permittedUniversalApps = uiState.permittedUniversalApps,
            onToggleWakeWordOnly = onToggleWakeWordOnly,
            onToggleLiveTalking = onToggleLiveTalking,
            onToggleScreenOffControl = onToggleScreenOffControl,
            onToggleKeepAwake = onToggleKeepAwake,
            onGrantApp = onGrantUniversalApp,
            onRevokeApp = onRevokeUniversalApp,
            onGrantAllApps = onGrantAllInstalledApps,
            onRevokeAllApps = onRevokeAllUniversalApps,
            onOpenUniversalApp = onOpenUniversalApp,
          )
        }
        item {
          SafeScannerCard(
            report = uiState.scanReport,
            isScanning = uiState.isScanningDevice,
            onRunScan = onRunSafeScan,
            onRequestCleanup = onRequestFileCleanup,
          )
        }
        item {
          AiConversationCard(
            turns = uiState.aiChatTurns,
            responseState = uiState.aiResponseState,
            onClearChat = onClearAiChat,
          )
        }
        item {
          AuditLogCard(
            entries = uiState.auditEntries,
            onClear = onClearAuditLog,
            modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp, max = 380.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ConsoleHeader(
  visualState: AiVisualState,
  onOpenSettings: () -> Unit,
  onLogout: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.weight(1f),
      ) {
        AiStatusOrb(state = visualState)
        Column {
          Text(
            text = stringResource(R.string.console_title, AGENT_NAME),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = visualState.label,
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (visualState == AiVisualState.KILLED) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onLogout,
        modifier = Modifier.size(48.dp).testTag("byok_clear_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Logout,
          contentDescription = stringResource(R.string.byok_clear_button),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilledTonalButton(
        onClick = onOpenSettings,
        modifier =
          Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_accessibility_settings_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(
          imageVector = Icons.Default.Settings,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.open_accessibility_settings),
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
        )
      }

      OutlinedButton(
        onClick = onLogout,
        modifier = Modifier.heightIn(min = 48.dp).testTag("logout_key_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Text(
          text = stringResource(R.string.byok_clear_button),
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun KillSwitchGuardCard(
  uiState: MultiAgentUiState,
  onToggleKillSwitch: () -> Unit,
) {
  val isHalted = uiState.killSwitchEngaged
  val containerColor by
    animateColorAsState(
      targetValue =
        if (isHalted) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.surface,
      animationSpec = tween(240),
      label = "guardCardContainer",
    )
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isHalted) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.outline,
      animationSpec = tween(240),
      label = "guardCardBorder",
    )

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, borderColor),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusPill(
          label =
            if (isHalted) stringResource(R.string.kill_switch_active)
            else stringResource(R.string.kill_switch_ready),
          color =
            if (isHalted) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.tertiary,
          icon = if (isHalted) Icons.Default.Warning else Icons.Default.Shield,
        )

        StatusPill(
          label =
            if (uiState.serviceConnected) stringResource(R.string.service_connected)
            else stringResource(R.string.service_disconnected),
          color =
            if (uiState.serviceConnected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.secondary,
          icon = Icons.Default.Security,
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.small,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.active_package_label),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = uiState.currentPackage ?: stringResource(R.string.active_package_unknown),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(start = 12.dp),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Session Actions",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${uiState.sessionActionCount} / 15",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Button(
        onClick = onToggleKillSwitch,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("kill_switch_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (isHalted) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.error,
            contentColor =
              if (isHalted) MaterialTheme.colorScheme.onPrimary
              else Color.White,
          ),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(
          imageVector = if (isHalted) Icons.Default.PlayArrow else Icons.Default.StopCircle,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            if (isHalted) stringResource(R.string.kill_switch_button_arm)
            else stringResource(R.string.kill_switch_button_halt),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun PersonaGenderCard(
  uiState: MultiAgentUiState,
  onSelectPersona: (AgentPersona) -> Unit,
  onSelectGender: (VoiceGender) -> Unit,
  onToggleCloudTts: (Boolean) -> Unit,
  onPreviewVoice: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.persona_section_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        val ttsLabel =
          when (uiState.ttsStatus) {
            TtsStatus.READY -> stringResource(R.string.tts_status_ready)
            TtsStatus.INITIALIZING -> stringResource(R.string.tts_status_initializing)
            TtsStatus.SAFE_FALLBACK -> stringResource(R.string.tts_status_fallback)
          }
        Text(
          text = ttsLabel,
          style = MaterialTheme.typography.labelSmall,
          color =
            if (uiState.ttsStatus == TtsStatus.READY) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.secondary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CartoonAgentCharacter(
          persona = uiState.selectedPersona,
          isAuthenticated = uiState.apiKeyState.isAuthenticated,
          killSwitchActive = uiState.killSwitchEngaged,
          isSpeaking = uiState.isSpeaking || uiState.isListening,
          isBusy = uiState.apiKeyState.isVerifying,
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = uiState.selectedPersona.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = uiState.selectedPersona.tagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (uiState.activeVoiceLabel.isNotBlank()) {
            Text(
              text = uiState.activeVoiceLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      val personas = remember { AgentPersona.entries }
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        personas.chunked(2).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowItems.forEach { persona ->
              val selected = uiState.selectedPersona == persona
              PersonaOptionTile(
                persona = persona,
                selected = selected,
                onClick = { onSelectPersona(persona) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
          VoiceGender.entries.forEachIndexed { index, gender ->
            SegmentedButton(
              selected = uiState.selectedGender == gender,
              onClick = { onSelectGender(gender) },
              shape =
                SegmentedButtonDefaults.itemShape(index = index, count = VoiceGender.entries.size),
              modifier =
                Modifier.heightIn(min = 48.dp)
                  .testTag("gender_${gender.name.lowercase(Locale.ROOT)}_button"),
            ) {
              Text(
                text =
                  when (gender) {
                    VoiceGender.BOY -> stringResource(R.string.gender_boy)
                    VoiceGender.GIRL -> stringResource(R.string.gender_girl)
                  },
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
              )
            }
          }
        }

        OutlinedButton(
          onClick = onPreviewVoice,
          modifier = Modifier.heightIn(min = 48.dp).testTag("preview_voice_button"),
        ) {
          Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.test_voice_button),
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }

      if (uiState.activeVoiceLabel.isNotBlank()) {
        Text(
          text = uiState.activeVoiceLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.cloud_tts_toggle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
          checked = uiState.useCloudGeminiTts,
          onCheckedChange = onToggleCloudTts,
          modifier = Modifier.testTag("cloud_tts_toggle"),
        )
      }
    }
  }
}

@Composable
private fun PersonaOptionTile(
  persona: AgentPersona,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val icon =
    when (persona) {
      AgentPersona.VILLAIN -> Icons.Default.Warning
      AgentPersona.CUTE_ROMANTIC -> Icons.Default.Favorite
      AgentPersona.CALM_STRATEGIST -> Icons.Default.Psychology
      AgentPersona.ENERGETIC_SCOUT -> Icons.Default.Bolt
    }
  val title =
    when (persona) {
      AgentPersona.VILLAIN -> stringResource(R.string.persona_villain)
      AgentPersona.CUTE_ROMANTIC -> stringResource(R.string.persona_cute_romantic)
      AgentPersona.CALM_STRATEGIST -> stringResource(R.string.persona_calm_strategist)
      AgentPersona.ENERGETIC_SCOUT -> stringResource(R.string.persona_energetic_scout)
    }

  val containerColor =
    if (selected) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
  val borderColor =
    if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

  Surface(
    onClick = onClick,
    modifier =
      modifier.heightIn(min = 68.dp).testTag("persona_card_${persona.name.lowercase(Locale.ROOT)}"),
    shape = MaterialTheme.shapes.small,
    color = containerColor,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color =
            if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = persona.tagline,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun UserProfileCard(
  userName: String,
  onUserNameChange: (String) -> Unit,
  onSaveUserName: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Person,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.user_profile_title),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      OutlinedTextField(
        value = userName,
        onValueChange = onUserNameChange,
        label = { Text(text = stringResource(R.string.user_name_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSaveUserName() }),
        modifier = Modifier.fillMaxWidth().testTag("user_name_input"),
        shape = MaterialTheme.shapes.small,
      )

      Button(
        onClick = onSaveUserName,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_user_name_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Text(
          text = stringResource(R.string.user_name_save_button),
          style = MaterialTheme.typography.titleSmall,
        )
      }
    }
  }
}

@Composable
private fun PinnedMemoryCard(
  pinnedMemory: String,
  onMemoryChange: (String) -> Unit,
  onClearMemory: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Bookmark,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = stringResource(R.string.pinned_memory_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        TextButton(
          onClick = onClearMemory,
          enabled = pinnedMemory.isNotEmpty(),
          modifier = Modifier.heightIn(min = 48.dp).testTag("clear_pinned_memory_button"),
        ) {
          Text(text = stringResource(R.string.pinned_memory_clear))
        }
      }

      OutlinedTextField(
        value = pinnedMemory,
        onValueChange = onMemoryChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("pinned_memory_input"),
        shape = MaterialTheme.shapes.small,
      )
    }
  }
}

@Composable
private fun CommandDispatchCard(
  uiState: MultiAgentUiState,
  onInputChange: (String) -> Unit,
  onDispatch: () -> Unit,
  onMicClick: () -> Unit,
  onQuickAction: (SafeAction) -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Terminal,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.command_section_title),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = uiState.commandInput,
          onValueChange = onInputChange,
          placeholder = {
            Text(
              text = stringResource(R.string.command_input_hint),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { onDispatch() }),
          modifier = Modifier.weight(1f).testTag("command_input"),
          shape = MaterialTheme.shapes.small,
        )

        FilledIconButton(
          onClick = onMicClick,
          modifier = Modifier.size(56.dp).testTag("mic_command_button"),
          shape = MaterialTheme.shapes.small,
          colors =
            IconButtonDefaults.filledIconButtonColors(
              containerColor =
                if (uiState.isListening) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.secondaryContainer,
              contentColor =
                if (uiState.isListening) Color.White
                else MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        ) {
          Icon(
            imageVector = if (uiState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
            contentDescription =
              if (uiState.isListening) stringResource(R.string.voice_input_stop)
              else stringResource(R.string.voice_input_start),
          )
        }

        Button(
          onClick = onDispatch,
          modifier = Modifier.heightIn(min = 56.dp).testTag("dispatch_command_button"),
          shape = MaterialTheme.shapes.small,
          contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = stringResource(R.string.dispatch_button),
          )
        }
      }

      Text(
        text = "স্ট্যাটাস: ${uiState.statusMessage}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
      )

      Text(
        text = stringResource(R.string.quick_actions_label),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SafeAction.entries.forEach { action ->
          val isStop = action == SafeAction.STOP
          val icon =
            when (action) {
              SafeAction.BACK -> Icons.AutoMirrored.Filled.ArrowBack
              SafeAction.HOME -> Icons.Default.Home
              SafeAction.NOTIFICATIONS -> Icons.Default.Notifications
              SafeAction.STOP -> Icons.Default.StopCircle
            }
          val label =
            when (action) {
              SafeAction.BACK -> stringResource(R.string.action_back)
              SafeAction.HOME -> stringResource(R.string.action_home)
              SafeAction.NOTIFICATIONS -> stringResource(R.string.action_notifications)
              SafeAction.STOP -> stringResource(R.string.action_stop)
            }

          FilterChip(
            selected = isStop && uiState.killSwitchEngaged,
            onClick = { onQuickAction(action) },
            label = {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors =
              if (isStop) {
                FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                  labelColor = MaterialTheme.colorScheme.onErrorContainer,
                  iconColor = MaterialTheme.colorScheme.error,
                )
              } else {
                FilterChipDefaults.filterChipColors()
              },
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("quick_action_${action.commandKeyword}"),
          )
        }
      }
    }
  }
}

@Composable
private fun CartoonStageCard(
  selectedGender: VoiceGender,
  selectedActivity: CharacterActivity,
  quality: CartoonQuality,
  isSpeaking: Boolean,
  onGenderChange: (CharacterVoiceGender) -> Unit,
  onActivityChange: (CharacterActivity) -> Unit,
  onTierChange: (RenderTier) -> Unit,
) {
  val characterGender =
    when (selectedGender) {
      VoiceGender.BOY -> CharacterVoiceGender.MALE
      VoiceGender.GIRL -> CharacterVoiceGender.FEMALE
    }
  val renderTier =
    when (quality) {
      CartoonQuality.ULTRA_4K -> RenderTier.ULTRA_4K
      CartoonQuality.HIGH_2K -> RenderTier.HIGH_2K
      CartoonQuality.LITE -> RenderTier.LITE
    }
  val displayedActivity = if (isSpeaking) CharacterActivity.TALKING else selectedActivity

  Card(
    modifier = Modifier.fillMaxWidth().testTag("cartoon_stage_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.cartoon_stage_title),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = "${characterGender.label} • ${renderTier.label}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
      }

      RihadOrRishaStage(
        gender = characterGender,
        activity = displayedActivity,
        tier = renderTier,
        isSpeaking = isSpeaking || displayedActivity == CharacterActivity.TALKING,
      )

      CharacterControlBar(
        gender = characterGender,
        activity = selectedActivity,
        tier = renderTier,
        onGenderChange = onGenderChange,
        onActivityChange = onActivityChange,
        onTierChange = onTierChange,
      )
    }
  }
}

@Composable
private fun FeatureToolboxCard(
  busyModeEnabled: Boolean,
  busyPendingCount: Int,
  onOpenAppFeature: (String) -> Unit,
  onTypeTextFeature: (String) -> Unit,
  onPrepareCall: (String) -> Unit,
  onPrepareMessage: (String, String) -> Unit,
  onAnnounceBusySummary: () -> Unit,
) {
  var appTarget by remember { mutableStateOf("") }
  var typePayload by remember { mutableStateOf("") }
  var commRecipient by remember { mutableStateOf("") }
  var commMessage by remember { mutableStateOf("") }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("feature_toolbox_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Launch,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.feature_toolbox_title),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = appTarget,
          onValueChange = { appTarget = it },
          label = { Text(text = stringResource(R.string.feature_app_target_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("feature_app_target_input"),
          shape = MaterialTheme.shapes.small,
        )
        FilledTonalButton(
          onClick = { onOpenAppFeature(appTarget) },
          modifier = Modifier.heightIn(min = 52.dp).testTag("feature_open_app_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(imageVector = Icons.Default.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(text = stringResource(R.string.feature_open_app_button), maxLines = 1)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = typePayload,
          onValueChange = { typePayload = it },
          label = { Text(text = stringResource(R.string.feature_type_text_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("feature_type_text_input"),
          shape = MaterialTheme.shapes.small,
        )
        FilledTonalButton(
          onClick = { onTypeTextFeature(typePayload) },
          modifier = Modifier.heightIn(min = 52.dp).testTag("feature_type_text_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(imageVector = Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(text = stringResource(R.string.feature_type_text_button), maxLines = 1)
        }
      }

      OutlinedTextField(
        value = commRecipient,
        onValueChange = { commRecipient = it },
        label = { Text(text = stringResource(R.string.feature_comm_recipient_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("feature_comm_recipient_input"),
        shape = MaterialTheme.shapes.small,
      )

      OutlinedTextField(
        value = commMessage,
        onValueChange = { commMessage = it },
        label = { Text(text = stringResource(R.string.feature_comm_message_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("feature_comm_message_input"),
        shape = MaterialTheme.shapes.small,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = { onPrepareCall(commRecipient) },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("feature_prepare_call_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.feature_prepare_call_button), maxLines = 1)
        }

        FilledTonalButton(
          onClick = { onPrepareMessage(commRecipient, commMessage) },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("feature_prepare_msg_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(imageVector = Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.feature_prepare_msg_button), maxLines = 1)
        }
      }

      OutlinedButton(
        onClick = onAnnounceBusySummary,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("feature_busy_summary_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(imageVector = Icons.Default.Summarize, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            "${stringResource(R.string.feature_busy_summary_button)} ($busyPendingCount)" +
              if (busyModeEnabled) " • ON" else "",
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun VoiceLockCard(
  state: VoiceLockUiState,
  onToggleEnabled: (Boolean) -> Unit,
  onEnrollSample: () -> Unit,
  onVerifySpeaker: () -> Unit,
  onClearEnrollment: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("voice_lock_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.RecordVoiceOver,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.voice_lock_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        StatusPill(
          label =
            if (state.isEnrolled) {
              "${stringResource(R.string.voice_lock_enrolled)} (${state.sampleCount})"
            } else {
              "${stringResource(R.string.voice_lock_not_enrolled)} (${state.sampleCount}/2)"
            },
          color =
            if (state.isEnrolled) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.secondary,
          icon = Icons.Default.VerifiedUser,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.voice_lock_toggle_label),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
          checked = state.enabled,
          onCheckedChange = onToggleEnabled,
          modifier = Modifier.testTag("voice_lock_switch"),
        )
      }

      state.lastVerification?.let { last ->
        val badgeColor =
          when (last.status) {
            VoiceAuthStatus.VERIFIED_OWNER -> MaterialTheme.colorScheme.tertiary
            VoiceAuthStatus.SPOOF_OR_NOISE_REJECTED -> MaterialTheme.colorScheme.error
            VoiceAuthStatus.LOW_CONFIDENCE,
            VoiceAuthStatus.NOT_ENROLLED -> MaterialTheme.colorScheme.secondary
          }
        Surface(
          color = badgeColor.copy(alpha = 0.12f),
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("voice_lock_result_banner"),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "${last.status.name} • ${"%.0f".format(last.score * 100f)}%",
              style = MaterialTheme.typography.labelMedium,
              color = badgeColor,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = last.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Button(
        onClick = onEnrollSample,
        enabled = !state.isRecordingSample,
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("enroll_voice_sample_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        if (state.isRecordingSample) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.voice_lock_recording))
        } else {
          Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${stringResource(R.string.voice_lock_enroll_button)} (${state.sampleCount}/2)",
            maxLines = 1,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onVerifySpeaker,
          enabled = !state.isRecordingSample && state.isEnrolled,
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("verify_voice_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.voice_lock_verify_button), maxLines = 1)
        }

        OutlinedButton(
          onClick = onClearEnrollment,
          enabled = !state.isRecordingSample && state.sampleCount > 0,
          modifier = Modifier.heightIn(min = 48.dp).testTag("clear_voice_lock_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Text(text = stringResource(R.string.voice_lock_reset_button), maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun SetupPermissionsCard(
  setupStep: SetupStep,
  snapshot: PermissionStatusSnapshot,
  onRefresh: () -> Unit,
  onToggleMessageOption: (Boolean) -> Unit,
  onToggleNotificationOption: (Boolean) -> Unit,
  onToggleOverviewOption: (Boolean) -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onOpenNotificationSettings: () -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenSetupWizard: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("setup_permissions_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.setup_permissions_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        TextButton(
          onClick = onRefresh,
          modifier = Modifier.heightIn(min = 48.dp).testTag("setup_refresh_permissions_button"),
        ) {
          Text(text = stringResource(R.string.setup_permissions_refresh), maxLines = 1)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SetupStep.entries.forEach { step ->
          FilterChip(
            selected = setupStep == step,
            onClick = {},
            label = { Text(text = step.label, maxLines = 1) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("setup_step_${step.name.lowercase()}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StatusPill(
          label =
            if (snapshot.canDrawOverlayOverview) "Overlay: অনুমোদিত"
            else "Overlay: অনুমোদন বাকি",
          color =
            if (snapshot.canDrawOverlayOverview) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.secondary,
          icon = Icons.Default.Apps,
        )
        StatusPill(
          label =
            if (snapshot.isNotificationAccessEnabled) "Notif: অনুমোদিত"
            else "Notif: অনুমোদন বাকি",
          color =
            if (snapshot.isNotificationAccessEnabled) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.secondary,
          icon = Icons.Default.Notifications,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.setup_option_message),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = snapshot.messageOptionEnabled,
          onCheckedChange = onToggleMessageOption,
          modifier = Modifier.testTag("setup_message_option_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.setup_option_notification),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = snapshot.notificationOptionEnabled,
          onCheckedChange = onToggleNotificationOption,
          modifier = Modifier.testTag("setup_notification_option_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.setup_option_overview),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = snapshot.overviewOptionEnabled,
          onCheckedChange = onToggleOverviewOption,
          modifier = Modifier.testTag("setup_overview_option_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onOpenOverlaySettings,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("setup_open_overlay_button"),
          shape = MaterialTheme.shapes.small,
          contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
          Text(
            text = stringResource(R.string.setup_open_overlay_button),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        FilledTonalButton(
          onClick = onOpenNotificationSettings,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("setup_open_notif_button"),
          shape = MaterialTheme.shapes.small,
          contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
          Text(
            text = stringResource(R.string.setup_open_notif_button),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OutlinedButton(
          onClick = onOpenAccessibilitySettings,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("setup_open_acc_button"),
          shape = MaterialTheme.shapes.small,
          contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
          Text(
            text = stringResource(R.string.setup_open_acc_button),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Button(
        onClick = onOpenSetupWizard,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("setup_open_wizard_button"),
        shape = MaterialTheme.shapes.small,
      ) {
        Text(text = stringResource(R.string.setup_wizard_open_button))
      }
    }
  }
}

@Composable
private fun AppAccessControlCard(
  apps: List<ControlledAppItem>,
  onToggleApp: (String, Boolean) -> Unit,
  onOpenApp: (String) -> Unit,
  onTypeInApp: (String, String) -> Unit,
  onClickInApp: (String, String) -> Unit,
) {
  var selectedPackage by remember(apps) {
    mutableStateOf(
      apps.firstOrNull { it.isAllowed }?.packageName ?: apps.firstOrNull()?.packageName.orEmpty()
    )
  }
  var automationInput by remember { mutableStateOf("") }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("app_access_control_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Apps,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.app_access_title),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      Text(
        text = stringResource(R.string.app_access_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      apps.forEach { appItem ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = appItem.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = appItem.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Switch(
              checked = appItem.isAllowed,
              onCheckedChange = { allowed ->
                onToggleApp(appItem.packageName, allowed)
                if (allowed) {
                  selectedPackage = appItem.packageName
                }
              },
              modifier = Modifier.testTag("app_access_switch_${appItem.id}"),
            )

            FilledTonalButton(
              onClick = { onOpenApp(appItem.packageName) },
              enabled = appItem.isAllowed,
              modifier =
                Modifier.heightIn(min = 48.dp).testTag("app_access_open_${appItem.id}"),
              shape = MaterialTheme.shapes.small,
              contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
              Text(text = stringResource(R.string.app_access_open_button), maxLines = 1)
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        apps.forEach { appItem ->
          FilterChip(
            selected = selectedPackage == appItem.packageName,
            onClick = { selectedPackage = appItem.packageName },
            label = { Text(text = appItem.label, maxLines = 1) },
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("app_access_target_${appItem.id}"),
          )
        }
      }

      OutlinedTextField(
        value = automationInput,
        onValueChange = { automationInput = it },
        label = { Text(text = stringResource(R.string.app_access_input_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("app_access_text_input"),
        shape = MaterialTheme.shapes.small,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = { onTypeInApp(selectedPackage, automationInput) },
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("app_access_type_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.EditNote,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.app_access_type_button), maxLines = 1)
        }

        FilledTonalButton(
          onClick = { onClickInApp(selectedPackage, automationInput) },
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("app_access_click_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.TouchApp,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.app_access_click_button), maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun RishaRulesCard(
  wakeWordOnlyVoice: Boolean,
  liveTalkingEnabled: Boolean,
  allowScreenControlWhenScreenOff: Boolean,
  keepAwakeWhileTalking: Boolean,
  executionContext: AppExecutionContext,
  detectedLanguage: DetectedLanguage,
  permittedUniversalApps: List<String>,
  onToggleWakeWordOnly: (Boolean) -> Unit,
  onToggleLiveTalking: (Boolean) -> Unit,
  onToggleScreenOffControl: (Boolean) -> Unit,
  onToggleKeepAwake: (Boolean) -> Unit,
  onGrantApp: (String) -> Unit,
  onRevokeApp: (String) -> Unit,
  onGrantAllApps: () -> Unit,
  onRevokeAllApps: () -> Unit,
  onOpenUniversalApp: (String) -> Unit,
) {
  var packageInput by remember { mutableStateOf("") }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("risha_rules_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.risha_rules_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        StatusPill(
          label = stringResource(R.string.risha_adult_filter_badge),
          color = MaterialTheme.colorScheme.tertiary,
          icon = Icons.Default.VerifiedUser,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StatusPill(
          label = executionContext.banglaLabel,
          color =
            if (executionContext == AppExecutionContext.OUTSIDE_OVERLAY) {
              MaterialTheme.colorScheme.secondary
            } else {
              MaterialTheme.colorScheme.primary
            },
          icon = Icons.Default.Apps,
        )
        StatusPill(
          label = "ভাষা: ${detectedLanguage.label}",
          color = MaterialTheme.colorScheme.tertiary,
          icon = Icons.Default.AutoAwesome,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.risha_wake_toggle_label),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = wakeWordOnlyVoice,
          onCheckedChange = onToggleWakeWordOnly,
          modifier = Modifier.testTag("risha_wake_word_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.live_talking_toggle_label),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = liveTalkingEnabled,
          onCheckedChange = onToggleLiveTalking,
          modifier = Modifier.testTag("risha_live_talking_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.live_screen_off_toggle_label),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = allowScreenControlWhenScreenOff,
          onCheckedChange = onToggleScreenOffControl,
          modifier = Modifier.testTag("risha_screen_off_control_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.live_wake_lock_toggle_label),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = keepAwakeWhileTalking,
          onCheckedChange = onToggleKeepAwake,
          modifier = Modifier.testTag("risha_wake_lock_switch"),
        )
      }

      OutlinedTextField(
        value = packageInput,
        onValueChange = { packageInput = it },
        label = { Text(text = stringResource(R.string.universal_app_input_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("universal_app_package_input"),
        shape = MaterialTheme.shapes.small,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = { onGrantApp(packageInput) },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("universal_grant_app_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Text(text = stringResource(R.string.universal_grant_app_button), maxLines = 1)
        }
        FilledTonalButton(
          onClick = { onOpenUniversalApp(packageInput) },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("universal_open_app_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.Launch,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.universal_open_app_button), maxLines = 1)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onGrantAllApps,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("universal_grant_all_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Icon(
            imageVector = Icons.Default.Apps,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.universal_grant_all_button), maxLines = 1)
        }
        OutlinedButton(
          onClick = onRevokeAllApps,
          enabled = permittedUniversalApps.isNotEmpty(),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("universal_revoke_all_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Text(text = stringResource(R.string.universal_revoke_all_button), maxLines = 1)
        }
      }

      Text(
        text = "অনুমোদিত অ্যাপ (${permittedUniversalApps.size})",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (permittedUniversalApps.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          permittedUniversalApps.take(12).forEach { pkg ->
            FilterChip(
              selected = true,
              onClick = { onOpenUniversalApp(pkg) },
              label = { Text(text = pkg.substringAfterLast('.'), maxLines = 1) },
              trailingIcon = {
                IconButton(
                  onClick = { onRevokeApp(pkg) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove $pkg",
                    modifier = Modifier.size(16.dp),
                  )
                }
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("universal_chip_$pkg"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SafeScannerCard(
  report: ScanReport?,
  isScanning: Boolean,
  onRunScan: () -> Unit,
  onRequestCleanup: (String) -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("safe_scanner_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Default.Security,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.safe_scan_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Button(
          onClick = onRunScan,
          enabled = !isScanning,
          modifier = Modifier.heightIn(min = 48.dp).testTag("safe_scan_run_button"),
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            text =
              if (isScanning) stringResource(R.string.safe_scan_scanning)
              else stringResource(R.string.safe_scan_run_button),
            maxLines = 1,
          )
        }
      }

      Text(
        text = stringResource(R.string.safe_scan_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (report != null) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text =
                "ইনস্টলড অ্যাপ: ${report.installedAppCount} • পরীক্ষা করা ফাইল: ${report.downloadFileCount}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            if (report.candidateLargeOrOldFiles.isEmpty()) {
              Text(
                text = stringResource(R.string.safe_scan_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              report.candidateLargeOrOldFiles.forEachIndexed { idx, label ->
                val path = report.candidateFilePaths.getOrNull(idx)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "• $label",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (path != null) {
                    TextButton(
                      onClick = { onRequestCleanup(path) },
                      modifier =
                        Modifier.heightIn(min = 48.dp).testTag("safe_scan_cleanup_$idx"),
                    ) {
                      Text(text = stringResource(R.string.safe_scan_cleanup_button))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AiConversationCard(
  turns: List<AiChatTurn>,
  responseState: AiResponseState,
  onClearChat: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("ai_chat_card"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.ai_chat_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        TextButton(
          onClick = onClearChat,
          enabled = turns.isNotEmpty() || responseState !is AiResponseState.Idle,
          modifier = Modifier.heightIn(min = 48.dp).testTag("clear_ai_chat_button"),
        ) {
          Text(text = stringResource(R.string.ai_chat_clear))
        }
      }

      if (turns.isEmpty() && responseState is AiResponseState.Idle) {
        Text(
          text = stringResource(R.string.ai_chat_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          turns.forEach { turn ->
            Surface(
              color =
                if (turn.isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = if (turn.isUser) "আপনি" else AGENT_NAME,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (turn.isUser) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiary,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = turn.text,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          when (responseState) {
            AiResponseState.Loading -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                  text = stringResource(R.string.ai_chat_thinking),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            is AiResponseState.Streaming -> {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("ai_streaming_bubble"),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "$AGENT_NAME (লিখছে…)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = responseState.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
            is AiResponseState.Error -> {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().testTag("ai_error_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = responseState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }
            AiResponseState.Idle, is AiResponseState.Success -> Unit
          }
        }
      }
    }
  }
}

@Composable
private fun AuditLogCard(
  entries: List<AuditLogEntry>,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${stringResource(R.string.audit_log_title)} (${entries.size})",
          style = MaterialTheme.typography.titleMedium,
        )
        TextButton(
          onClick = onClear,
          enabled = entries.isNotEmpty(),
          modifier = Modifier.heightIn(min = 48.dp).testTag("clear_audit_log_button"),
        ) {
          Icon(
            imageVector = Icons.Default.DeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(text = stringResource(R.string.audit_log_clear))
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (entries.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Terminal,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = stringResource(R.string.audit_log_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("audit_log_list"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(entries, key = { it.id }) { entry ->
            AuditLogRow(entry = entry, timeFormatter = timeFormatter)
          }
        }
      }
    }
  }
}

@Composable
private fun AuditLogRow(
  entry: AuditLogEntry,
  timeFormatter: SimpleDateFormat,
) {
  val accentColor =
    when (entry.severity) {
      AuditSeverity.INFO -> MaterialTheme.colorScheme.primary
      AuditSeverity.SUCCESS -> MaterialTheme.colorScheme.tertiary
      AuditSeverity.BLOCKED -> MaterialTheme.colorScheme.secondary
      AuditSeverity.CRITICAL -> MaterialTheme.colorScheme.error
    }

  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Box(
        modifier =
          Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(accentColor)
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = entry.source,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = timeFormatter.format(Date(entry.timestampMs)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = entry.message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun StatusPill(
  label: String,
  color: Color,
  icon: ImageVector,
) {
  Surface(
    color = color.copy(alpha = 0.14f),
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
      )
    }
  }
}
