package com.example.thinkingmode.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun RecordDetail(record: ThoughtRecord, records: List<ThoughtRecord>, busy: Boolean, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onReview: () -> Unit, onSource: (String) -> Unit, onToggleReview: () -> Unit) {
    val template=Templates.get(record.templateId)
    var delete by rememberSaveable(record.id) {mutableStateOf(false)}
    BackHandler(onBack=onBack)
    Scaffold(containerColor=WarmPaper, topBar={TopAppBar(title={Text(template.title, style=MaterialTheme.typography.titleMedium)}, navigationIcon={TextButton(onClick=onBack) {Text("返回")}}, actions={TextButton(onClick=onEdit, enabled=!busy) {Text("继续编辑")}}, colors=TopAppBarDefaults.topAppBarColors(containerColor=WarmPaper))}) {padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(18.dp)) {
            item {Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {Text(record.title, style=MaterialTheme.typography.headlineMedium); Hint("创建于 ${dateText(record.createdAt, true)}\n更新于 ${dateText(record.updatedAt, true)}"); Text(if(record.templateId == "review") {if(record.reviewCompleted) "✓ 已复盘" else "◷ 待复盘"} else "草稿 · 随时可以继续补充", color=Forest)}}
            if(record.sourceTitle != null) item {NoteCard {Text("这篇复盘的来源", style=MaterialTheme.typography.titleMedium); Text(record.sourceTitle); if(record.sourceId != null && records.any {it.id == record.sourceId}) TextButton(onClick={onSource(record.sourceId)}) {Text("回看来源手记 →")} else Hint("来源手记已删除，复盘内容仍然保留。")}}
            template.fields.forEachIndexed {index, field ->
                if (record.matrix != null && index == template.fields.lastIndex) item {NoteCard {MatrixResults(record.matrix); HorizontalDivider(); record.matrix.criteria.forEach {criterion -> Hint("${criterion.name.ifBlank { "未命名标准" }} · 权重 ${criterion.weight.ifBlank { "未填" }}")}; record.matrix.options.forEachIndexed {optionIndex, option -> Text(option.name.ifBlank {"方案 ${optionIndex+1}"}, style=MaterialTheme.typography.titleMedium); record.matrix.criteria.forEach {criterion -> Hint("${criterion.name.ifBlank {"未命名标准"}}：${option.scores[criterion.id]?.ifBlank {"未填"} ?: "未填"}")}}}}
                item {NoteCard {Text(field.title, style=MaterialTheme.typography.titleMedium); val value=record.fields[field.key].orEmpty(); if(value.isBlank()) Hint("还没有填写，可以继续编辑补充。") else Text(value, style=MaterialTheme.typography.bodyLarge)}}
            }
            if(record.templateId == "review") item {NoteCard {Text("复盘状态", style=MaterialTheme.typography.titleMedium); Text(if(record.reviewCompleted) "这次经历已经完成复盘。" else "写下结果和收获后，可以手动标记完成。"); record.reminderAt?.let {Hint("${if(it <= System.currentTimeMillis()) "提醒时间已过" else "提醒时间"}：${dateText(it, true)}")}; Button(onClick=onToggleReview,enabled=!busy) {Text(if(record.reviewCompleted) "重新设为待复盘" else "标记为已复盘")}}}
            if(record.templateId != "review") item {NoteCard {Text("决定之后，也值得回看", style=MaterialTheme.typography.titleLarge); Hint("把当时的期望和之后的实际结果放在一起，为下一次积累经验。"); Button(onClick=onReview,enabled=!busy) {Text("关联创建复盘")}}}
            val linked=records.filter {it.sourceId == record.id}
            if(linked.isNotEmpty()) item {NoteCard {Text("关联复盘 · ${linked.size} 篇", style=MaterialTheme.typography.titleMedium); linked.forEach {review -> TextButton(onClick={onSource(review.id)}) {Text("${review.title}  →")}}}}
            item {TextButton(onClick={delete=true},enabled=!busy) {Text("删除这篇手记", color=MaterialTheme.colorScheme.error)}}
        }
    }
    if(delete) AlertDialog(onDismissRequest={delete=false},title={Text("删除这篇手记？")},text={Text("删除后无法撤销。关联的复盘仍会保留，提醒会取消。")}, confirmButton={TextButton(onClick={delete=false;onDelete()},enabled=!busy) {Text("确认删除",color=MaterialTheme.colorScheme.error)}}, dismissButton={TextButton(onClick={delete=false}) {Text("取消")}})
}
