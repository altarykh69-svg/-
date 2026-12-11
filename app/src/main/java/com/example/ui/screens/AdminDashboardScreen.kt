package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.AdminCustomContent
import com.example.data.model.CefrLevel
import com.example.data.model.ContentReport
import com.example.ui.theme.EmeraldSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    customContent: List<AdminCustomContent>,
    reports: List<ContentReport>,
    leaderboardCount: Int,
    onPublishContent: (type: String, langCode: String, title: String, body: String, translation: String, level: String) -> Unit,
    onResolveReport: (String) -> Unit,
    onSendNotification: (title: String, body: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("لوحة تحكم الإدارة") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } },
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            if (!isAdmin) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("صلاحية غير متوفرة", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error)
                    Text("لوحة الإدارة مقصورة على حساب المسؤول المُتحقق منه فقط.")
                }
                return@Box
            }

            var contentType by remember { mutableStateOf("lesson") }
            var langCode by remember { mutableStateOf("en") }
            var level by remember { mutableStateOf("A1") }
            var title by remember { mutableStateOf("") }
            var body by remember { mutableStateOf("") }
            var translation by remember { mutableStateOf("") }
            var notifTitle by remember { mutableStateOf("") }
            var notifBody by remember { mutableStateOf("") }

            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceAround) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$leaderboardCount", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("متعلمون نشطون", style = MaterialTheme.typography.labelMedium)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${customContent.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("محتوى منشور", style = MaterialTheme.typography.labelMedium)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${reports.count { it.status == "open" }}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("بلاغات مفتوحة", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                item {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("إضافة ونشر محتوى تعليمي جديد", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("lesson" to "درس", "vocab" to "مفردة", "story" to "قصة", "question" to "سؤال").forEach { (k, lbl) ->
                                    FilterChip(selected = contentType == k, onClick = { contentType = k }, label = { Text(lbl) })
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LanguagesAndTasksData.supportedLanguages.take(6).forEach { l ->
                                    FilterChip(selected = langCode == l.code, onClick = { langCode = l.code }, label = { Text("${l.flagEmoji} ${l.code}") })
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CefrLevel.entries.forEach { lvl ->
                                    FilterChip(selected = level == lvl.code, onClick = { level = lvl.code }, label = { Text(lvl.code) })
                                }
                            }
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("النص باللغة المستهدفة") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = translation, onValueChange = { translation = it }, label = { Text("الشرح / الترجمة") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    if (title.isNotBlank() && body.isNotBlank()) {
                                        onPublishContent(contentType, langCode, title, body, translation, level)
                                        title = ""
                                        body = ""
                                        translation = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.Publish, contentDescription = null)
                                Text(" نشر المحتوى الآن")
                            }
                        }
                    }
                }

                item {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("إرسال إشعار تعليمي", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = notifTitle, onValueChange = { notifTitle = it }, label = { Text("عنوان الإشعار") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = notifBody, onValueChange = { notifBody = it }, label = { Text("نص الإشعار") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    if (notifTitle.isNotBlank() && notifBody.isNotBlank()) {
                                        onSendNotification(notifTitle, notifBody)
                                        notifTitle = ""
                                        notifBody = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                Text(" إرسال الإشعار")
                            }
                        }
                    }
                }

                item { Text("مراجعة البلاغات (${reports.size})", style = MaterialTheme.typography.titleLarge) }
                items(reports, key = { it.id }) { rep ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rep.targetId, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(rep.reason, style = MaterialTheme.typography.bodyMedium)
                                Text("الحالة: ${rep.status}", style = MaterialTheme.typography.labelSmall)
                            }
                            if (rep.status != "resolved") {
                                OutlinedButton(onClick = { onResolveReport(rep.id) }) { Text("إغلاق") }
                            } else {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "مُعالج", tint = EmeraldSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
