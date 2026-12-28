package com.example.multiagent.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.multiagent.step2.AvatarState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RishaOrbLayout(
  avatarState: AvatarState,
  standbyBadge: String,
  feedItems: List<Pair<String, String>>,
  onOpenSettings: () -> Unit,
  onQuickDraftEmail: () -> Unit,
  onQuickAlarmPanel: () -> Unit,
  onOrbListenClick: () -> Unit,
  onKillClick: () -> Unit,
  modifier: Modifier = Modifier,
  onSwitchToPanelView: (() -> Unit)? = null,
  onSendTextCommand: (String) -> Unit = {},
  savedNotes: List<String> = emptyList(),
  onAddNote: (String) -> Unit = {},
  onDeleteNote: (String) -> Unit = {},
  onPhotoPicked: (String) -> Unit = {},
  isLiveCallActive: Boolean = false,
  isLiveCallPausedForPhone: Boolean = false,
  onToggleLiveCall: () -> Unit = {},
  onCopyMessage: (String) -> Unit = {},
  onShareMessage: (String) -> Unit = {},
  onOpenSmartReply: () -> Unit = {},
  onPolishDictation: (String, (String) -> Unit) -> Unit = { text, cb -> cb(text) },
  micRmsDb: Float = 0f,
  onAnalyzePhotoUri: (Uri) -> Unit = {},
  onPickPdfDocument: (Uri, String) -> Unit = { _, _ -> },
) {
  var showHistorySheet by remember { mutableStateOf(false) }
  var showFxSheet by remember { mutableStateOf(false) }
  var renderConfig by remember { mutableStateOf(HoloRenderConfig()) }
  var showKeyboardBox by remember { mutableStateOf(false) }
  var typedQuery by remember { mutableStateOf("") }
  var newNoteText by remember { mutableStateOf("") }
  var pickedMediaLabel by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        val label = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "ছবি" }
        pickedMediaLabel = "নির্বাচিত ছবি: $label"
        onPhotoPicked(label)
        onAnalyzePhotoUri(uri)
      }
    }

  val pdfPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val label = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "PDF ডকুমেন্ট" }
        pickedMediaLabel = "নির্বাচিত ফাইল: $label"
        onPickPdfDocument(uri, label)
      }
    }

  val isSpinning =
    avatarState == AvatarState.LISTENING ||
      avatarState == AvatarState.SPEAKING ||
      avatarState == AvatarState.EXECUTING

  val targetOrbColor =
    when (avatarState) {
      AvatarState.LISTENING -> MaterialTheme.colorScheme.tertiary
      AvatarState.SPEAKING -> MaterialTheme.colorScheme.secondary
      AvatarState.EXECUTING -> MaterialTheme.colorScheme.primary
      AvatarState.STOPPED -> MaterialTheme.colorScheme.error
      AvatarState.IDLE -> MaterialTheme.colorScheme.primary
    }
  val orbColor by
    animateColorAsState(
      targetValue = targetOrbColor,
      animationSpec = spring(),
      label = "orb_state_color",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "orb_spin_transition")
  val rotationDeg by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = if (isSpinning) 2200 else 9000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "orb_rotation_angle",
    )

  val targetOrbScale =
    if (avatarState == AvatarState.LISTENING) 1f + (micRmsDb.coerceIn(0f, 1f) * 0.24f) else 1f
  val orbScale by
    animateFloatAsState(
      targetValue = targetOrbScale,
      animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
      label = "orb_rms_scale",
    )

  val context = LocalContext.current
  val hudTelemetry = rememberHudTelemetry(context)

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors =
              listOf(
                if (renderConfig.colorGrading)
                  renderConfig.gradePreset.primaryTint.copy(alpha = 0.13f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                if (renderConfig.colorGrading)
                  renderConfig.gradePreset.shadowSplitTint.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.background,
              )
          )
        )
        .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // ০. HUD টপ সিস্টেম স্ট্যাটাস বার (ব্যাটারি, সময়, ইন্টারনেট সিগন্যাল)
    HudTopStatusBar(
      telemetry = hudTelemetry,
      isOnlineAccent = MaterialTheme.colorScheme.tertiary,
    )

    // ১. ওপরের অংশ (Top Bar): মেনু বাটন (☰) + শিরোনাম + ভিউ টগল + সেটিংস (⚙️)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { showHistorySheet = true },
        modifier = Modifier.testTag("orb_menu_history_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Menu,
          contentDescription = "চ্যাট হিস্ট্রি ও নোট",
          tint = MaterialTheme.colorScheme.onBackground,
        )
      }

      Column(
        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "ELENA / ETHAN SUPPORT",
          color =
            if (renderConfig.colorGrading) renderConfig.gradePreset.primaryTint
            else MaterialTheme.colorScheme.primary,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          style = MaterialTheme.typography.titleSmall,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .clip(CircleShape)
                .background(
                  if (hudTelemetry.isOnline) MaterialTheme.colorScheme.tertiary
                  else MaterialTheme.colorScheme.error
                )
          )
          Text(
            text = if (hudTelemetry.isOnline) "Online • $standbyBadge" else standbyBadge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = { showFxSheet = true },
          modifier = Modifier.testTag("orb_fx_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = "হোলোগ্রাফিক গ্রাফিক্স ইফেক্ট (FX)",
            tint =
              if (renderConfig.colorGrading) renderConfig.gradePreset.primaryTint
              else MaterialTheme.colorScheme.primary,
          )
        }
        IconButton(
          onClick = onToggleLiveCall,
          modifier = Modifier.testTag("orb_live_call_toggle_button"),
        ) {
          Icon(
            imageVector = if (isLiveCallActive) Icons.Filled.CallEnd else Icons.Filled.HeadsetMic,
            contentDescription = if (isLiveCallActive) "লাইভ কল বন্ধ করুন" else "লাইভ ভয়েস কল শুরু করুন",
            tint =
              if (isLiveCallActive) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
          )
        }
        if (onSwitchToPanelView != null) {
          IconButton(
            onClick = onSwitchToPanelView,
            modifier = Modifier.testTag("orb_switch_to_panel_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.ViewAgenda,
              contentDescription = "কন্ট্রোল প্যানেল ভিউ",
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("orb_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = "Settings",
            tint = MaterialTheme.colorScheme.onBackground,
          )
        }
      }
    }

    if (isLiveCallActive || isLiveCallPausedForPhone) {
      Surface(
        color =
          if (isLiveCallPausedForPhone) MaterialTheme.colorScheme.errorContainer
          else MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            if (isLiveCallPausedForPhone)
              "ফোন কল শনাক্ত হয়েছে — অডিও সংঘর্ষ এড়াতে লাইভ AI কল অটো-পজ আছে।"
            else "হ্যান্ডস-ফ্রি লাইভ কল চালু • কথা বলার মাঝে অরবে চাপলে ইন্টারাপ্ট হবে।",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color =
            if (isLiveCallPausedForPhone) MaterialTheme.colorScheme.onErrorContainer
            else MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
    }

    // ২. মাঝের অংশ (Main Screen): গ্লাসমরফিক চ্যাট ডিসপ্লে + (বড় স্ক্রিনে সাইড HUD) + 3D হোলোগ্রাফিক অরব
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
      val showSidePanel = maxWidth >= 600.dp
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (showSidePanel) {
          HolographicSideTelemetryPanel(
            telemetry = hudTelemetry,
            statusLabel = avatarState.label,
            modifier = Modifier.width(196.dp),
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
      if (feedItems.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxSize().padding(20.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "নিচের ভয়েস অরব বা মাইকে ট্যাপ করে কথা বলুন, অথবা কিবোর্ডে লিখুন।",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(feedItems.takeLast(12).reversed()) { (sender, text) ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "$sender: $text",
                color =
                  if (sender == "আপনি") MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              if (sender != "সিস্টেম") {
                IconButton(onClick = { onCopyMessage(text) }) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "কপি করুন",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
                IconButton(onClick = { onShareMessage(text) }) {
                  Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "শেয়ার করুন",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
        }
        }
      }
    }

    // সেন্ট্রাল 3D হোলোগ্রাফিক পার্টিকেল ভয়েস অরব ও অডিও ওয়েভফর্ম
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(184.dp)
            .graphicsLayer {
              scaleX = orbScale
              scaleY = orbScale
            }
            .clip(CircleShape)
            .clickable(onClick = onOrbListenClick)
            .testTag("orb_listen_button"),
      ) {
        HolographicParticleOrb(
          avatarState = avatarState,
          orbColor = orbColor,
          micRmsDb = micRmsDb,
          renderConfig = renderConfig,
        )
        Icon(
          imageVector = Icons.Filled.Mic,
          contentDescription = "Listen",
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(26.dp).graphicsLayer { translationY = -10.dp.toPx() },
        )
      }
      HolographicAudioWaveform(
        avatarState = avatarState,
        waveColor =
          if (renderConfig.colorGrading && avatarState != AvatarState.STOPPED)
            renderConfig.gradePreset.primaryTint
          else orbColor,
        micRmsDb = micRmsDb,
        modifier = Modifier.padding(horizontal = 24.dp),
      )
    }

    pickedMediaLabel?.let { label ->
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { pickedMediaLabel = null }) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "ছবি বাদ দিন",
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
    }

    // ইনলাইন "Ask anything..." কিবোর্ড ও ডিকটেশন বক্স
    AnimatedVisibility(visible = showKeyboardBox) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          OutlinedTextField(
            value = typedQuery,
            onValueChange = { typedQuery = it },
            placeholder = { Text("Ask anything... (বাংলা / English / বাংলিশ)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions =
              KeyboardActions(
                onSend = {
                  val q = typedQuery.trim()
                  if (q.isNotEmpty()) {
                    onSendTextCommand(q)
                    typedQuery = ""
                  }
                }
              ),
            modifier = Modifier.weight(1f).testTag("orb_keyboard_input"),
          )
          IconButton(
            onClick = {
              val q = typedQuery.trim()
              if (q.isNotEmpty()) {
                onPolishDictation(q) { polished -> typedQuery = polished }
              } else {
                onOrbListenClick()
              }
            },
            modifier = Modifier.testTag("orb_dictation_polish_button"),
          ) {
            Icon(
              imageVector =
                if (typedQuery.isNotBlank()) Icons.Filled.AutoFixHigh else Icons.Filled.Mic,
              contentDescription = if (typedQuery.isNotBlank()) "লেখা সাজান" else "ভয়েস ডিকটেশন",
              tint = MaterialTheme.colorScheme.secondary,
            )
          }
          IconButton(
            onClick = {
              val q = typedQuery.trim()
              if (q.isNotEmpty()) {
                onSendTextCommand(q)
                typedQuery = ""
              }
            },
            modifier = Modifier.testTag("orb_keyboard_send_button"),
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

    // ৩. নিচের অংশ (Bottom Control Bar): ছবি/প্লাস (📷) + মাইক (🎤) + কিবোর্ড (⌨️)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedButton(
        onClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("orb_photo_picker_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.AddPhotoAlternate,
          contentDescription = "ছবি যোগ করুন",
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        Text("ছবি", color = MaterialTheme.colorScheme.onBackground)
      }

      Button(
        onClick = onOrbListenClick,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = orbColor,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("orb_bottom_mic_button"),
      ) {
        Icon(Icons.Filled.Mic, contentDescription = "মাইক")
        Spacer(Modifier.width(6.dp))
        Text(
          when (avatarState) {
            AvatarState.LISTENING -> "শুনছে"
            AvatarState.SPEAKING -> "থামিয়ে বলুন"
            else -> "মাইক"
          }
        )
      }

      OutlinedButton(
        onClick = { showKeyboardBox = !showKeyboardBox },
        modifier = Modifier.heightIn(min = 48.dp).testTag("orb_keyboard_toggle_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Keyboard,
          contentDescription = "কিবোর্ড",
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        Text("টাইপ", color = MaterialTheme.colorScheme.onBackground)
      }
    }

    // কুইক টুলস (বাস্তব সমর্থিত শর্টকাট)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = {
          pdfPickerLauncher.launch(arrayOf("application/pdf", "text/plain"))
        },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("orb_pdf_picker_button"),
      ) {
        Text("PDF", color = MaterialTheme.colorScheme.onBackground)
      }
      OutlinedButton(
        onClick = onOpenSmartReply,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("orb_smart_reply_button"),
      ) {
        Text("রিপ্লাই", color = MaterialTheme.colorScheme.onBackground)
      }
      OutlinedButton(
        onClick = onQuickDraftEmail,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("orb_quick_draft_email_button"),
      ) {
        Text("ড্রাফট", color = MaterialTheme.colorScheme.onBackground)
      }
      OutlinedButton(
        onClick = onQuickAlarmPanel,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("orb_quick_alarm_panel_button"),
      ) {
        Text("অ্যালার্ম", color = MaterialTheme.colorScheme.onBackground)
      }
    }

    // সবসময় দৃশ্যমান Kill Switch
    Button(
      onClick = onKillClick,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth().height(54.dp).testTag("orb_kill_switch_button"),
    ) {
      Icon(Icons.Filled.Stop, contentDescription = "Stop or Kill Switch")
      Spacer(Modifier.width(8.dp))
      Text("Stop / Kill Switch", fontWeight = FontWeight.Bold)
    }
  }

  // মেনু বাটন (☰) → চ্যাট হিস্ট্রি ও সেভ করা নোট শিট
  if (showHistorySheet) {
    ModalBottomSheet(
      onDismissRequest = { showHistorySheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "চ্যাট হিস্ট্রি ও সেভ করা নোট",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newNoteText,
            onValueChange = { newNoteText = it },
            placeholder = { Text("নতুন নোট লিখুন...") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("orb_note_input"),
          )
          Button(
            onClick = {
              val clean = newNoteText.trim()
              if (clean.isNotEmpty()) {
                onAddNote(clean)
                newNoteText = ""
              }
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("orb_save_note_button"),
          ) {
            Text("সেভ")
          }
        }

        if (savedNotes.isNotEmpty()) {
          Text(
            text = "সেভ করা নোট",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          savedNotes.forEach { note ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "• $note",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { onDeleteNote(note) }) {
                Icon(
                  imageVector = Icons.Filled.Delete,
                  contentDescription = "নোট মুছুন",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }

        HorizontalDivider()

        Text(
          text = "সাম্প্রতিক কথোপকথন",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        if (feedItems.isEmpty()) {
          Text(
            text = "এখনও কোনো চ্যাট হিস্ট্রি নেই।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          feedItems.takeLast(8).reversed().forEach { (sender, msg) ->
            Text(
              text = "$sender: $msg",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(Modifier.height(12.dp))
      }
    }
  }

  // FX বাটন (✨) → ৬টি হোলোগ্রাফিক রেন্ডার ইফেক্ট কন্ট্রোল শিট
  if (showFxSheet) {
    ModalBottomSheet(
      onDismissRequest = { showFxSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      HoloRenderFxSheetContent(
        config = renderConfig,
        onUpdateConfig = { renderConfig = it },
      )
      Spacer(Modifier.height(16.dp))
    }
  }
}
