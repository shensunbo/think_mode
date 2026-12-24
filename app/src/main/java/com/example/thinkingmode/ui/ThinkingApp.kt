package com.example.thinkingmode.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ThoughtViewModel
import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.storage.RecordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ThinkingApp(model: ThoughtViewModel, targetId: String?, onTargetHandled: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var route by rememberSaveable { mutableStateOf("home") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorSeed by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<List<ThoughtRecord>?>(null) }
    var fileBusy by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            fileBusy=true
            val snapshot=model.records.toList()
            try { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(RecordStore.encode(snapshot)) } ?: error("无法打开文件") }; feedback="已导出 ${snapshot.size} 条记录。请妥善保管备份文件。" }
            catch (_: Exception) {feedback="导出未完成，请选择可写入的位置后重试。"}
            finally {fileBusy=false}
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            fileBusy=true
            try {
                pendingImport=withContext(Dispatchers.IO) {
                    val bytes=context.contentResolver.openInputStream(uri)?.use { it.readNBytes(RecordStore.MAX_BACKUP_BYTES+1) } ?: error("无法打开文件")
                    require(bytes.size <= RecordStore.MAX_BACKUP_BYTES) {"备份超过 8 MB，暂时无法导入。"}
                    RecordStore.decode(bytes.toString(Charsets.UTF_8))
                }
            } catch (error: Exception) { feedback=(error as? IllegalArgumentException)?.message ?: "无法读取备份，请确认文件有效后重试。" }
            finally {fileBusy=false}
        }
    }
    fun edit(record: ThoughtRecord) {editorSeed=RecordStore.json.encodeToString(record); selectedId=record.id; route="edit"}
    fun detail(record: ThoughtRecord) {selectedId=record.id; route="detail"}
    LaunchedEffect(targetId, model.loaded) {
        if (targetId != null && model.loaded) {
            if (route == "edit") pendingTarget=targetId else {
                if (model.records.any {it.id == targetId}) {selectedId=targetId; route="detail"} else feedback="这条记录已不存在。"
            }
            onTargetHandled()
        }
    }
    val selected=model.records.find {it.id == selectedId}
    when {
        route == "edit" && editorSeed != null -> RecordEditor(RecordStore.json.decodeFromString(editorSeed!!), model.busy, onBack={route=if (selected != null) "detail" else "home"}, onSave={record -> model.save(record) {selectedId=record.id; route="detail"; editorSeed=null}})
        route == "detail" && selected != null -> RecordDetail(selected, model.records, model.busy, onBack={route="home"}, onEdit={edit(selected)}, onDelete={model.delete(selected) {route="home"}}, onReview={edit(Templates.create("review", selected))}, onSource={ id -> selectedId=id }, onToggleReview={model.save(selected.copy(reviewCompleted=!selected.reviewCompleted, reminderAt=null)) {}})
        else -> Scaffold(containerColor=WarmPaper, bottomBar={
            NavigationBar(containerColor=MaterialTheme.colorScheme.surface, tonalElevation=0.dp) {
                listOf("思考模型" to "◈", "我的记录" to "▤", "待复盘" to "◷", "设置" to "⚙").forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(selected=tab == index, onClick={tab=index; route="home"}, icon={Text(icon, style=MaterialTheme.typography.titleLarge)}, label={Text(label)})
                }
            }
        }) { padding ->
            if (!model.loaded) Box(Modifier.fillMaxSize().padding(padding).padding(32.dp)) {Text("正在打开你的手记…")} else when(tab) {
                0 -> ModelLibrary(Modifier.padding(padding), onCreate={edit(Templates.create(it))})
                1 -> RecordList(model.records, false, Modifier.padding(padding), onRecord=::detail, onCreate={tab=0})
                2 -> RecordList(model.records, true, Modifier.padding(padding), onRecord=::detail, onCreate={edit(Templates.create("review"))})
                else -> Settings(Modifier.padding(padding), model.records.size, model.busy || fileBusy, model.storageHealthy, onExport={export.launch("思考手记备份-${System.currentTimeMillis()}.json")}, onImport={restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))}, onRetry={model.reload()})
            }
        }
    }
    if (pendingTarget != null) AlertDialog(onDismissRequest={pendingTarget=null}, title={Text("有一条复盘提醒")}, text={Text("你正在编辑草稿。请先保存或返回，再从待复盘中查看提醒记录。")}, confirmButton={TextButton(onClick={pendingTarget=null}) {Text("继续编辑")}})
    if (pendingImport != null) AlertDialog(onDismissRequest={if (!model.busy) pendingImport=null}, title={Text("确认恢复备份？")}, text={Text("备份已通过格式校验，共 ${pendingImport!!.size} 条记录。恢复将替换设备上现有的 ${model.records.size} 条记录，并重新安排未来的提醒。建议先导出当前记录。")}, confirmButton={TextButton(enabled=!model.busy, onClick={val incoming=pendingImport!!; model.restore(incoming) {pendingImport=null; route="home"; tab=1; feedback="已恢复 ${incoming.size} 条记录。"}}) {Text(if(model.busy) "正在恢复…" else "替换并恢复")}}, dismissButton={TextButton(enabled=!model.busy,onClick={pendingImport=null}) {Text("取消")}})
    val message=model.error ?: feedback
    if (message != null) AlertDialog(onDismissRequest={model.error=null; feedback=null}, title={Text(if (model.error != null) "请留意" else "提示")}, text={Text(message)}, confirmButton={TextButton(onClick={model.error=null; feedback=null}) {Text("知道了")}})
}

@Composable private fun ModelLibrary(modifier: Modifier, onCreate: (String) -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {
            Column(Modifier.padding(top=18.dp, bottom=8.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("THINKING NOTES  /  思考手记", color=Forest, style=MaterialTheme.typography.labelMedium)
                Text("让想法，\n慢慢清晰起来。", style=MaterialTheme.typography.headlineLarge)
                Hint("选择一个思考框架，给眼前的问题一页空间。")
            }
        }
        item {
            Card(modifier=Modifier.fillMaxWidth(), colors=CardDefaults.cardColors(containerColor=Forest), shape=RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(22.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("从一个具体的问题开始", style=MaterialTheme.typography.titleLarge, color=Color.White)
                    Text("无需完整答案，也不用急着下结论。\n随时保存草稿，等有了新想法再回来。", color=Color(0xFFE0EBDE), style=MaterialTheme.typography.bodyMedium)
                    Text("纯模板引导  ·  离线保存在本机", color=Color(0xFFF2D5B5), style=MaterialTheme.typography.labelMedium)
                }
            }
        }
        items(Templates.all) { template ->
            Card(onClick={onCreate(template.id)}, shape=RoundedCornerShape(22.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface), modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(20.dp), horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    Text(template.symbol, style=MaterialTheme.typography.titleLarge, color=Forest, modifier=Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)).padding(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(template.category, color=MaterialTheme.colorScheme.secondary, style=MaterialTheme.typography.labelMedium)
                        Text(template.title, style=MaterialTheme.typography.titleLarge)
                        Hint(template.description)
                        Text("开始记录  →", color=Forest, style=MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        item { Hint("没有账号，没有 AI 生成。每个答案，都来自你自己的思考。", Modifier.padding(vertical=10.dp)) }
    }
}
@Composable private fun RecordList(records: List<ThoughtRecord>, reviews: Boolean, modifier: Modifier, onRecord: (ThoughtRecord) -> Unit, onCreate: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable {mutableStateOf<String?>(null)}
    val base=if(reviews) records.filter {it.templateId == "review" && !it.reviewCompleted} else records
    val shown=base.filter { (filter == null || it.templateId == filter) && (search.isBlank() || it.title.contains(search, true) || it.fields.values.any { value -> value.contains(search, true) } || it.matrix?.let { matrix -> matrix.options.any { option -> option.name.contains(search,true) } || matrix.criteria.any { criterion -> criterion.name.contains(search,true) } } == true) }.sortedByDescending {it.updatedAt}
    LazyColumn(modifier.fillMaxSize(), contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {Column(Modifier.padding(top=16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {Text(if(reviews) "回看，才能走得更远。" else "留下来的思考", style=MaterialTheme.typography.headlineMedium); Hint(if(reviews) "${base.size} 篇待复盘 · 完成后仍可在我的记录中查看" else "共 ${records.size} 篇手记 · 最近更新在前")}}
        item {OutlinedTextField(search, {search=it}, label={Text("搜索标题和内容")}, singleLine=true, modifier=Modifier.fillMaxWidth())}
        if (!reviews) item {Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(8.dp)) {FilterChip(selected=filter == null, onClick={filter=null}, label={Text("全部")}); Templates.all.forEach {template -> FilterChip(selected=filter == template.id, onClick={filter=template.id}, label={Text(template.title)})}}}
        if (reviews) item {OutlinedButton(onClick=onCreate) {Text("＋ 写一篇独立复盘")}}
        if (shown.isEmpty()) item {EmptyState(if(search.isNotBlank() || filter != null) "没有找到匹配的手记" else if(reviews) "暂时没有待复盘的事情" else "第一篇手记，从此刻开始", if(reviews) "可以独立新建复盘，也可以在已有手记详情中关联创建。" else "选择适合自己的思考模型，把想法写下来。", if (!reviews && search.isBlank() && filter == null) "去选一个模型" else null, onCreate)}
        items(shown, key={it.id}) {record -> RecordCard(record) {onRecord(record)}}
    }
}
@Composable private fun Settings(modifier: Modifier, count: Int, busy: Boolean, storageHealthy: Boolean, onExport: () -> Unit, onImport: () -> Unit, onRetry: () -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(20.dp)) {
        item {Column(Modifier.padding(top=16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {Text("安心保存，慢慢积累。", style=MaterialTheme.typography.headlineMedium); Hint("思考手记 0.1.0 · 当前有 $count 条记录")}}
        if (!storageHealthy) item {NoteCard {Text("本地读取遇到问题", color=MaterialTheme.colorScheme.error); Hint("原文件已保留。你可以重试读取，或选择有效备份恢复。恢复前请确认备份正确。"); OutlinedButton(onClick=onRetry, enabled=!busy) {Text("重试读取")}}}
        item {NoteCard {Text("备份与恢复", style=MaterialTheme.typography.titleLarge); Hint("备份包含所有正文、矩阵评分、来源关联、复盘状态和提醒时间。文件为可读 JSON，请放在安全的位置。"); Button(onClick=onExport,enabled=!busy && storageHealthy, modifier=Modifier.fillMaxWidth()) {Text("导出 JSON 备份")}; OutlinedButton(onClick=onImport,enabled=!busy, modifier=Modifier.fillMaxWidth()) {Text("从 JSON 备份恢复")}; Hint("恢复前会校验文件并再次确认；确认后将替换当前全部记录。"); if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())}}
        item {NoteCard {Text("关于本机数据", style=MaterialTheme.typography.titleLarge); Hint("所有记录离线保存在本机，无需登录，不会上传至服务器。卸载应用或清除应用数据会移除手记，请定期手动备份。"); Hint("选择云盘作为备份位置时，文件由该文件服务管理。")}}
        item {NoteCard {Text("关于复盘提醒", style=MaterialTheme.typography.titleLarge); Hint("在复盘编辑页设置提醒时间。通知需要系统授权，拒绝权限不会影响保存。提醒可能因系统省电限制延迟，已过期的提醒不会在重启或恢复后补发。")}}
        item {Hint("把思考留给自己，把时间留给成长。", Modifier.padding(vertical=12.dp))}
    }
}
