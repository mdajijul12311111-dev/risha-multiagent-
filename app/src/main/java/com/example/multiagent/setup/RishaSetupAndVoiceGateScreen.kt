package com.example.multiagent.setup

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.multiagent.network.AiProviderOption
import com.example.multiagent.network.SecureKeyRepository
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.InputSource

@Composable
fun RishaSetupAndVoiceGateScreen(
  actionGuard: ActionGuard,
  onSetupComplete: (apiKey: String) -> Unit,
  modifier: Modifier = Modifier,
  initialStep: SetupStep = SetupStep.API_KEY,
  initialApiKey: String = "",
  voiceChecker: OwnerVoiceChecker? = null,
  permissionController: RishaPermissionController? = null,
  keyRepository: SecureKeyRepository? = null,
  onBack: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val permController =
    remember(context, permissionController) {
      permissionController ?: RishaPermissionController(context)
    }
  val activeKeyRepo =
    remember(context, keyRepository) { keyRepository ?: SecureKeyRepository(context) }
  val activeVoiceChecker =
    remember(voiceChecker) { voiceChecker ?: OwnerVoiceChecker(matchThreshold = 0.80f) }
  val gatedRunner =
    remember(actionGuard, activeVoiceChecker) {
      StrictVoiceGatedCommandRunner(actionGuard, activeVoiceChecker)
    }

  var step by remember(initialStep) { mutableStateOf(initialStep) }
  var selectedProvider by remember(activeKeyRepo) { mutableStateOf(activeKeyRepo.getActiveProvider()) }
  var apiKey by remember(initialApiKey, selectedProvider) {
    mutableStateOf(
      initialApiKey.ifBlank { activeKeyRepo.getKey(selectedProvider) }
    )
  }
  var showApiKey by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  var permissionSnapshot by remember(permController) { mutableStateOf(permController.getSnapshot()) }
  var overviewEnabled by remember {
    mutableStateOf(
      permController.overviewOptionEnabled ||
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    )
  }
  var messageEnabled by remember { mutableStateOf(permController.messageOptionEnabled) }
  var notificationEnabled by remember {
    mutableStateOf(
      permController.notificationOptionEnabled || permissionSnapshot.isNotificationAccessEnabled
    )
  }

  var sampleInput by remember { mutableStateOf("") }
  var enrolledCount by remember(activeVoiceChecker) {
    mutableIntStateOf(if (activeVoiceChecker.isOwnerEnrolled()) 2 else 0)
  }
  var testVoiceScore by remember { mutableFloatStateOf(0.88f) }
  var testCommand by remember { mutableStateOf("রিশা, WhatsApp খোলো") }
  var gateFeedback by remember { mutableStateOf("") }

  DisposableEffect(lifecycleOwner, permController) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val refreshed = permController.getSnapshot()
        permissionSnapshot = refreshed
        if (refreshed.canDrawOverlayOverview) {
          overviewEnabled = true
          permController.overviewOptionEnabled = true
        }
        if (refreshed.isNotificationAccessEnabled) {
          notificationEnabled = true
          permController.notificationOptionEnabled = true
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  if (step != SetupStep.API_KEY) {
    BackHandler {
      step =
        when (step) {
          SetupStep.PERMISSIONS -> SetupStep.API_KEY
          SetupStep.VOICE_ENROLLMENT -> SetupStep.PERMISSIONS
          SetupStep.READY -> SetupStep.VOICE_ENROLLMENT
          SetupStep.API_KEY -> SetupStep.API_KEY
        }
    }
  } else if (onBack != null) {
    BackHandler { onBack() }
  }

  val stepProgress =
    when (step) {
      SetupStep.API_KEY -> 0.25f
      SetupStep.PERMISSIONS -> 0.50f
      SetupStep.VOICE_ENROLLMENT -> 0.75f
      SetupStep.READY -> 1.0f
    }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 640.dp)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (onBack != null) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("setup_wizard_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.setup_step4_return),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.setup_wizard_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "ধাপ: ${step.label}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      LinearProgressIndicator(
        progress = { stepProgress },
        modifier = Modifier.fillMaxWidth().height(6.dp).testTag("setup_step_progress"),
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SetupStep.entries.forEach { candidate ->
          FilterChip(
            selected = step == candidate,
            onClick = {
              if (candidate != SetupStep.READY || activeVoiceChecker.isOwnerEnrolled()) {
                step = candidate
              }
            },
            label = { Text(candidate.label, maxLines = 1) },
            modifier =
              Modifier.heightIn(min = 48.dp).testTag("setup_chip_${candidate.name.lowercase()}"),
          )
        }
      }

      AnimatedContent(targetState = step, label = "setupWizardStep") { activeStep ->
        when (activeStep) {
          SetupStep.API_KEY -> {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = stringResource(R.string.setup_step1_desc),
                    style = MaterialTheme.typography.bodyLarge,
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  AiProviderOption.entries.forEach { provider ->
                    FilterChip(
                      selected = selectedProvider == provider,
                      onClick = {
                        selectedProvider = provider
                        activeKeyRepo.saveActiveProvider(provider)
                        apiKey = activeKeyRepo.getKey(provider)
                        errorMessage = null
                      },
                      label = { Text(provider.displayName, maxLines = 1) },
                      modifier =
                        Modifier.heightIn(min = 48.dp)
                          .testTag("setup_provider_${provider.name.lowercase()}"),
                    )
                  }
                }

                OutlinedButton(
                  onClick = {
                    runCatching {
                      val intent =
                        Intent(Intent.ACTION_VIEW, Uri.parse(selectedProvider.apiKeyUrl)).apply {
                          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                      context.startActivity(intent)
                    }
                  },
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("setup_open_provider_key_url"),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(selectedProvider.keyPageButtonText, maxLines = 1)
                }

                OutlinedTextField(
                  value = apiKey,
                  onValueChange = {
                    apiKey = it
                    errorMessage = null
                  },
                  label = { Text(selectedProvider.labelText) },
                  placeholder = { Text(selectedProvider.placeholder) },
                  visualTransformation =
                    if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                  trailingIcon = {
                    IconButton(
                      onClick = { showApiKey = !showApiKey },
                      modifier = Modifier.size(48.dp).testTag("setup_api_key_toggle_visibility"),
                    ) {
                      Icon(
                        imageVector =
                          if (showApiKey) Icons.Default.VisibilityOff
                          else Icons.Default.Visibility,
                        contentDescription = stringResource(R.string.byok_toggle_visibility),
                      )
                    }
                  },
                  modifier = Modifier.fillMaxWidth().testTag("setup_api_key_input"),
                  singleLine = true,
                  shape = MaterialTheme.shapes.small,
                )

                errorMessage?.let { msg ->
                  Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("setup_api_key_error"),
                  )
                }

                val step1ErrorMsg = stringResource(R.string.setup_step1_error)
                Button(
                  onClick = {
                    if (apiKey.trim().length < 8) {
                      errorMessage = step1ErrorMsg
                    } else {
                      activeKeyRepo.saveActiveProvider(selectedProvider)
                      activeKeyRepo.saveKey(selectedProvider, apiKey)
                      step = SetupStep.PERMISSIONS
                    }
                  },
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .testTag("setup_api_key_next_button"),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(stringResource(R.string.setup_step1_next))
                }

                OutlinedButton(
                  onClick = {
                    errorMessage = null
                    step = SetupStep.PERMISSIONS
                  },
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("setup_api_key_firebase_skip_button"),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(stringResource(R.string.setup_step1_skip_firebase))
                }
              }
            }
          }

          SetupStep.PERMISSIONS -> {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = stringResource(R.string.setup_step2_desc),
                    style = MaterialTheme.typography.bodyLarge,
                  )
                }

                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text =
                        "ওভারলে: ${if (permissionSnapshot.canDrawOverlayOverview) "সক্রিয়" else "বন্ধ"} • নোটিফিকেশন অ্যাক্সেস: ${if (permissionSnapshot.isNotificationAccessEnabled) "সক্রিয়" else "বন্ধ"}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                PermissionSwitchRow(
                  title = stringResource(R.string.setup_step2_overview),
                  checked = overviewEnabled,
                  testTag = "setup_overview_switch",
                  onCheckedChange = { enabled ->
                    overviewEnabled = enabled
                    permController.overviewOptionEnabled = enabled
                    if (
                      enabled &&
                        !runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
                    ) {
                      permController.openOverviewOverlayPermissionScreen()
                    }
                    permissionSnapshot = permController.getSnapshot()
                  },
                )

                PermissionSwitchRow(
                  title = stringResource(R.string.setup_step2_message),
                  checked = messageEnabled,
                  testTag = "setup_message_switch",
                  onCheckedChange = { enabled ->
                    messageEnabled = enabled
                    permController.messageOptionEnabled = enabled
                    permissionSnapshot = permController.getSnapshot()
                  },
                )

                PermissionSwitchRow(
                  title = stringResource(R.string.setup_step2_notification),
                  checked = notificationEnabled,
                  testTag = "setup_notification_switch",
                  onCheckedChange = { enabled ->
                    notificationEnabled = enabled
                    permController.notificationOptionEnabled = enabled
                    if (enabled && !permissionSnapshot.isNotificationAccessEnabled) {
                      permController.openNotificationAccessScreen()
                    }
                    permissionSnapshot = permController.getSnapshot()
                  },
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = { permController.openNotificationAccessScreen() },
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("setup_open_notif_settings_button"),
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Icon(
                      imageVector = Icons.Default.Notifications,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.setup_open_notif_button), maxLines = 1)
                  }

                  OutlinedButton(
                    onClick = { permController.openAccessibilityPermissionScreen() },
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("setup_accessibility_button"),
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Icon(
                      imageVector = Icons.Default.AccessibilityNew,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.setup_open_acc_button), maxLines = 1)
                  }
                }

                TextButton(
                  onClick = { permissionSnapshot = permController.getSnapshot() },
                  modifier =
                    Modifier.align(Alignment.End)
                      .heightIn(min = 48.dp)
                      .testTag("setup_refresh_permissions_button"),
                ) {
                  Text(stringResource(R.string.setup_permissions_refresh))
                }

                Button(
                  onClick = { step = SetupStep.VOICE_ENROLLMENT },
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .testTag("setup_permissions_next_button"),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(stringResource(R.string.setup_step2_next))
                }
              }
            }
          }

          SetupStep.VOICE_ENROLLMENT -> {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = stringResource(R.string.setup_step3_desc),
                    style = MaterialTheme.typography.bodyLarge,
                  )
                }

                Text(
                  text = "এনরোল করা ভয়েস নমুনা: $enrolledCount / ২",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )

                LinearProgressIndicator(
                  progress = { (enrolledCount / 2f).coerceIn(0f, 1f) },
                  modifier = Modifier.fillMaxWidth().height(6.dp),
                )

                OutlinedTextField(
                  value = sampleInput,
                  onValueChange = { sampleInput = it },
                  label = { Text(stringResource(R.string.setup_step3_sample_label)) },
                  modifier = Modifier.fillMaxWidth().testTag("setup_voice_sample_input"),
                  singleLine = true,
                  shape = MaterialTheme.shapes.small,
                )

                Button(
                  onClick = {
                    if (activeVoiceChecker.enrollOwnerVoiceSample(sampleInput)) {
                      enrolledCount += 1
                      sampleInput = ""
                      gateFeedback = "ভয়েস নমুনা সেভ হয়েছে। মোট নমুনা: $enrolledCount"
                    } else {
                      gateFeedback = "অন্তত ৩ অক্ষরের একটি ভয়েস নমুনা দিন।"
                    }
                  },
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 50.dp)
                      .testTag("setup_enroll_sample_button"),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(stringResource(R.string.setup_step3_enroll_btn))
                }

                HorizontalDivider()

                Text(
                  text =
                    "ভয়েস ম্যাচ টেস্ট স্কোর: ${"%.2f".format(testVoiceScore)} (০.৮০ বা বেশি হলে নিজের ভয়েস)",
                  style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                  value = testVoiceScore,
                  onValueChange = { testVoiceScore = it },
                  valueRange = 0f..1f,
                  modifier = Modifier.fillMaxWidth().testTag("setup_voice_score_slider"),
                )

                OutlinedTextField(
                  value = testCommand,
                  onValueChange = { testCommand = it },
                  label = { Text(stringResource(R.string.setup_step3_test_cmd_label)) },
                  modifier = Modifier.fillMaxWidth().testTag("setup_test_command_input"),
                  singleLine = true,
                  shape = MaterialTheme.shapes.small,
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      val (_, msg) =
                        gatedRunner.runIfOwnerVoiceVerified(
                          commandText = testCommand,
                          source = InputSource.USER_DIRECT,
                          voiceSimilarityScore = testVoiceScore,
                        )
                      gateFeedback = msg
                    },
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("setup_voice_check_button"),
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Text(stringResource(R.string.setup_step3_test_btn))
                  }

                  Button(
                    onClick = {
                      if (activeVoiceChecker.isOwnerEnrolled()) {
                        step = SetupStep.READY
                        onSetupComplete(apiKey.trim())
                      } else {
                        gateFeedback = "আগে কমপক্ষে ২টি ভয়েস নমুনা এনরোল করুন।"
                      }
                    },
                    modifier =
                      Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("setup_complete_button"),
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Icon(
                      imageVector = Icons.Default.CheckCircle,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.setup_step3_done_btn))
                  }
                }

                if (gateFeedback.isNotBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Text(
                      text = gateFeedback,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier =
                        Modifier.fillMaxWidth().padding(12.dp).testTag("setup_gate_feedback_text"),
                    )
                  }
                }
              }
            }
          }

          SetupStep.READY -> {
            Card(
              modifier = Modifier.fillMaxWidth().testTag("setup_ready_card"),
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
              shape = MaterialTheme.shapes.medium,
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.Default.VerifiedUser,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(44.dp),
                )
                Text(
                  text = stringResource(R.string.setup_step4_ready),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (onBack != null) {
                  Button(
                    onClick = onBack,
                    modifier =
                      Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("setup_ready_return_button"),
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Text(stringResource(R.string.setup_step4_return))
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
private fun PermissionSwitchRow(
  title: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
