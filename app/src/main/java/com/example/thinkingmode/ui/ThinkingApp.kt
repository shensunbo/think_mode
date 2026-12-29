package com.example.thinkingmode.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import com.example.thinkingmode.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ThoughtViewModel
import com.example.thinkingmode.together.TogetherScreen
import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.storage.RecordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ThinkingApp(model: ThoughtViewModel, targetId: String?, onTargetHandled: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var route by rememberSaveable { mutableStateOf("home") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val pages = rememberSaveableStateHolder()
    var previousId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<Backup?>(null) }
    var fileBusy by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            fileBusy=true
            val snapshot=model.records.toList()
            val pools = model.pools
            try { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(RecordStore.encode(snapshot, pools)) } ?: error("无法打开文件") }; feedback="已导出 ${snapshot.size} 条记录和 ${pools.size} 组选项池。请妥善保管备份文件。" }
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
                    RecordStore.parseBackup(bytes.decodeToString(throwOnInvalidSequence = true))
                }
            } catch (error: Exception) { feedback=(error as? IllegalArgumentException)?.message ?: "无法读取备份，请确认文件有效后重试。" }
            finally {fileBusy=false}
        }
    }
    fun edit(record: ThoughtRecord) {
        model.startEditing(record)
        route = "edit"
    }
    fun detail(record: ThoughtRecord) {
        previousId = null
        selectedId = record.id
        route = "detail"
    }
    fun goBack() {
        selectedId = previousId
        previousId = null
        route = if (selectedId == null) "home" else "detail"
    }
    LaunchedEffect(targetId, model.loaded) {
        if (targetId != null && model.loaded) {
            if (route == "edit" || route == "together") pendingTarget=targetId else {
                model.records.find { it.id == targetId }?.let(::detail) ?: run { feedback = "这条记录已不存在。" }
            }
            onTargetHandled()
        }
    }
    val selected = model.records.find { it.id == selectedId }
    val draft = model.draft
    when {
        !model.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        route == "together" -> TogetherScreen(model, onClose = { route = "home" }, onNote = { title, text ->
            edit(Templates.create("note").copy(title = title, fields = mapOf("text" to text)))
        })
        route == "edit" && draft != null -> RecordEditor(
            draft, draft != model.original, model.busy, onChange = { model.draft = it },
            onBack = {
                model.startEditing(null)
                route = if (selected != null) "detail" else "home"
            },
            onSave = { record ->
                model.save(record) {
                    model.startEditing(null)
                    if (selectedId != record.id) previousId = selectedId
                    selectedId = record.id
                    route = "detail"
                }
            }
        )
        route == "detail" && selected != null -> key(selected.id) {
            RecordDetail(selected, model.records, model.busy, onBack = ::goBack, onEdit = { edit(selected) },
                onDelete = { model.delete(selected, ::goBack) },
                onReview = { edit(Templates.create("review", selected)) },
                onSource = { id ->
                    previousId = if (id == previousId) null else selectedId
                    selectedId = id
                },
                onToggleReview = { model.save(selected.copy(reviewCompleted = !selected.reviewCompleted, reminderAt = null)) {} })
        }
        else -> Scaffold(containerColor = WarmPaper, bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                val destinations = listOf("首页" to R.drawable.ic_home, "手记" to R.drawable.ic_journal,
                    "复盘" to R.drawable.ic_review, "设置" to R.drawable.ic_settings)
                destinations.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(selected = tab == index, onClick = { tab = index; route = "home" },
                        icon = {
                            if (index == 2 && model.records.any { it.templateId == "review" && !it.reviewCompleted }) {
                                BadgedBox(badge = { Badge() }) { Glyph(icon, "有待复盘手记") }
                            } else Glyph(icon)
                        }, label = { Text(label) })
                }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                    pages.SaveableStateProvider(tab) {
                        when (tab) {
                            0 -> ModelLibrary(model.records, { edit(Templates.create(it)) }, ::edit) { route = "together" }
                            1 -> RecordList(model.records, false, ::detail) { tab = 0 }
                            2 -> RecordList(model.records, true, ::detail) { edit(Templates.create("review")) }
                            else -> Settings(model, Modifier, model.records.size, model.busy || fileBusy, model.storageHealthy,
                                onExport = { export.launch("思考手记备份-${System.currentTimeMillis()}.json") },
                                onImport = { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                onRetry = { model.reload() })
                        }
                    }
                }
            }
        }
    }
    BackupDialogs(model) { count ->
        selectedId = null
        previousId = null
        pages.removeState(1)
        pages.removeState(2)
        route = "home"
        tab = 1
        feedback = "已恢复 $count 条记录，当前有 ${model.pools.size} 组选项池。"
    }
    if (pendingTarget != null) AlertDialog(onDismissRequest={pendingTarget=null}, title={Text("有一条复盘提醒")}, text={Text("当前操作结束后，可从复盘页查看提醒记录。")}, confirmButton={TextButton(onClick={pendingTarget=null}) {Text("知道了")}})
    if (pendingImport != null) AlertDialog(onDismissRequest={if (!model.busy) pendingImport=null}, title={Text("确认恢复备份？")}, text={Text("备份已通过格式校验，共 ${pendingImport!!.records.size} 条记录。${pendingImport!!.poolNotice()}恢复将替换设备上现有的 ${model.records.size} 条记录，并重新安排未来的提醒。将保留恢复前的非空记录作为本机副本。")}, confirmButton={TextButton(enabled=!model.busy, onClick={val incoming=pendingImport!!; model.restore(incoming) {pendingImport=null; selectedId=null; previousId=null; pages.removeState(1); pages.removeState(2); route="home"; tab=1; feedback="已恢复 ${incoming.records.size} 条记录。"}}) {Text(if(model.busy) "正在恢复…" else "替换并恢复")}}, dismissButton={TextButton(enabled=!model.busy,onClick={pendingImport=null}) {Text("取消")}})
    val message=model.error ?: feedback
    if (message != null) AlertDialog(onDismissRequest={model.error=null; feedback=null}, title={Text(if (model.error != null) "请留意" else "提示")}, text={Text(message)}, confirmButton={TextButton(onClick={model.error=null; feedback=null}) {Text("知道了")}})
}

@Composable private fun Settings(model: ThoughtViewModel, modifier: Modifier, count: Int, busy: Boolean, storageHealthy: Boolean, onExport: () -> Unit, onImport: () -> Unit, onRetry: () -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(20.dp)) {
        item {Column(Modifier.padding(top=16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {Text("设置", style=MaterialTheme.typography.headlineMedium); Hint("思考手记 0.5.0 · 当前有 $count 条记录")}}
        if (!storageHealthy) item {NoteCard {Text("本地读取遇到问题", color=MaterialTheme.colorScheme.error); Hint("原文件已保留。你可以重试读取，或选择有效备份恢复。恢复前请确认备份正确。"); OutlinedButton(onClick=onRetry, enabled=!busy) {Text("重试读取")}}}
        item { RemoteBackup(model, busy) }
        if (model.hasPrevious) item {
            NoteCard {
                Text("恢复前的本机副本", style = MaterialTheme.typography.titleMedium)
                Hint("只保留最近一次恢复前的非空记录。")
                OutlinedButton(model::previous, enabled = !busy) { Text("预览本机副本") }
            }
        }
        item {NoteCard {Text("本地备份与恢复", style=MaterialTheme.typography.titleLarge); Hint("备份包含自定义选项池、所有正文、矩阵评分、来源关联、复盘状态和提醒时间。文件为可读 JSON，请放在安全的位置。"); Button(onClick=onExport,enabled=!busy && storageHealthy, modifier=Modifier.fillMaxWidth()) {Text("导出 JSON 备份")}; OutlinedButton(onClick=onImport,enabled=!busy, modifier=Modifier.fillMaxWidth()) {Text("从 JSON 备份恢复")}; Hint("恢复前会校验文件并再次确认；确认后将替换当前全部记录。"); if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())}}
        item {NoteCard {Text("关于本机数据", style=MaterialTheme.typography.titleLarge); Hint("日常记录离线保存，只有手动备份时才会上传。卸载应用或清除应用数据会移除手记，请定期手动备份。"); Hint("选择云盘作为备份位置时，文件由该文件服务管理。")}}
        item {NoteCard {Text("关于复盘提醒", style=MaterialTheme.typography.titleLarge); Hint("在复盘编辑页设置提醒时间。通知需要系统授权，拒绝权限不会影响保存。提醒可能因系统省电限制延迟，已过期的提醒不会在重启或恢复后补发。")}}
        item {Hint("思考手记 · 离线记录，按需备份", Modifier.padding(vertical=12.dp))}
    }
}
