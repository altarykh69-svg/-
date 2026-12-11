package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class StudyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        NotificationHelper.showLocalNotification(
            context = context,
            title = "حان وقت درسك اليومي! 🌟",
            body = "حافظ على سلسلتك المتتالية وراجع كلماتك المستحقة الآن مجانًا في AI Language Learning.",
            notificationId = 2001,
        )
    }
}
