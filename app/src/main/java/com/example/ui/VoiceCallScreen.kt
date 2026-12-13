package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChatMessage
import com.example.data.LanguageStyle
import com.example.data.MessageSender
import com.example.data.UserCompanionProfile
import com.example.voice.KiratVoiceManager
import com.example.voice.VoiceAccent

@Composable
fun VoiceCallScreen(
  profile: UserCompanionProfile,
  messagesState: DataState<List<ChatMessage>>,
  replyState: ReplyState,
  voiceManager: KiratVoiceManager,
  onSendVoiceTurn: (String, onReplied: (String, String) -> Unit) -> Unit,
  onToggleAutoSpeak: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
  val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
  val partialTranscript by voiceManager.partialTranscript.collectAsStateWithLifecycle()
  val voiceAccent by voiceManager.voiceAccent.collectAsStateWithLifecycle()
  val voiceError by voiceManager.voiceError.collectAsStateWithLifecycle()

  var lastSpokenByUser by remember { mutableStateOf<String?>(null) }
  var micDeniedNotice by remember { mutableStateOf(false) }

  val isThinking = replyState is ReplyState.Thinking || replyState is ReplyState.Streaming

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      micDeniedNotice = false
      voiceManager.startListening { spoken ->
        lastSpokenByUser = spoken
        onSendVoiceTurn(spoken) { msgId, replyText ->
          if (profile.autoSpeakVoice) {
            voiceManager.speak(replyText, messageId = msgId)
          }
        }
      }
    } else {
      micDeniedNotice = true
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = if (isListening || isSpeaking || isThinking) 1.16f else 1.04f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_scale",
  )

  val latestKiratMessage = remember(messagesState) {
    (messagesState as? DataState.Success)?.data
      ?.lastOrNull { MessageSender.fromRaw(it.sender) == MessageSender.KIRAT }
  }

  val displayKiratText = when (replyState) {
    is ReplyState.Streaming -> replyState.partialText
    else -> latestKiratMessage?.text ?: "Haye meri jaan! ❤️ Bolo, main sun rahi hoon."
  }

  val statusLabel = when {
    isListening -> stringResource(R.string.voice_listening)
    isThinking -> stringResource(R.string.voice_thinking)
    isSpeaking -> stringResource(R.string.voice_speaking)
    else -> stringResource(R.string.voice_tap_to_speak)
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            MaterialTheme.colorScheme.background,
          ),
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = stringResource(R.string.voice_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.voice_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Voice Accent Selection
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          VoiceAccent.entries.forEach { accent ->
            FilterChip(
              selected = voiceAccent == accent,
              onClick = { voiceManager.setVoiceAccent(accent) },
              label = { Text(accent.label, style = MaterialTheme.typography.labelMedium) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            )
          }
        }
      }

      // Animated Kirat Portrait Aura
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .padding(vertical = 24.dp)
          .size(210.dp),
      ) {
        Box(
          modifier = Modifier
            .size(196.dp)
            .scale(pulseScale)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                  MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                  MaterialTheme.colorScheme.background.copy(alpha = 0f),
                ),
              ),
            ),
        )
        Box(
          modifier = Modifier
            .size(164.dp)
            .clip(CircleShape)
            .border(
              width = 2.dp,
              color = if (isListening || isSpeaking) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
              },
              shape = CircleShape,
            ),
        )
        Image(
          painter = painterResource(id = R.drawable.img_kirat_avatar),
          contentDescription = "Kirat voice avatar",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(144.dp)
            .clip(CircleShape),
        )
      }

      // Live Transcript & Kirat Reply Card
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )

          val shownUserSpeech = if (isListening && partialTranscript.isNotBlank()) {
            partialTranscript
          } else {
            lastSpokenByUser
          }

          if (!shownUserSpeech.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "You: \"$shownUserSpeech\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = displayKiratText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )
        }
      }

      AnimatedVisibility(visible = voiceError != null || micDeniedNotice || replyState is ReplyState.Error) {
        val msg = (replyState as? ReplyState.Error)?.message
          ?: voiceError
          ?: "Microphone permission is needed for Voice Date. Grant it to talk hands-free!"
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Controls: Auto-speak toggle + Big Mic Button + Replay/Stop Button
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
          // Stop / Replay Button
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ) {
            IconButton(
              onClick = {
                if (isSpeaking) {
                  voiceManager.stopSpeaking()
                } else {
                  voiceManager.speak(displayKiratText, messageId = latestKiratMessage?.id)
                }
              },
              modifier = Modifier
                .size(52.dp)
                .testTag("voice_replay_stop_button"),
            ) {
              Icon(
                imageVector = if (isSpeaking) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (isSpeaking) "Stop Kirat voice" else "Replay Kirat voice",
              )
            }
          }

          // Primary Talk Button
          Surface(
            shape = CircleShape,
            color = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 6.dp,
          ) {
            IconButton(
              onClick = {
                if (isListening) {
                  voiceManager.stopListening()
                } else if (!isThinking) {
                  val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                  ) == PackageManager.PERMISSION_GRANTED
                  if (hasPermission) {
                    micDeniedNotice = false
                    voiceManager.startListening { spoken ->
                      lastSpokenByUser = spoken
                      onSendVoiceTurn(spoken) { msgId, replyText ->
                        if (profile.autoSpeakVoice) {
                          voiceManager.speak(replyText, messageId = msgId)
                        }
                      }
                    }
                  } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                }
              },
              enabled = !isThinking,
              modifier = Modifier
                .size(74.dp)
                .testTag("voice_mic_button"),
            ) {
              Icon(
                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = if (isListening) "Stop recording" else "Speak to Kirat",
                modifier = Modifier.size(32.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = "Auto-speak Kirat's replies",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Switch(
            checked = profile.autoSpeakVoice,
            onCheckedChange = onToggleAutoSpeak,
            modifier = Modifier.testTag("auto_speak_switch"),
          )
        }
      }
    }
  }
}
