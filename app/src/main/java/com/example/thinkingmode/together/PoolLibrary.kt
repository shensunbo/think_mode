package com.example.thinkingmode.together

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ui.*

@Composable
internal fun PoolLibrary(saved: List<Pool>?, setup: Setup, save: (List<Pool>) -> Unit, choose: (Pool) -> Unit) {
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var rename by rememberSaveable { mutableStateOf<String?>(null) }
    var remove by rememberSaveable { mutableStateOf<String?>(null) }
    val custom = saved.orEmpty()
    val canCreate = saved != null && saved.size < MAX_POOLS
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            NoteCard {
                Text("我的选项池 · ${custom.size}", style = MaterialTheme.typography.titleMedium)
                Hint("使用后替换本轮问题和候选项。手动备份到 GitHub 时会公开自定义选项池。")
                when {
                    saved == null -> Text("选项池读取失败，已保留原数据。", color = MaterialTheme.colorScheme.error)
                    !canCreate -> Hint("已达到 $MAX_POOLS 组上限，可编辑或删除旧选项池。")
                    else -> {
                        MainButton("保存本轮入选项 · ${setup.included.size} 项", setup.included.size >= 2) {
                            editor = "保存本轮入选项"
                        }
                        OutlinedButton({ editor = "新建选项池" }, Modifier.fillMaxWidth()) { Text("新建选项池") }
                    }
                }
            }
        }
        items(custom, key = { it.name }) { pool ->
            NoteCard {
                Text(pool.name, style = MaterialTheme.typography.titleMedium)
                Hint(pool.options.joinToString(" · "))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton({ choose(pool) }) { Text("使用") }
                    TextButton({ rename = pool.name; editor = "编辑选项池" }) { Text("编辑") }
                    TextButton({ remove = pool.name }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item { Text("常用场景", style = MaterialTheme.typography.titleMedium) }
        items(starters) { pool ->
            Surface({ choose(pool) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(pool.name, style = MaterialTheme.typography.titleMedium)
                        Text(pool.options.joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("使用", color = Forest, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    editor?.let { title ->
        val original = custom.find { it.name == rename }
        val fromSetup = title == "保存本轮入选项"
        fun close() { editor = null; rename = null }
        OptionEditor(title, original?.options ?: if (fromSetup) setup.included else emptyList(),
            initialName = original?.name ?: if (fromSetup) setup.question else "",
            existing = custom.filterNot { it == original }.map { it.name }, dismiss = ::close) { name, items ->
            val pool = Pool(name, items)
            save(listOf(pool) + custom.filterNot { it == original })
            close()
        }
    }
    remove?.let { name ->
        AlertDialog(onDismissRequest = { remove = null }, title = { Text("删除选项池？") },
            text = { Text("删除「$name」后无法恢复，已选入本轮的内容会保留。") },
            confirmButton = { TextButton({ save(custom.filterNot { it.name == name }); remove = null }) {
                Text("确认删除", color = MaterialTheme.colorScheme.error)
            } }, dismissButton = { TextButton({ remove = null }) { Text("取消") } })
    }
}
