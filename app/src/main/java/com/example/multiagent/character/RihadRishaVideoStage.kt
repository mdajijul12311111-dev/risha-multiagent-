package com.example.multiagent.character

import android.content.Context
import android.net.Uri
import android.widget.VideoView
import androidx.annotation.RawRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.AnimeFemaleAccent
import com.example.ui.theme.AnimeMaleAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateTextPrimary

internal fun stageHeightForTier(tier: RenderTier): Dp {
  return when (tier) {
    RenderTier.ULTRA_4K -> 250.dp
    RenderTier.HIGH_2K -> 225.dp
    RenderTier.LITE -> 195.dp
  }
}

internal fun resolveCharacterVideoUri(
  context: Context,
  gender: VoiceGender,
  @RawRes femaleVideoResId: Int,
  @RawRes maleVideoResId: Int,
  customVideoUri: Uri? = null,
): Uri? {
  if (customVideoUri != null) return customVideoUri
  val explicitResId = if (gender == VoiceGender.MALE) maleVideoResId else femaleVideoResId
  if (explicitResId != 0) {
    return Uri.parse("android.resource://${context.packageName}/$explicitResId")
  }
  val candidateNames =
    if (gender == VoiceGender.MALE) {
      listOf("rihad_male_anim", "rihad_video")
    } else {
      listOf("risha_female_anim", "risha_video")
    }
  val discoveredId =
    candidateNames
      .asSequence()
      .map { name ->
        runCatching { context.resources.getIdentifier(name, "raw", context.packageName) }
          .getOrDefault(0)
      }
      .firstOrNull { it != 0 } ?: 0
  return if (discoveredId != 0) {
    Uri.parse("android.resource://${context.packageName}/$discoveredId")
  } else {
    null
  }
}

@Composable
fun RihadRishaVideoStage(
  gender: VoiceGender,
  activity: CharacterActivity,
  tier: RenderTier,
  isSpeaking: Boolean,
  @RawRes femaleVideoResId: Int = 0,
  @RawRes maleVideoResId: Int = 0,
  modifier: Modifier = Modifier,
  customVideoUri: Uri? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val identity = remember(gender) { CharacterIdentity.fromGender(gender) }
  val activeVideoUri =
    remember(context, gender, femaleVideoResId, maleVideoResId, customVideoUri) {
      resolveCharacterVideoUri(
        context = context,
        gender = gender,
        femaleVideoResId = femaleVideoResId,
        maleVideoResId = maleVideoResId,
        customVideoUri = customVideoUri,
      )
    }

  var playbackError by remember(activeVideoUri) { mutableStateOf(false) }
  var isPrepared by remember(activeVideoUri) { mutableStateOf(false) }
  var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      val view = videoViewRef ?: return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_PAUSE -> runCatching { if (view.isPlaying) view.pause() }
        Lifecycle.Event.ON_RESUME ->
          runCatching { if (isPrepared && !playbackError && !view.isPlaying) view.start() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      runCatching { videoViewRef?.stopPlayback() }
      videoViewRef = null
    }
  }

  val stageHeight = stageHeightForTier(tier)
  val stageTitle =
    "${identity.banglaName} • ${if (isSpeaking) "কথা বলছে" else activity.label} • ${tier.label}"
  val accentColor = if (gender == VoiceGender.MALE) AnimeMaleAccent else AnimeFemaleAccent

  if (activeVideoUri == null || playbackError) {
    AnimeLipSyncCharacterStage(
      gender = gender,
      activity = activity,
      tier = tier,
      isSpeaking = isSpeaking,
      modifier = modifier.height(stageHeight),
    )
    return
  }

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .height(stageHeight)
        .semantics { contentDescription = stageTitle }
        .testTag("rihad_risha_video_stage"),
    shape = RoundedCornerShape(20.dp),
    color = ObsidianBg,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stageTitle,
        color = SlateTextPrimary,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(bottom = 6.dp),
      )

      Box(
        modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { ctx ->
            VideoView(ctx).apply {
              setOnPreparedListener { mp ->
                mp.isLooping = true
                // মূল ভয়েস TTS-এর সাথে যেন অডিও ওভারল্যাপ না করে
                mp.setVolume(0f, 0f)
                isPrepared = true
                playbackError = false
                start()
              }
              setOnCompletionListener { mp ->
                runCatching {
                  mp.seekTo(0)
                  mp.start()
                }
              }
              setOnErrorListener { _, _, _ ->
                isPrepared = false
                playbackError = true
                true
              }
              videoViewRef = this
            }
          },
          update = { videoView ->
            videoViewRef = videoView
            val targetTag = activeVideoUri.toString()
            if (videoView.tag != targetTag) {
              videoView.tag = targetTag
              isPrepared = false
              videoView.setVideoURI(activeVideoUri)
            } else if (isPrepared && !videoView.isPlaying) {
              videoView.start()
            }
          },
          onRelease = { view ->
            runCatching { view.stopPlayback() }
            if (videoViewRef === view) {
              videoViewRef = null
            }
          },
        )
      }
    }
  }
}
