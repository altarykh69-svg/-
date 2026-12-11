package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.local.AppPreferences
import com.example.data.local.OfflineProgressEntity
import com.example.data.local.ThemePreference
import com.example.data.model.ActivityLog
import com.example.data.model.AppNotification
import com.example.data.model.UserProfile
import com.example.ui.components.LanguageSelectorSheet
import com.example.ui.components.UserAvatar
import com.example.ui.theme.EmeraldSecondary

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    preferences: AppPreferences,
    activityLogs: List<ActivityLog>,
    notifications: List<AppNotification>,
    offlinePending: List<OfflineProgressEntity>,
    isAdmin: Boolean,
    onUpdateName: (String) -> Unit,
    onSelectNativeLanguage: (String) -> Unit,
    onOpenTargetLanguagePicker: () -> Unit,
    onOpenPlacementTest: () -> Unit,
    onOpenSkillTest: () -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetRtlArabic: (Boolean) -> Unit,
    onSetOfflineOnly: (Boolean) -> Unit,
    onSetSoundEffects: (Boolean) -> Unit,
    onUpdateNotifications: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onSubmitReport: (targetId: String, reason: String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val nativeLang = LanguagesAndTasksData.languageByCode(profile.nativeLanguageCode)
    val targetLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val certificates = activityLogs.filter { it.type == "certificate" }

    var showEditName by remember { mutableStateOf(false) }
    var showNativePicker by remember { mutableStateOf(false) }
    var showNotifSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reminderHour by remember(profile.reminderHour) { mutableIntStateOf(profile.reminderHour.toInt()) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onUpdateNotifications(granted, reminderHour, profile.reminderMinute.toInt())
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Identity Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
                            UserAvatar(photoUrl = profile.photoUrl, displayName = profile.displayName, sizeDp = 64)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(profile.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "اللغة الأم: ${nativeLang.flagEmoji} ${nativeLang.nameAr} • يتعلم: ${targetLang.flagEmoji} ${targetLang.nameAr}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "المستوى ${profile.cefrLevel} • ${profile.xp} XP • ${profile.streakDays} يوم سلسلة",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        IconButton(onClick = { showEditName = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل الاسم")
                        }
                    }
                }
            }

            // 2. Languages & Assessments
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("اللغات والتقييم", style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showNativePicker = true }, modifier = Modifier.weight(1f)) {
                                Text("اللغة الأم: ${nativeLang.nameAr}")
                            }
                            Button(onClick = onOpenTargetLanguagePicker, modifier = Modifier.weight(1f)) {
                                Text("تبديل اللغة المتعلمة")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenPlacementTest, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.School, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("تحديد المستوى")
                            }
                            Button(onClick = onOpenSkillTest, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("اختبار المهارات")
                            }
                        }
                    }
                }
            }

            // 3. Appearance, RTL, Offline, Notifications
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("التخصيص والوضع دون اتصال", style = MaterialTheme.typography.titleLarge)
                        Text("مظهر التطبيق:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ThemePreference.SYSTEM to "النظام",
                                ThemePreference.LIGHT to "فاتح",
                                ThemePreference.DARK to "داكن",
                            ).forEach { (pref, label) ->
                                FilterChip(
                                    selected = preferences.themePreference == pref,
                                    onClick = { onSetTheme(pref) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("واجهة عربية (اتجاه RTL)", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = preferences.uiRtlArabic, onCheckedChange = onSetRtlArabic)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("المؤثرات الصوتية", style = MaterialTheme.typography.bodyLarge)
                                Text("أصوات الإجابة الصحيحة والخاطئة والاحتفال", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = preferences.soundEffectsEnabled,
                                onCheckedChange = onSetSoundEffects,
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("وضع التعلم بدون إنترنت", style = MaterialTheme.typography.bodyLarge)
                                val unsynced = offlinePending.count { !it.syncedToCloud }
                                Text(
                                    if (unsynced > 0) "لديك $unsynced تقدم بانتظار المزامنة التلقائية" else "تتم المزامنة السحابية تلقائيًا عند توفر الإنترنت",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = preferences.offlineModeOnly, onCheckedChange = onSetOfflineOnly)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("تذكيرات الدراسة اليومية", style = MaterialTheme.typography.bodyLarge)
                                Text("موعد التذكير: %02d:%02d".format(profile.reminderHour, profile.reminderMinute), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = profile.notificationsEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@Switch
                                        }
                                    }
                                    onUpdateNotifications(wantEnable, reminderHour, profile.reminderMinute.toInt())
                                },
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(9 to "09:00 صباحًا", 14 to "02:00 ظهرًا", 19 to "07:00 مساءً", 21 to "09:00 مساءً").forEach { (hr, lbl) ->
                                FilterChip(
                                    selected = reminderHour == hr,
                                    onClick = {
                                        reminderHour = hr
                                        onUpdateNotifications(profile.notificationsEnabled, hr, 0)
                                    },
                                    label = { Text(lbl) },
                                )
                            }
                        }

                        OutlinedButton(onClick = { showNotifSheet = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Notifications, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("مركز الإشعارات (${notifications.count { !it.read }} غير مقروء)")
                        }
                    }
                }
            }

            // 4. In-App Certificates & Recent Activity
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الشهادات والسجل التعليمي", style = MaterialTheme.typography.titleLarge)
                        if (certificates.isEmpty()) {
                            Text("أنهِ اختبار وحدة أو اختبار المهارات الأربعة للحصول على شهادة إتمام داخل التطبيق (غير معتمدة أكاديميًا).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            certificates.take(5).forEach { cert ->
                                Surface(color = EmeraldSecondary.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                        Text("🎓 ${cert.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(cert.detail, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Support, Admin & Sign Out
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { showReportDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Flag, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("الإبلاغ عن خطأ أو اقتراح تحسين")
                    }

                    if (isAdmin) {
                        Button(
                            onClick = onOpenAdminDashboard,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_admin_dashboard_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("لوحة تحكم الإدارة")
                        }
                    }

                    Button(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("تسجيل الخروج")
                    }
                }
            }
        }
    }

    if (showEditName) {
        var nameInput by remember { mutableStateOf(profile.displayName) }
        AlertDialog(
            onDismissRequest = { showEditName = false },
            title = { Text("تعديل الاسم الشخصي") },
            text = { OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = { onUpdateName(nameInput); showEditName = false }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showEditName = false }) { Text("إلغاء") } },
        )
    }

    if (showNativePicker) {
        LanguageSelectorSheet(
            title = "اختر لغتك الأم",
            selectedCode = profile.nativeLanguageCode,
            enrolledCodes = listOf(profile.nativeLanguageCode),
            onSelect = { onSelectNativeLanguage(it.code) },
            onDismiss = { showNativePicker = false },
        )
    }

    if (showNotifSheet) {
        ModalBottomSheet(onDismissRequest = { showNotifSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الإشعارات", style = MaterialTheme.typography.headlineSmall)
                if (notifications.isEmpty()) {
                    Text("لا توجد إشعارات جديدة حاليًا.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(notifications, key = { it.id }) { n ->
                            Card(
                                onClick = { onMarkNotificationRead(n.id) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (n.read) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(n.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("الإبلاغ عن خطأ أو اقتراح") },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("اكتب التفاصيل هنا") }) },
            confirmButton = {
                Button(onClick = { onSubmitReport("app_feedback", reason); showReportDialog = false }) { Text("إرسال") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("إلغاء") } },
        )
    }
}
