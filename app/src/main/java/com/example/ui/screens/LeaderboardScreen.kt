package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.FriendConnection
import com.example.data.model.LeaderboardEntry
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.GoldStreak

@Composable
fun LeaderboardScreen(
    profile: UserProfile,
    entries: List<LeaderboardEntry>,
    friends: List<FriendConnection>,
    onToggleOptIn: (Boolean) -> Unit,
    onAddFriend: (name: String, languageCode: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Daily, 1=Weekly, 2=Friends
    var showAddFriend by remember { mutableStateOf(false) }

    val sortedEntries = remember(entries, selectedTab) {
        when (selectedTab) {
            0 -> entries.sortedByDescending { it.dailyXp }
            else -> entries.sortedByDescending { it.weeklyXp.coerceAtLeast(it.xp) }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberTertiary)
                                Column {
                                    Text(LanguagesAndTasksData.leagueTitleAr(profile.league), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("تنافس ودي ومجاني 100% بين المتعلمين", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            IconButton(onClick = { showAddFriend = true }, modifier = Modifier.testTag("add_friend_button")) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = "إضافة صديق")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("إظهار اسمي وتقدمي في لوحة المتصدرين", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = profile.leaderboardOptIn,
                                onCheckedChange = onToggleOptIn,
                                modifier = Modifier.testTag("leaderboard_privacy_switch"),
                            )
                        }
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("اليومي") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الأسبوعي") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الأصدقاء (${friends.size})") })
                }
            }

            if (selectedTab == 2) {
                if (friends.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("لم تضف أصدقاء بعد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("أضف أصدقاءك لمتابعة سلسلتهم اليومية وتشجيعهم!")
                                Button(onClick = { showAddFriend = true }) { Text("إضافة صديق الآن") }
                            }
                        }
                    }
                } else {
                    itemsIndexed(friends, key = { _, f -> f.id }) { _, friend ->
                        val lang = LanguagesAndTasksData.languageByCode(friend.friendLanguage)
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    UserAvatar(photoUrl = null, displayName = friend.friendName, sizeDp = 42)
                                    Column {
                                        Text(friend.friendName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${lang.flagEmoji} ${lang.nameAr} • 🔥 ${friend.friendStreak} يوم", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text("${friend.friendXp} XP", style = MaterialTheme.typography.titleMedium, color = AmberTertiary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                if (sortedEntries.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Text(
                                "أكمل أول درس أو فعّل خيار المشاركة في الترتيب لتظهر هنا!",
                                modifier = Modifier.padding(20.dp),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                } else {
                    itemsIndexed(sortedEntries, key = { _, item -> item.userId }) { idx, entry ->
                        val isMe = entry.userId == profile.userId
                        val lang = LanguagesAndTasksData.languageByCode(entry.targetLanguageCode)
                        val scoreVal = if (selectedTab == 0) entry.dailyXp else entry.weeklyXp.coerceAtLeast(entry.xp)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (idx) {
                                            0 -> "🥇"
                                            1 -> "🥈"
                                            2 -> "🥉"
                                            else -> "#${idx + 1}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    UserAvatar(photoUrl = entry.photoUrl, displayName = entry.displayName, sizeDp = 42)
                                    Column {
                                        Text(
                                            text = entry.displayName + if (isMe) " (أنت)" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${lang.flagEmoji} ${entry.cefrLevel} • ${LanguagesAndTasksData.leagueTitleAr(entry.league)} • 🔥 ${entry.streakDays}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = GoldStreak)
                                    Text("$scoreVal XP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddFriend) {
        var friendName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFriend = false },
            title = { Text("إضافة صديق للمتابعة") },
            text = {
                OutlinedTextField(
                    value = friendName,
                    onValueChange = { friendName = it },
                    label = { Text("اسم الصديق") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (friendName.isNotBlank()) {
                        onAddFriend(friendName, profile.activeTargetLanguageCode)
                        showAddFriend = false
                    }
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddFriend = false }) { Text("إلغاء") } },
        )
    }
}
