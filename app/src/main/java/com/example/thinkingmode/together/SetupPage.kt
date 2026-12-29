package com.example.thinkingmode.together

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.R
import com.example.thinkingmode.ui.*

@Composable
internal fun SetupPage(setup: Setup, onChange: (Setup) -> Unit, pools: () -> Unit, start: () -> Unit) {
    var editingOptions by rememberSaveable { mutableStateOf(false) }
    var editingNames by rememberSaveable { mutableStateOf(false) }
    val count = setup.included.size
    val people = setup.names.size
    Page(action = {
        val label = when {
            setup.question.isBlank() -> "请先写下问题"
            count < 2 -> "至少选中两项"
            setup.method == Method.DRAW -> "从 $count 项中抽一个"
            else -> "开始${setup.method.title} · $people 人"
        }
        MainButton(label, count >= 2 && setup.question.isNotBlank(), start)
    }) {
        OutlinedTextField(setup.question, { if (it.length <= 60) onChange(setup.copy(question = it)) },
            Modifier.fillMaxWidth().padding(top = 5.dp), label = { Text("要决定什么？") },
            singleLine = true, shape = RoundedCornerShape(16.dp), textStyle = MaterialTheme.typography.titleLarge,
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant))
        NoteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("候选项 · $count", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(pools) { Text("换一组") }
                TextButton({ editingOptions = true }) { Text("编辑") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                setup.options.forEach { option ->
                    val active = option !in setup.excluded
                    FilterChip(active, { onChange(setup.toggle(option)) }, label = { Text(option) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.heightIn(min = 40.dp),
                        leadingIcon = if (active) { { Text("✓", color = Forest) } } else null)
                }
            }
            Hint("点击可临时排除或重新加入。")
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("决定方式", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (setup.method != Method.DRAW) {
                IconButton({ onChange(setup.copy(names = setup.names.dropLast(1))) },
                    Modifier.semantics { contentDescription = "减少一人" }, enabled = people > 2) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                TextButton({ editingNames = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("$people 人", style = MaterialTheme.typography.titleMedium)
                    Glyph(R.drawable.ic_note, "修改昵称", size = 16.dp)
                }
                IconButton({
                    val name = (1..MAX_PEOPLE).map { "玩家 $it" }.first { it !in setup.names }
                    onChange(setup.copy(names = setup.names + name))
                }, enabled = people < MAX_PEOPLE) { Glyph(R.drawable.ic_add, "增加一人") }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Method.entries.forEach { method ->
                val active = setup.method == method
                val icon = when (method) {
                    Method.ELIMINATE -> R.drawable.ic_turns
                    Method.RATE -> R.drawable.ic_rate
                    Method.DRAW -> R.drawable.ic_draw
                }
                Surface({ onChange(setup.copy(method = method)) }, Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = if (active) BorderStroke(1.dp, Forest) else null) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Glyph(icon, size = 25.dp, tint = Forest)
                        Column(Modifier.weight(1f)) {
                            Text(method.title, style = MaterialTheme.typography.titleMedium)
                            Text(method.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RadioButton(active, null)
                    }
                }
            }
        }
        if (setup.method != Method.DRAW) {
            Hint(setup.names.joinToString("、"))
            if (setup.method == Method.ELIMINATE && count in 2..people) {
                Hint("本轮只需淘汰 ${count - 1} 次，可能有人轮不到。想让每人都参与，可以增加候选项或改用独立评分。")
            }
        }
        OutlinedButton(pools, Modifier.fillMaxWidth()) { Text("保存或管理常用选项池") }
    }
    if (editingOptions) {
        OptionEditor("编辑候选项", setup.options, dismiss = { editingOptions = false }) { _, options ->
            onChange(setup.copy(options = options, excluded = setup.excluded.intersect(options.toSet())))
            editingOptions = false
        }
    }
    if (editingNames) {
        var names by rememberSaveable { mutableStateOf<List<String>>(ArrayList(setup.names)) }
        val trimmed = names.map { it.trim() }
        val valid = trimmed.none { it.isEmpty() } && trimmed.distinct().size == people
        AlertDialog(onDismissRequest = { editingNames = false }, title = { Text("参与人昵称") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEachIndexed { index, name ->
                        OutlinedTextField(name, { value ->
                            if (value.length <= 12) names = names.mapIndexed { i, old -> if (i == index) value else old }
                        }, label = { Text("第 ${index + 1} 位") }, singleLine = true)
                    }
                    if (!valid) Hint("昵称不能为空或重复。")
                }
            },
            confirmButton = { TextButton({
                onChange(setup.copy(names = trimmed))
                editingNames = false
            }, enabled = valid) { Text("确定") } },
            dismissButton = { TextButton({ editingNames = false }) { Text("取消") } })
    }
}

@Composable
internal fun OptionEditor(
    title: String,
    options: List<String>,
    initialName: String? = null,
    existing: List<String> = emptyList(),
    dismiss: () -> Unit,
    submit: (String, List<String>) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName.orEmpty().take(32)) }
    var text by rememberSaveable { mutableStateOf(options.joinToString("\n")) }
    val items = remember(text) { parseOptions(text) }
    val error = when {
        initialName != null && name.isBlank() -> "请填写选项池名称"
        name.trim() in existing -> "名称已存在，请更换名称"
        items.size !in 2..MAX_OPTIONS -> "请填写 2～$MAX_OPTIONS 个不同选项"
        items.any { it.length > 32 } -> "每项最多 32 个字"
        else -> null
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (initialName != null) OutlinedTextField(name, { if (it.length <= 32) name = it },
                label = { Text("名称，将用作问题") }, singleLine = true)
            Hint("每行写一项，也可以用逗号或顿号分隔。重复项自动合并。")
            OutlinedTextField(text, { if (it.length <= 1200) text = it }, Modifier.fillMaxWidth(),
                label = { Text("候选项") }, minLines = 4, maxLines = 8)
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            else Hint("共 ${items.size} 项")
        }
    }, confirmButton = {
        TextButton({ submit(name.trim(), items) }, enabled = error == null) { Text("保存") }
    }, dismissButton = { TextButton(dismiss) { Text("取消") } })
}
