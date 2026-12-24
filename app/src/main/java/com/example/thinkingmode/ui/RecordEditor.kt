package com.example.thinkingmode.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import com.example.thinkingmode.storage.RecordStore
import kotlinx.serialization.encodeToString
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun RecordEditor(initial: ThoughtRecord, busy: Boolean, onBack: () -> Unit, onSave: (ThoughtRecord) -> Unit) {
    var encoded by rememberSaveable(initial.id) { mutableStateOf(RecordStore.json.encodeToString(initial)) }
    val record = remember(encoded) { RecordStore.json.decodeFromString<ThoughtRecord>(encoded) }
    fun change(next: ThoughtRecord) { encoded = RecordStore.json.encodeToString(next) }
    val template = Templates.get(record.templateId)
    var discard by rememberSaveable { mutableStateOf(false) }
    var showExample by rememberSaveable { mutableStateOf(false) }
    val dirty = encoded != RecordStore.json.encodeToString(initial)
    val back = { if (dirty) discard = true else onBack() }
    BackHandler(enabled=!busy, onBack=back)
    Scaffold(containerColor=WarmPaper, topBar={ TopAppBar(title={Text("${template.title} · 草稿", style=MaterialTheme.typography.titleMedium)}, navigationIcon={ TextButton(onClick=back, enabled=!busy) { Text("返回") } }, colors=TopAppBarDefaults.topAppBarColors(containerColor=WarmPaper)) }, bottomBar={
        Surface(color=WarmPaper) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal=20.dp, vertical=12.dp), horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Button(onClick={onSave(record)}, enabled=!busy, modifier=Modifier.fillMaxWidth().heightIn(min=50.dp)) { Text(if (busy) "正在保存…" else "保存草稿") }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=28.dp), verticalArrangement=Arrangement.spacedBy(18.dp)) {
            Hint("不必一次想清楚。留空的部分，可以之后再继续。")
            NoteCard {
                OutlinedTextField(record.title, { change(record.copy(title=it.take(1000))) }, label={Text("给这页手记起个标题")}, placeholder={Text("例如：我想做出的一个选择")}, modifier=Modifier.fillMaxWidth())
                TextButton(onClick={showExample=true}, enabled=!busy) { Text("填入示例，体验这个模板") }
                if (record.sourceTitle != null) Hint("关联来源：${record.sourceTitle}")
            }
            val firstFields = if (record.matrix != null) template.fields.take(2) else template.fields
            firstFields.forEachIndexed { index, field ->
                FieldCard(index+1, field.title, field.hint, record.fields[field.key].orEmpty()) { change(record.copy(fields=record.fields + (field.key to it))) }
            }
            record.matrix?.let { matrix ->
                MatrixEditor(matrix) { change(record.copy(matrix=it)) }
                val field = template.fields.last()
                FieldCard(3, field.title, field.hint, record.fields[field.key].orEmpty()) { change(record.copy(fields=record.fields + (field.key to it))) }
            }
            if (record.templateId == "review") ReviewOptions(record, ::change)
            Hint("内容仅保存在此设备。建议定期到设置导出备份。")
        }
    }
    if (discard) AlertDialog(onDismissRequest={discard=false}, title={Text("这页还有未保存的内容")}, text={Text("可以先保存草稿，再回来继续思考。")}, confirmButton={TextButton(onClick={discard=false; onSave(record)}, enabled=!busy) {Text("保存并返回")}}, dismissButton={Row {TextButton(onClick={discard=false}) {Text("继续编辑")}; TextButton(onClick={discard=false; onBack()}) {Text("放弃更改")}}})
    if (showExample) AlertDialog(onDismissRequest={showExample=false}, title={Text("用示例填入当前草稿？")}, text={Text("标题、正文和矩阵内容将替换为明确标注的示例。保存后会出现在我的记录中。")}, confirmButton={TextButton(onClick={val example=Templates.example(record.templateId); change(record.copy(title=example.title, fields=example.fields, matrix=example.matrix)); showExample=false}) {Text("填入示例")}}, dismissButton={TextButton(onClick={showExample=false}) {Text("取消")}})
}
@Composable private fun FieldCard(index: Int, title: String, hint: String, value: String, onChange: (String) -> Unit) {
    NoteCard {
        Text("${index.toString().padStart(2, '0')}  $title", style=MaterialTheme.typography.titleMedium)
        Hint(hint)
        OutlinedTextField(value, {onChange(it.take(100000))}, placeholder={Text("写下你的想法…")}, modifier=Modifier.fillMaxWidth(), minLines=3, maxLines=10)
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
