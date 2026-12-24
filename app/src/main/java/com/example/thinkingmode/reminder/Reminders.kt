package com.example.thinkingmode.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.thinkingmode.MainActivity
import com.example.thinkingmode.R
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.storage.RecordStore

object Reminders {
    private const val CHANNEL = "review_reminders"
    fun channel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "复盘提醒", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "提醒回看期望与实际结果" })
    }
    private fun pending(context: Context, record: ThoughtRecord) = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java).setData(Uri.parse("thinkingmode://reminder/${record.id}")).putExtra("record_id", record.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun cancel(context: Context, record: ThoughtRecord) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, record))
        context.getSystemService(NotificationManager::class.java).cancel(record.id, 1)
    }
    fun schedule(context: Context, record: ThoughtRecord) {
        if (record.templateId != "review" || record.reviewCompleted) return
        val at = record.reminderAt ?: return
        if (at <= System.currentTimeMillis()) return
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, record))
    }
    fun replace(context: Context, previous: List<ThoughtRecord>, next: List<ThoughtRecord>, force: Boolean = false) {
        val oldById = previous.associateBy { it.id }
        val nextById = next.associateBy { it.id }
        fun changed(old: ThoughtRecord?, current: ThoughtRecord?): Boolean = force || old == null || current == null || old.title != current.title || old.reminderAt != current.reminderAt || old.reviewCompleted != current.reviewCompleted || old.templateId != current.templateId
        previous.filter { it.reminderAt != null && changed(it, nextById[it.id]) }.forEach { cancel(context, it) }
        next.filter { it.reminderAt != null && changed(oldById[it.id], it) }.forEach { schedule(context, it) }
    }
    fun notify(context: Context, record: ThoughtRecord) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        channel(context)
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).setData(Uri.parse("thinkingmode://record/${record.id}")).putExtra("record_id", record.id).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(NotificationManager::class.java).notify(record.id, 1, NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notebook).setContentTitle("留一点时间，回看这次经历").setContentText(record.title.ifBlank { "未命名复盘" }).setContentIntent(open).setAutoCancel(true).build())
    }
}
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("record_id") ?: return
        runCatching { RecordStore(context).load().find { it.id == id } }.getOrNull()?.takeIf { it.templateId == "review" && !it.reviewCompleted && it.reminderAt != null && it.reminderAt <= System.currentTimeMillis() }?.let { Reminders.notify(context, it) }
    }
}
class RestoreRemindersReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) return
        runCatching { RecordStore(context).load().forEach { Reminders.schedule(context, it) } }
    }
}
