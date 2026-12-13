package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChatMessage
import com.example.data.MessageSender
import com.example.voice.KiratVoiceManager
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private val QUICK_STARTERS = listOf(
  "Hello Baby ❤️",
  "Good morning ☀️",
  "Aaj ka din kaisa tha?",
  "I feel low 🥺",
  "Khana khaya?",
  "I have good news! 🎉",
)

@Composable
fun ChatScreen(
  messagesState: DataState<List<ChatMessage>>,
  replyState: ReplyState,
  statusBanner: String?,
  voiceManager: KiratVoiceManager,
  onSendMessage: (String) -> Unit,
  onOpenVoiceMode: () -> Unit,
  onDismissError: () -> Unit,
  onDismissBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var inputText by rememberSaveable { mutableStateOf("") }
  var showInfoDialog by remember { mutableStateOf(false) }
  var micDeniedNotice by remember { mutableStateOf(false) }

  val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
  val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
  val speakingMessageId by voiceManager.speakingMessageId.collectAsStateWithLifecycle()
  val partialTranscript by voiceManager.partialTranscript.collectAsStateWithLifecycle()
  val voiceError by voiceManager.voiceError.collectAsStateWithLifecycle()

  val listState = rememberLazyListState()

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      micDeniedNotice = false
      voiceManager.startListening { spoken ->
        inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
      }
    } else {
      micDeniedNotice = true
    }
  }

  val messages = (messagesState as? DataState.Success)?.data.orEmpty()
  val isBusy = replyState is ReplyState.Thinking || replyState is ReplyState.Streaming

  LaunchedEffect(messages.size, replyState) {
    val totalCount = messages.size + if (isBusy) 1 else 0
    if (totalCount > 0) {
      listState.animateScrollToItem(totalCount - 1)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .imePadding(),
  ) {
    // Top Companion Header
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 2.dp,
      shadowElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(contentAlignment = Alignment.BottomEnd) {
          Image(
            painter = painterResource(id = R.drawable.img_kirat_avatar),
            contentDescription = "Kirat portrait",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
          )
          Box(
            modifier = Modifier
              .size(13.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary)
              .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Rounded.Favorite,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
          }
          Text(
            text = if (isBusy) {
              stringResource(R.string.chat_status_typing)
            } else {
              stringResource(R.string.chat_status_online)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isBusy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        IconButton(
          onClick = onOpenVoiceMode,
          modifier = Modifier
            .size(48.dp)
            .testTag("chat_voice_mode_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = "Open Voice Date with Kirat",
            tint = MaterialTheme.colorScheme.primary,
          )
        }

        IconButton(
          onClick = { showInfoDialog = true },
          modifier = Modifier
            .size(48.dp)
            .testTag("chat_transparency_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = "About Kirat AI",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Memory / Status Toast Banner
    AnimatedVisibility(visible = statusBanner != null) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.medium,
      ) {
        Row(
          modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = statusBanner.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onDismissBanner,
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Dismiss notification",
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }

    // Messages Area
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when (messagesState) {
        is DataState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
        is DataState.Error -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
              Text(
                text = messagesState.message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }
        is DataState.Success -> {
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(
              items = messages,
              key = { it.id.ifBlank { "${it.sender}_${it.text.hashCode()}" } },
            ) { msg ->
              val isKirat = MessageSender.fromRaw(msg.sender) == MessageSender.KIRAT
              val isThisSpeaking = isSpeaking && speakingMessageId == msg.id
              MessageBubble(
                message = msg,
                isKirat = isKirat,
                isSpeaking = isThisSpeaking,
                onToggleSpeak = {
                  if (isThisSpeaking) {
                    voiceManager.stopSpeaking()
                  } else {
                    voiceManager.speak(msg.text, messageId = msg.id)
                  }
                },
              )
            }

            if (replyState is ReplyState.Thinking || replyState is ReplyState.Streaming) {
              item(key = "streaming_kirat_reply") {
                val streamingText = (replyState as? ReplyState.Streaming)?.partialText.orEmpty()
                StreamingKiratBubble(text = streamingText)
              }
            }
          }
        }
      }
    }

    // Errors (AI or Mic)
    val activeError = (replyState as? ReplyState.Error)?.message ?: voiceError ?: if (micDeniedNotice) {
      "Microphone permission was denied. You can enable it in settings or keep typing to Kirat."
    } else {
      null
    }

    AnimatedVisibility(visible = activeError != null) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .testTag("chat_error_banner"),
      ) {
        Row(
          modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = activeError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = {
              onDismissError()
              voiceManager.clearVoiceError()
              micDeniedNotice = false
            },
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Dismiss error",
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }

    // Quick Romantic / Daily Care Starters
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      items(QUICK_STARTERS) { starter ->
        AssistChip(
          onClick = { if (!isBusy) onSendMessage(starter) },
          label = {
            Text(
              text = starter,
              style = MaterialTheme.typography.labelMedium,
            )
          },
          colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            labelColor = MaterialTheme.colorScheme.onSurface,
          ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          shape = CircleShape,
        )
      }
    }

    // Message Composer
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = {
            if (isListening) {
              voiceManager.stopListening()
            } else {
              val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
              ) == PackageManager.PERMISSION_GRANTED
              if (hasMic) {
                micDeniedNotice = false
                voiceManager.startListening { spoken ->
                  inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                }
              } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            }
          },
          modifier = Modifier
            .size(48.dp)
            .testTag("chat_mic_button"),
        ) {
          Icon(
            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = if (isListening) "Stop listening" else "Dictate message",
            tint = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        OutlinedTextField(
          value = if (isListening && partialTranscript.isNotBlank()) partialTranscript else inputText,
          onValueChange = { inputText = it },
          placeholder = {
            Text(
              text = if (isListening) {
                stringResource(R.string.voice_listening)
              } else {
                stringResource(R.string.chat_input_placeholder)
              },
              style = MaterialTheme.typography.bodyMedium,
            )
          },
          singleLine = false,
          maxLines = 4,
          shape = RoundedCornerShape(24.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
          ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(
            onSend = {
              val text = inputText.trim()
              if (text.isNotEmpty() && !isBusy) {
                inputText = ""
                onSendMessage(text)
              }
            },
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("chat_input"),
        )

        Spacer(modifier = Modifier.width(6.dp))

        val canSend = inputText.isNotBlank() && !isBusy
        Surface(
          shape = CircleShape,
          color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          contentColor = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
          IconButton(
            onClick = {
              val text = inputText.trim()
              if (text.isNotEmpty() && !isBusy) {
                inputText = ""
                onSendMessage(text)
              }
            },
            enabled = canSend,
            modifier = Modifier
              .size(48.dp)
              .testTag("send_message_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Send message",
            )
          }
        }
      }
    }
  }

  if (showInfoDialog) {
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      title = {
        Text(
          text = stringResource(R.string.care_transparency_title),
          style = MaterialTheme.typography.headlineSmall,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.care_transparency_body),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(onClick = { showInfoDialog = false }) {
          Text("Got it")
        }
      },
    )
  }
}

@Composable
private fun MessageBubble(
  message: ChatMessage,
  isKirat: Boolean,
  isSpeaking: Boolean,
  onToggleSpeak: () -> Unit,
) {
  val timeText = remember(message.createdAt) {
    val ts = message.createdAt ?: Timestamp.now()
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(ts.toDate())
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isKirat) Arrangement.Start else Arrangement.End,
    verticalAlignment = Alignment.Bottom,
  ) {
    if (isKirat) {
      Image(
        painter = painterResource(id = R.drawable.img_kirat_avatar),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape),
      )
      Spacer(modifier = Modifier.width(8.dp))
    }

    Surface(
      shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isKirat) 6.dp else 20.dp,
        bottomEnd = if (isKirat) 20.dp else 6.dp,
      ),
      color = if (isKirat) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
      contentColor = if (isKirat) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
      border = if (isKirat) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)) else null,
      tonalElevation = if (isKirat) 2.dp else 0.dp,
      modifier = Modifier.widthIn(max = 310.dp),
    ) {
      Column(modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 6.dp)) {
        Text(
          text = message.text,
          style = MaterialTheme.typography.bodyLarge,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isKirat) {
              MaterialTheme.colorScheme.onSurfaceVariant
            } else {
              MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
            },
          )

          if (isKirat) {
            IconButton(
              onClick = onToggleSpeak,
              modifier = Modifier
                .size(36.dp)
                .testTag("speak_message_${message.id}"),
            ) {
              Icon(
                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (isSpeaking) "Stop speaking" else "Hear Kirat speak this message",
                tint = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StreamingKiratBubble(text: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Start,
    verticalAlignment = Alignment.Bottom,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_kirat_avatar),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .size(30.dp)
        .clip(CircleShape),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Surface(
      shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      tonalElevation = 2.dp,
      modifier = Modifier.widthIn(max = 310.dp),
    ) {
      if (text.isBlank()) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "Kirat is thinking...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        Text(
          text = text,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }
  }
}
