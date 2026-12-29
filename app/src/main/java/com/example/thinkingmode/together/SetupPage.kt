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
internal fun SetupPage(
    setup: Setup, book: DecisionBook?, busy: Boolean, saveFavorites: (List<String>, () -> Unit) -> Unit,
    onChange: (Setup) -> Unit, pools: () -> Unit, start: () -> Unit) {
    var editingOptions by rememberSaveable { mutableStateOf(false) }
    var editingNames by rememberSaveable { mutableStateOf(false) }
    val count = setup.included.size
    val people = setup.names.size
    val openChoice = setup.method == Method.NEEDS || setup.method == Method.ROTATE
    Page(action = {
        val label = when {
            setup.question.isBlank() -> "请先写下问题"
            !openChoice && count < 2 -> "至少选中两项"
            setup.method == Method.DRAW -> "从 $count 项中抽一个"
            else -> "开始${setup.method.title} · $people 人"
        }
        MainButton(label, (openChoice || count >= 2) && setup.question.isNotBlank() && !busy, start)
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
            Hint(if (openChoice) "候选项仅供参考，之后可写新方案。" else "点击可临时排除或重新加入。")
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("决定方式", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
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
        TextButton({ editingNames = true }, Modifier.fillMaxWidth()) {
            Text("参与人 · ${setup.names.joinToString("、")}")
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Method.entries.forEach { method ->
                val active = setup.method == method
                val icon = when (method) {
                    Method.ELIMINATE -> R.drawable.ic_turns
                    Method.RATE -> R.drawable.ic_rate
                    Method.DRAW -> R.drawable.ic_draw
                    Method.ROTATE -> R.drawable.ic_review
                    Method.NEEDS -> R.drawable.ic_nvc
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
        if (setup.method == Method.ROTATE) {
            val rotation = setup.rotation(book?.history.orEmpty())
            Hint("本轮由 ${setup.names[rotation.nextIndex]} 决定，确认保存后轮换。")
        }
        if (setup.method == Method.ELIMINATE && count in 2..people) {
            Hint("本轮只需淘汰 ${count - 1} 次，可能有人轮不到。想让每人都参与，可以增加候选项或改用独立评分。")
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
        ParticipantDialog(setup.names, book?.favorites, busy, dismiss = { editingNames = false }) { names, favorites ->
            val apply = {
                onChange(setup.copy(names = names))
                editingNames = false
            }
            if (book != null && book.favorites != favorites) saveFavorites(favorites, apply) else apply()
        }
    }
}

@Composable
private fun ParticipantDialog(
    initial: List<String>, saved: List<String>?, busy: Boolean, dismiss: () -> Unit,
    confirm: (List<String>, List<String>) -> Unit,
) {
    var names by rememberSaveable { mutableStateOf<List<String>>(ArrayList(initial)) }
    var favorites by rememberSaveable { mutableStateOf<List<String>>(ArrayList(saved.orEmpty())) }
    var slot by rememberSaveable { mutableIntStateOf(0) }
    val trimmed = names.map { it.trim() }
    val valid = trimmed.none { it.isEmpty() } && trimmed.distinct().size == names.size
    fun replace(index: Int, value: String) { names = names.mapIndexed { i, old -> if (i == index) value else old } }
    AlertDialog(onDismissRequest = dismiss, title = { Text("本轮参与人") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saved != null) {
                    Text("常用参与人 · ${favorites.size}/$MAX_FAVORITES", style = MaterialTheme.typography.titleMedium)
                    Hint(if (favorites.isEmpty()) "填写昵称后点星标，确定时保存。" else "点昵称填入第 ${slot + 1} 位，点序号切换要填的位置。")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        favorites.forEach { name ->
                            FilterChip(name in trimmed, {
                                val current = trimmed.indexOf(name)
                                if (current >= 0) replace(current, names[slot])
                                replace(slot, name)
                                slot = (slot + 1) % names.size
                            }, label = { Text(name) })
                        }
                    }
                }
                names.forEachIndexed { index, value ->
                    val name = value.trim()
                    OutlinedTextField(value, { if (it.length <= 12) replace(index, it) }, Modifier.fillMaxWidth(),
                        label = { Text("第 ${index + 1} 位") }, singleLine = true,
                        leadingIcon = {
                            IconButton({ slot = index }) {
                                Text("${index + 1}", color = if (slot == index) Forest else MaterialTheme.colorScheme.outline)
                            }
                        }, trailingIcon = {
                            if (saved != null) IconButton({
                                favorites = if (name in favorites) favorites - name else favorites + name
                            }, enabled = name.isNotBlank() && (name in favorites || favorites.size < MAX_FAVORITES),
                                modifier = Modifier.semantics {
                                    contentDescription = if (name in favorites) "移除常用参与人" else "加入常用参与人"
                                }) {
                                Text(if (name in favorites) "★" else "☆", color = Forest, style = MaterialTheme.typography.titleLarge)
                            }
                        })
                }
                if (!valid) Hint("昵称不能为空或重复。")
                if (favorites.isNotEmpty()) Hint("取消星标可移出常用名单，历史记录保持原样。")
            }
        },
        confirmButton = { TextButton({ confirm(trimmed, favorites) }, enabled = valid && !busy) { Text("确定") } },
        dismissButton = { TextButton(dismiss, enabled = !busy) { Text("取消") } })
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
