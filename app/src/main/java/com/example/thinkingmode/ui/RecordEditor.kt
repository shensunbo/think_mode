package com.example.thinkingmode.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.model.ThoughtRecord
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.example.thinkingmode.R
import com.example.thinkingmode.model.FieldDefinition
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordEditor(
    record: ThoughtRecord,
    dirty: Boolean,
    busy: Boolean,
    onChange: (ThoughtRecord) -> Unit,
    onBack: () -> Unit,
    onSave: (ThoughtRecord) -> Unit,
) {
    val template = Templates.get(record.templateId)
    var discard by rememberSaveable { mutableStateOf(false) }
    var showExample by rememberSaveable { mutableStateOf(false) }
    val back = { if (!busy) { if (dirty) discard = true else onBack() } }
    BackHandler(onBack = back)
    Scaffold(containerColor = WarmPaper, topBar = {
        TopAppBar(
            title = { Text(template.title, style = MaterialTheme.typography.titleMedium) },
            navigationIcon = { IconButton(back, enabled = !busy) { Glyph(R.drawable.ic_back, "返回") } },
            actions = {
                TextButton({ showExample = true }, enabled = !busy) { Text("示例") }
                Button({ onSave(record) }, Modifier.padding(end = 12.dp), enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 16.dp)) { Text(if (busy) "保存中" else "保存") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = WarmPaper)
        )
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        TextField(record.title, { onChange(record.copy(title = it.take(1000))) },
                            Modifier.fillMaxWidth(), enabled = !busy, maxLines = 4, textStyle = MaterialTheme.typography.titleLarge,
                            placeholder = { Text("标题（可选）", style = MaterialTheme.typography.titleLarge) },
                            shape = RoundedCornerShape(16.dp), colors = paperFieldColors())
                        if (record.sourceTitle != null) Hint("关联手记 · ${record.sourceTitle}")
                        if (template.fields.size > 1) {
                            val done = template.fields.count { !record.fields[it.key].isNullOrBlank() }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Hint("已写 $done / ${template.fields.size} 项")
                                LinearProgressIndicator(progress = { done.toFloat() / template.fields.size },
                                    modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                template.fields.forEachIndexed { index, field ->
                    if (index == template.fields.lastIndex && record.matrix != null) {
                        matrixEditor(record.matrix) { onChange(record.copy(matrix = it)) }
                    }
                    item(key = field.key) {
                        FieldCard(index + 1, field, record.fields[field.key].orEmpty(), record.templateId == "note", busy) {
                            onChange(record.copy(fields = record.fields + (field.key to it)))
                        }
                    }
                }
                if (record.templateId == "review") item { ReviewOptions(record, onChange) }
                item { Hint("可留空，未填标题时自动使用首项内容。") }
            }
        }
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("保存这次修改？") },
        text = { Text("保存后可以随时回来继续写。") },
        confirmButton = { TextButton({ discard = false; onSave(record) }, enabled = !busy) { Text("保存") } },
        dismissButton = {
            Row {
                TextButton({ discard = false; onBack() }) { Text("放弃更改", color = MaterialTheme.colorScheme.error) }
                TextButton({ discard = false }) { Text("继续编辑") }
            }
        }
    )
    if (showExample) {
        val example = remember(record.templateId) { Templates.example(record.templateId) }
        var replace by rememberSaveable { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showExample = false },
            title = { Text(if (replace) "替换当前内容？" else example.title) },
            text = {
                if (replace) Text("示例将替换标题、正文和评分。保存前可以放弃更改。")
                else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    template.fields.forEach { field ->
                        Text(field.title, style = MaterialTheme.typography.labelLarge, color = Forest)
                        Text(example.fields.getValue(field.key), style = MaterialTheme.typography.bodyMedium)
                    }
                    example.matrix?.let { MatrixResults(it) }
                }
            },
            confirmButton = {
                TextButton({
                    if (!replace) replace = true else {
                        onChange(record.copy(title = example.title, fields = example.fields, matrix = example.matrix))
                        showExample = false
                    }
                }) { Text(if (replace) "确认替换" else "填入示例") }
            },
            dismissButton = { TextButton({ showExample = false }) { Text(if (replace) "取消" else "关闭") } }
        )
    }
}

@Composable
private fun paperFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
)

@Composable
private fun FieldCard(index: Int, field: FieldDefinition, value: String, note: Boolean, busy: Boolean, onChange: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(17.dp)) {
        Column {
            if (!note) {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 15.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(index.toString().padStart(2, '0'), style = MaterialTheme.typography.labelLarge, color = Forest)
                    Text(field.title, style = MaterialTheme.typography.titleMedium)
                }
            }
            TextField(value, { onChange(it.take(100000)) }, Modifier.fillMaxWidth(), enabled = !busy,
                placeholder = { Hint(field.hint) }, minLines = if (note) 10 else 3, maxLines = 14, colors = paperFieldColors())
        }
    }
}

@Composable private fun ReviewOptions(record: ThoughtRecord, onChange: (ThoughtRecord) -> Unit) {
    val context = LocalContext.current
    var permissionGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionGranted=it }
    var timeError by remember { mutableStateOf(false) }
    NoteCard {
        Text("复盘安排", style=MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) { Text("标记为已复盘"); Hint("完成后会从待复盘中移出，并取消提醒。") }
            Switch(record.reviewCompleted, {onChange(record.copy(reviewCompleted=it, reminderAt=if (it) null else record.reminderAt))})
        }
        if (!record.reviewCompleted) {
            Text(record.reminderAt?.let { "提醒时间：${dateText(it, true)}" } ?: "还没有设置提醒", style=MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick={
                    val calendar=Calendar.getInstance().apply { timeInMillis=record.reminderAt?.takeIf { it > System.currentTimeMillis() } ?: (System.currentTimeMillis()+86400000) }
                    DatePickerDialog(context, { _, year, month, day ->
                        TimePickerDialog(context, { _, hour, minute ->
                            calendar.set(year, month, day, hour, minute, 0); calendar.set(Calendar.MILLISECOND, 0)
                            if (calendar.timeInMillis <= System.currentTimeMillis()) timeError=true else {
                                timeError=false; onChange(record.copy(reminderAt=calendar.timeInMillis))
                                if (!permissionGranted) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
                    }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                }) {Text(if (record.reminderAt == null) "设置提醒" else "更改时间")}
                if (record.reminderAt != null) TextButton(onClick={onChange(record.copy(reminderAt=null))}) {Text("取消提醒")}
            }
            if (timeError) Text("请选择未来的时间。", color=MaterialTheme.colorScheme.error)
            Hint("提醒为本地非精确定时，可能因省电策略延迟。重启后会重新安排未来的提醒。")
            if (!permissionGranted) { Hint("通知权限尚未开启，记录仍可正常保存。需要提醒时可授权。") ; TextButton(onClick={permission.launch(Manifest.permission.POST_NOTIFICATIONS)}) {Text("允许通知提醒")} }
        }
    }
}
