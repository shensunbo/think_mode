package com.example.thinkingmode.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.model.Templates
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun dateText(time: Long, detailed: Boolean = false): String = SimpleDateFormat(if (detailed) "yyyy年M月d日 HH:mm" else "M月d日 HH:mm", Locale.CHINA).format(Date(time))
@Composable fun NoteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier.fillMaxWidth(), shape=RoundedCornerShape(22.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp), content=content) }
}
@Composable fun Hint(text: String, modifier: Modifier = Modifier) { Text(text, modifier, style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable fun EmptyState(title: String, description: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical=36.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("留一页，给此刻的自己。", color=Forest, style=MaterialTheme.typography.labelLarge)
        Text(title, style=MaterialTheme.typography.titleLarge)
        Hint(description)
        if (action != null) Button(onClick=onAction) { Text(action) }
    }
}
@Composable fun RecordCard(record: ThoughtRecord, onClick: () -> Unit) {
    Card(onClick=onClick, modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(20.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
                Text(Templates.get(record.templateId).title, color=Forest, style=MaterialTheme.typography.labelLarge)
                Text(if (record.templateId == "review") { if (record.reviewCompleted) "已复盘" else "待复盘" } else "草稿", color=MaterialTheme.colorScheme.secondary, style=MaterialTheme.typography.labelMedium)
            }
            Text(record.title.ifBlank { "未命名手记" }, style=MaterialTheme.typography.titleMedium)
            val preview = record.fields.values.firstOrNull { it.isNotBlank() }
            if (preview != null) Text(preview, maxLines=2, style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant)
            Hint("更新于 ${dateText(record.updatedAt)}${if (record.reminderAt != null && !record.reviewCompleted) "  ·  有提醒" else ""}")
        }
    }
}
