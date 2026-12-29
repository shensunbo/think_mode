package com.example.thinkingmode.together

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ui.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
internal fun HistoryPage(history: List<DecisionEntry>, open: (DecisionEntry) -> Unit, close: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf("全部") }
    var search by rememberSaveable { mutableStateOf("") }
    val shown = remember(history, filter, search) {
        val query = search.trim()
        history.filter { item ->
            (filter == "全部" || (filter == "已复盘") == (item.reviewedAt != null)) &&
                (item.setup.question.contains(query, true) || item.answer.contains(query, true) ||
                    item.setup.names.any { it.contains(query, true) } || item.setup.method.title.contains(query))
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(search, { search = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("搜索问题、结果、昵称或方式") }, shape = RoundedCornerShape(16.dp))
            Choices(listOf("全部", "待复盘", "已复盘"), filter) { filter = it }
            Hint("共 ${shown.size} 条 · 仅保存在本机")
        }
        if (shown.isEmpty()) item {
            if (history.isEmpty()) EmptyState("还没有共同决定", "在结果页确认保存，之后就可以回来复盘。", "去决定", close)
            else TextButton({ filter = "全部"; search = "" }) { Text("没有匹配的记录，清除筛选") }
        }
        items(shown, key = { it.id }) { entry ->
            Surface({ open(entry) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("${entry.setup.method.title} · ${dateText(entry.createdAt)}", style = MaterialTheme.typography.bodySmall, color = Forest)
                    Text(entry.setup.question, style = MaterialTheme.typography.titleMedium)
                    Text(entry.answer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Hint(entry.setup.names.joinToString("、"))
                    Text(if (entry.reviewedAt == null) "待复盘" else "已复盘", color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@Composable
internal fun EntryPage(entry: DecisionEntry, review: () -> Unit, reuse: () -> Unit, remove: () -> Unit, busy: Boolean) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val round = entry.round
    val setup = entry.setup
    Page(action = {
        MainButton(if (entry.reviewedAt == null) "写满意度复盘" else "编辑复盘", !busy, review)
    }) {
        Text(setup.question, style = MaterialTheme.typography.headlineMedium)
        Hint("${setup.method.title} · ${dateText(entry.createdAt, true)}")
        NoteCard {
            Text(entry.answer, style = MaterialTheme.typography.titleLarge, color = Forest)
            Hint("参与人 · ${setup.names.joinToString("、")}")
            if (setup.included.isNotEmpty()) Hint("候选项 · ${setup.included.joinToString("、")}")
            entry.decider?.let { Text("本轮由 $it 决定，已让出 ${round.passes} 次") }
            if (setup.method == Method.DRAW) Text("第 ${round.drawNumber} 次抽取")
            entry.rule?.let { Text("推荐规则 · ${it.title}") }
        }
        Text("满意度", style = MaterialTheme.typography.titleMedium)
        NoteCard {
            entry.experiences.forEachIndexed { index, exp ->
                Text(setup.names[index], style = MaterialTheme.typography.labelLarge)
                val diff = exp.difference?.let { "   差值 ${if (it > 0) "+" else ""}$it" }.orEmpty()
                Hint("预期 ${exp.expected ?: "—"}   实际 ${exp.actual ?: "—"}$diff")
                exp.again?.let { Text(if (it) "愿意再参加" else "不想再参加") }
            }
            if (entry.summary.isNotBlank()) Text(entry.summary)
            entry.reviewedAt?.let { Hint("复盘于 ${dateText(it, true)}") }
        }
        if (round.removed.isNotEmpty()) NoteCard {
            Text("淘汰过程", style = MaterialTheme.typography.titleMedium)
            round.removed.forEachIndexed { i, item -> Hint("${round.playerAt(i)} 淘汰了 $item") }
        }
        if (round.ballots.isNotEmpty()) {
            Text("原始评分", style = MaterialTheme.typography.titleMedium)
            round.results().forEach { rating ->
                NoteCard {
                    Text(rating.option)
                    rating.scores.forEachIndexed { i, value ->
                        Hint("${setup.names[i]} · " + if (value == VETO) "不接受" else "$value 分")
                    }
                }
            }
        }
        Positions(round)
        OutlinedButton(reuse, Modifier.fillMaxWidth(), enabled = !busy) { Text("用相同设置再来一次") }
        TextButton({ confirm = true }, enabled = !busy) { Text("删除这条历史", color = MaterialTheme.colorScheme.error) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("删除这条历史？") },
        text = { Text("将同时删除这次复盘，并按剩余历史重新计算轮次。不会删除已转为手记的内容。") },
        confirmButton = { TextButton({ confirm = false; remove() }, enabled = !busy) { Text("确认删除") } },
        dismissButton = { TextButton({ confirm = false }) { Text("取消") } })
}

private val experienceSaver = Saver<List<Experience>, String>(
    save = { Json.encodeToString(it) }, restore = { Json.decodeFromString<List<Experience>>(it) },
)

@Composable
internal fun ExperiencePage(entry: DecisionEntry, reviewing: Boolean, busy: Boolean, save: (DecisionEntry) -> Unit) {
    var values by rememberSaveable(entry.id, stateSaver = experienceSaver) { mutableStateOf(entry.experiences) }
    var summary by rememberSaveable(entry.id) { mutableStateOf(entry.summary) }
    val complete = values.all { it.actual != null }
    Page(action = {
        MainButton(if (!reviewing) "确认并保存到历史" else if (complete) "保存复盘" else "请填写每人的实际评分",
            !busy && (!reviewing || complete)) {
            save(if (reviewing) entry.review(values, summary) else entry.copy(experiences = values))
        }
    }) {
        Text(entry.answer, style = MaterialTheme.typography.headlineMedium)
        Hint(if (reviewing) "按实际体验打分，0 分最低，10 分最高。"
            else "可选填每个人的预期满意度，日后对照实际体验。决策过程和评分只保存在本机。")
        values.forEachIndexed { i, value ->
            fun change(updated: Experience) { values = values.mapIndexed { j, old -> if (i == j) updated else old } }
            NoteCard {
                Text(entry.setup.names[i], style = MaterialTheme.typography.titleMedium)
                if (reviewing) {
                    Hint("事前预期 · " + (value.expected?.let { "$it 分" } ?: "未填写"))
                    ScoreInput(value.actual, "实际满意度") { change(value.copy(actual = it)) }
                    value.difference?.let { Hint(when {
                        it > 0 -> "比预期高 $it 分"
                        it < 0 -> "比预期低 ${-it} 分"
                        else -> "符合预期"
                    }) }
                    Text("愿意再参加吗？", style = MaterialTheme.typography.labelLarge)
                    Choices(listOf("愿意", "不愿意", "未定"),
                        when (value.again) { true -> "愿意"; false -> "不愿意"; null -> "未定" }) {
                        change(value.copy(again = when (it) { "愿意" -> true; "不愿意" -> false; else -> null }))
                    }
                } else {
                    ScoreInput(value.expected, "预期满意度") { change(value.copy(expected = it)) }
                }
            }
        }
        if (reviewing) OutlinedTextField(summary, { if (it.length <= 1000) summary = it },
            Modifier.fillMaxWidth(), label = { Text("体验与下次想调整的地方") }, minLines = 3, maxLines = 8)
    }
}

@Composable
private fun ScoreInput(value: Int?, label: String, change: (Int?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Box {
            FilledTonalButton({ expanded = true }) { Text(value?.let { "$it 分 ▾" } ?: "选择分数 ▾") }
            DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 330.dp)) {
                (10 downTo 0).forEach { score ->
                    DropdownMenuItem(text = { Text("$score 分") }, onClick = { expanded = false; change(score) })
                }
                DropdownMenuItem(text = { Text("清空") }, onClick = { expanded = false; change(null) })
            }
        }
    }
}
