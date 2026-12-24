package com.example.thinkingmode.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.R
import com.example.thinkingmode.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun dateText(time: Long, detailed: Boolean = false): String =
    SimpleDateFormat(if (detailed) "yyyy年M月d日 HH:mm" else "M月d日 HH:mm", Locale.CHINA).format(Date(time))

@Composable
fun Glyph(@DrawableRes res: Int, description: String? = null, size: Dp = 22.dp, tint: Color = LocalContentColor.current) {
    Icon(painterResource(res), description, Modifier.size(size), tint)
}

@Composable
fun ModelIcon(id: String, size: Dp = 40.dp) {
    val (icon, color) = when (id) {
        "pros_cons" -> R.drawable.ic_pros_cons to Color(0xFF14735B)
        "matrix" -> R.drawable.ic_matrix to Color(0xFF3468A1)
        "nvc" -> R.drawable.ic_nvc to Color(0xFFAD563A)
        "first_principles" -> R.drawable.ic_first_principles to Color(0xFF7457A0)
        "horizons" -> R.drawable.ic_horizons to Color(0xFF955D12)
        "why" -> R.drawable.ic_why to Color(0xFF126C81)
        "premortem" -> R.drawable.ic_premortem to Color(0xFFA54961)
        "review" -> R.drawable.ic_review to Color(0xFF507133)
        else -> R.drawable.ic_note to Pine
    }
    Box(Modifier.size(size).background(Color.White, RoundedCornerShape(size * .32f))
        .background(color.copy(alpha = .12f), RoundedCornerShape(size * .32f)), contentAlignment = Alignment.Center) {
        Glyph(icon, size = size * .59f, tint = color)
    }
}

@Composable
fun NoteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Choices(labels: List<String>, selection: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        labels.forEach { name ->
            val active = name == selection
            Box(Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(CircleShape)
                .selectable(active, role = Role.RadioButton) { onSelect(name) }, contentAlignment = Alignment.Center) {
                Text(name, Modifier.background(if (active) Forest else MaterialTheme.colorScheme.surfaceContainerHighest,
                    CircleShape).padding(horizontal = 11.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EmptyState(title: String, description: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Glyph(R.drawable.ic_crane, size = 100.dp, tint = Forest)
        Text(title, style = MaterialTheme.typography.titleLarge)
        Hint(description)
        Button(onClick = onAction) { Text(action) }
    }
}

@Composable
fun RecordCard(record: ThoughtRecord, onClick: () -> Unit) {
    Surface(onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ModelIcon(record.templateId, 30.dp)
                Text(Templates.get(record.templateId).title, Modifier.weight(1f), color = Forest,
                    style = MaterialTheme.typography.labelLarge)
                Text(dateText(record.updatedAt), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(record.displayTitle(), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            record.preview()?.let {
                Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (record.templateId == "review") {
                val time = record.reminderAt
                val status = when {
                    record.reviewCompleted -> "已复盘"
                    time == null -> "待复盘"
                    time <= System.currentTimeMillis() -> "已到期 · ${dateText(time)}"
                    else -> "待复盘 · ${dateText(time)} 提醒"
                }
                Text(status, color = if (record.reviewCompleted) Forest else MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
