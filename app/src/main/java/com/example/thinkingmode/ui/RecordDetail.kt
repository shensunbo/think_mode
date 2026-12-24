package com.example.thinkingmode.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.R
import com.example.thinkingmode.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordDetail(
    record: ThoughtRecord,
    records: List<ThoughtRecord>,
    busy: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReview: () -> Unit,
    onSource: (String) -> Unit,
    onToggleReview: () -> Unit,
) {
    val template = Templates.get(record.templateId)
    var delete by rememberSaveable(record.id) { mutableStateOf(false) }
    val linked = remember(records, record.id) { records.filter { it.sourceId == record.id } }
    BackHandler { if (!busy) onBack() }
    Scaffold(containerColor = WarmPaper, topBar = {
        TopAppBar(title = { Text(template.title, style = MaterialTheme.typography.titleMedium) },
            navigationIcon = { IconButton(onBack, enabled = !busy) { Glyph(R.drawable.ic_back, "返回") } },
            actions = {
                TextButton(onEdit, enabled = !busy) {
                    Glyph(R.drawable.ic_note, size = 18.dp)
                    Text(" 编辑")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = WarmPaper))
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxSize(), contentPadding = PaddingValues(18.dp, 6.dp, 18.dp, 36.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectionContainer { Text(record.displayTitle(), style = MaterialTheme.typography.headlineMedium) }
                        Hint("更新于 ${dateText(record.updatedAt, true)}")
                        if (record.templateId == "review") {
                            Text(if (record.reviewCompleted) "已复盘" else "待复盘", color = Forest)
                            record.reminderAt?.let {
                                Hint((if (it <= System.currentTimeMillis()) "已到期 · " else "提醒 · ") + dateText(it, true))
                            }
                        }
                    }
                }
                if (record.sourceTitle != null) item {
                    val source = records.find { it.id == record.sourceId }
                    NoteCard {
                        Hint("来源手记")
                        if (source == null) {
                            Text(record.sourceTitle)
                            Hint("来源已删除，复盘内容已保留。")
                        } else TextButton({ onSource(source.id) }) { Text("${source.displayTitle()}  →") }
                    }
                }
                template.fields.forEachIndexed { index, field ->
                    if (record.matrix != null && index == template.fields.lastIndex) {
                        item { NoteCard { MatrixResults(record.matrix) } }
                        items(record.matrix.options) { option ->
                            NoteCard {
                                Text(option.name.ifBlank { "未命名方案" }, style = MaterialTheme.typography.titleMedium)
                                record.matrix.criteria.forEach { criterion ->
                                    val name = criterion.name.ifBlank { "未命名标准" }
                                    val score = option.scores[criterion.id].orEmpty().ifBlank { "未填" }
                                    Hint("$name · 权重 ${criterion.weight.ifBlank { "未填" }} · 评分 $score")
                                }
                            }
                        }
                    }
                    val value = record.fields[field.key].orEmpty()
                    if (value.isNotBlank()) item {
                        NoteCard {
                            if (record.templateId != "note") Text(field.title, color = Forest, style = MaterialTheme.typography.labelLarge)
                            SelectionContainer { Text(value, style = MaterialTheme.typography.bodyLarge) }
                        }
                    }
                }
                val missing = template.fields.count { record.fields[it.key].isNullOrBlank() }
                if (missing > 0) item {
                    TextButton(onEdit, enabled = !busy) { Text("还有 $missing 项未填写，继续补充") }
                }
                item {
                    if (record.templateId == "review") {
                        Button(onToggleReview, Modifier.fillMaxWidth(), enabled = !busy) {
                            Text(if (record.reviewCompleted) "重新设为待复盘" else "标记为已复盘")
                        }
                    } else {
                        FilledTonalButton(onReview, Modifier.fillMaxWidth(), enabled = !busy) {
                            Glyph(R.drawable.ic_review, size = 19.dp)
                            Text(" 关联创建复盘")
                        }
                    }
                }
                if (linked.isNotEmpty()) {
                    item { Text("关联复盘 · ${linked.size} 篇", style = MaterialTheme.typography.titleMedium) }
                    items(linked) { review -> RecordCard(review) { onSource(review.id) } }
                }
                item {
                    Hint("创建于 ${dateText(record.createdAt, true)}")
                    TextButton({ delete = true }, enabled = !busy) {
                        Text("删除这篇手记", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (delete) AlertDialog(
        onDismissRequest = { delete = false },
        title = { Text("删除这篇手记？") },
        text = { Text("删除后无法撤销。关联的复盘仍会保留，这篇手记的提醒会取消。") },
        confirmButton = {
            TextButton({ delete = false; onDelete() }, enabled = !busy) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton({ delete = false }) { Text("取消") } }
    )
}
