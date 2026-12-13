package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LanguageStyle
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.data.UserCompanionProfile

private val NICKNAME_OPTIONS = listOf("Kirat", "Jaan", "Baby", "Shona", "Meri Jaan")
private val MOOD_OPTIONS = listOf("Happy", "Romantic", "Tired", "Stressed", "Excited")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoriesCareScreen(
  profile: UserCompanionProfile,
  memoriesState: DataState<List<MemoryItem>>,
  onIncrementWater: () -> Unit,
  onDecrementWater: () -> Unit,
  onToggleMeal: (String) -> Unit,
  onSelectMood: (String) -> Unit,
  onTalkAboutMood: (String) -> Unit,
  onUpdatePreferences: (String, LanguageStyle, Boolean) -> Unit,
  onAddMemory: (String, String, MemoryCategory) -> Unit,
  onUpdateMemory: (String, String, String, MemoryCategory) -> Unit,
  onDeleteMemory: (String) -> Unit,
  onClearChat: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showMemoryDialog by remember { mutableStateOf(false) }
  var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
  var showClearChatConfirm by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxSize(),
    ) {
      // Hero Evening Care Card
      item(key = "hero_banner") {
        Card(
          shape = MaterialTheme.shapes.extraLarge,
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            Image(
              painter = painterResource(id = R.drawable.img_hero_evening),
              contentDescription = "Evening chai terrace",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      Color.Black.copy(alpha = 0.15f),
                      Color.Black.copy(alpha = 0.72f),
                    ),
                  ),
                ),
            )
            Column(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp),
            ) {
              Text(
                text = "Khayal rakhna, ${profile.nickname} ❤️",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
              )
              Text(
                text = "Kirat checks in on your hydration, meals, and cherished memories.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
              )
            }
          }
        }
      }

      // Daily Care Check-In Card
      item(key = "daily_care") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = stringResource(R.string.care_daily_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )

            // Water Hydration Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  imageVector = Icons.Rounded.WaterDrop,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Paani piya? (${profile.waterGlasses} / 8 glasses)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Stay hydrated, Jaan!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(
                  onClick = onDecrementWater,
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("water_minus_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease water glasses",
                  )
                }
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                  IconButton(
                    onClick = onIncrementWater,
                    modifier = Modifier
                      .size(48.dp)
                      .testTag("water_plus_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Add,
                      contentDescription = "Add a glass of water",
                    )
                  }
                }
              }

              LinearProgressIndicator(
                progress = { (profile.waterGlasses / 8f).coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(CircleShape),
              )
            }

            // Meal Check-In
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Restaurant,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Khana khaya? (Meals today)",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                MealChip(
                  label = "Breakfast",
                  selected = profile.ateBreakfast,
                  onClick = { onToggleMeal("breakfast") },
                  tag = "meal_breakfast_chip",
                )
                MealChip(
                  label = "Lunch",
                  selected = profile.ateLunch,
                  onClick = { onToggleMeal("lunch") },
                  tag = "meal_lunch_chip",
                )
                MealChip(
                  label = "Dinner",
                  selected = profile.ateDinner,
                  onClick = { onToggleMeal("dinner") },
                  tag = "meal_dinner_chip",
                )
              }
            }

            // Mood Check-In
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Favorite,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Dil ka haal (Current Mood)",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                MOOD_OPTIONS.forEach { mood ->
                  FilterChip(
                    selected = profile.currentMood == mood,
                    onClick = { onSelectMood(mood) },
                    label = { Text(mood) },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  )
                }
              }

              TextButton(
                onClick = { onTalkAboutMood(profile.currentMood) },
                modifier = Modifier.testTag("talk_about_mood_button"),
              ) {
                Text("Tell Kirat I'm feeling ${profile.currentMood} →")
              }
            }
          }
        }
      }

      // Memory Vault Header
      item(key = "memory_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = stringResource(R.string.care_memories_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Details Kirat remembers about you",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Button(
            onClick = {
              editingMemory = null
              showMemoryDialog = true
            },
            shape = CircleShape,
            modifier = Modifier.testTag("add_memory_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add")
          }
        }
      }

      when (memoriesState) {
        is DataState.Loading -> {
          item(key = "memory_loading") {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }
        }
        is DataState.Error -> {
          item(key = "memory_error") {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = memoriesState.message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }
        is DataState.Success -> {
          val memories = memoriesState.data
          if (memories.isEmpty()) {
            item(key = "memory_empty") {
              Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(20.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_memory_empty),
                    contentDescription = "Empty memory keepsake journal",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(140.dp)
                      .clip(MaterialTheme.shapes.medium),
                  )
                  Spacer(modifier = Modifier.height(12.dp))
                  Text(
                    text = "No memories saved yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = "Share your favorite food, wins, or special moments in chat—Kirat can remember them automatically, or you can add one here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(
              items = memories,
              key = { it.id.ifBlank { it.title } },
            ) { memory ->
              MemoryCard(
                memory = memory,
                onEdit = {
                  editingMemory = memory
                  showMemoryDialog = true
                },
                onDelete = { onDeleteMemory(memory.id) },
              )
            }
          }
        }
      }

      // Companion Preferences
      item(key = "preferences") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = stringResource(R.string.care_settings_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "What should Kirat call you?",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                NICKNAME_OPTIONS.forEach { nick ->
                  FilterChip(
                    selected = profile.nickname == nick,
                    onClick = {
                      onUpdatePreferences(
                        nick,
                        LanguageStyle.fromRaw(profile.languageStyle),
                        profile.autoSpeakVoice,
                      )
                    },
                    label = { Text(nick) },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Conversation Language Blend",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                LanguageStyle.entries.forEach { style ->
                  FilterChip(
                    selected = profile.languageStyle == style.rawValue,
                    onClick = {
                      onUpdatePreferences(profile.nickname, style, profile.autoSpeakVoice)
                    },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                  )
                }
              }
            }
          }
        }
      }

      // Transparency & Account Actions
      item(key = "transparency_and_account") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.care_transparency_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = stringResource(R.string.care_transparency_body),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { showClearChatConfirm = true },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("clear_chat_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteSweep,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear chat", maxLines = 1)
              }

              Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("sign_out_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Logout,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_sign_out), maxLines = 1)
              }
            }
          }
        }
      }
    }
  }

  if (showMemoryDialog) {
    MemoryEditorDialog(
      existing = editingMemory,
      onDismiss = { showMemoryDialog = false },
      onSave = { title, detail, category ->
        val current = editingMemory
        if (current == null) {
          onAddMemory(title, detail, category)
        } else {
          onUpdateMemory(current.id, title, detail, category)
        }
        showMemoryDialog = false
      },
    )
  }

  if (showClearChatConfirm) {
    AlertDialog(
      onDismissRequest = { showClearChatConfirm = false },
      title = { Text("Start a fresh chat?") },
      text = { Text("This clears previous chat messages while keeping all your saved memories intact.") },
      confirmButton = {
        TextButton(
          onClick = {
            showClearChatConfirm = false
            onClearChat()
          },
        ) {
          Text("Clear chat")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearChatConfirm = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun MealChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    leadingIcon = if (selected) {
      {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      }
    } else {
      null
    },
    label = { Text(label) },
    colors = FilterChipDefaults.filterChipColors(
      selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
      selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ),
    modifier = Modifier.testTag(tag),
  )
}

@Composable
private fun MemoryCard(
  memory: MemoryItem,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val category = MemoryCategory.fromRaw(memory.category)
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("memory_card_${memory.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
          Text(
            text = category.label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (memory.source == "auto") {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Auto-remembered",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(
          onClick = onEdit,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Edit memory",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete memory",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = memory.title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = memory.detail,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
  existing: MemoryItem?,
  onDismiss: () -> Unit,
  onSave: (String, String, MemoryCategory) -> Unit,
) {
  var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
  var detail by remember(existing) { mutableStateOf(existing?.detail.orEmpty()) }
  var category by remember(existing) {
    mutableStateOf(MemoryCategory.fromRaw(existing?.category))
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (existing == null) "Save a Memory for Kirat" else "Edit Memory",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= 100) title = it },
          label = { Text("Title (e.g. Favorite food)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_title_input"),
        )
        OutlinedTextField(
          value = detail,
          onValueChange = { if (it.length <= 400) detail = it },
          label = { Text("Details") },
          maxLines = 4,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_detail_input"),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          MemoryCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat.label) },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(title.trim(), detail.trim(), category) },
        enabled = title.isNotBlank() && detail.isNotBlank(),
        modifier = Modifier.testTag("save_memory_confirm_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
