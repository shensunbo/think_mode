package com.example.thinkingmode.together

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.R
import com.example.thinkingmode.ui.*

@Composable
internal fun ResultsPage(
    round: Round, update: (Round) -> Unit, adjust: () -> Unit, record: (DecisionEntry) -> Unit, onNote: (String, String) -> Unit,
) {
    val setup = round.setup
    val method = setup.method
    var rule by rememberSaveable { mutableStateOf(Rule.TOTAL) }
    val ratings = remember(round) { if (method == Method.RATE) round.results() else emptyList() }
    val winners = when (method) {
        Method.RATE -> ratings.winners(rule)
        Method.ELIMINATE -> round.remaining
        Method.DRAW -> listOfNotNull(round.drawn)
        Method.ROTATE, Method.NEEDS -> listOfNotNull(round.agreed)
    }
    var tieBreak by rememberSaveable(rule) { mutableStateOf<String?>(null) }
    val answer = tieBreak ?: winners.joinToString("、")
    val label = when {
        winners.isEmpty() -> "每一项都有人不能接受，换一组选项试试。"
        tieBreak != null -> "并列后的选择"
        winners.size > 1 -> "并列推荐 · ${winners.size} 项"
        method == Method.DRAW -> "第 ${round.drawNumber} 次抽取"
        method == Method.RATE -> rule.title
        method == Method.ROTATE -> "${round.playerAt(round.passes)} 的决定"
        method == Method.NEEDS -> "共同方案"
        else -> "最后留下"
    }
    Page(action = {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(adjust, Modifier.weight(1f).heightIn(min = 50.dp)) { Text("调整选项") }
            Box(Modifier.weight(1f)) {
                MainButton(if (method == Method.DRAW) "再抽一次" else "再来一轮") {
                    update(when (method) {
                        Method.DRAW -> round.drawAgain()
                        Method.ROTATE -> round.copy(stage = Stage.CHOOSE, agreed = null, passes = 0)
                        else -> setup.begin()
                    })
                }
            }
        }
    }) {
        Text(setup.question, style = MaterialTheme.typography.titleLarge)
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.together_landscape), null, Modifier.width(120.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                if (answer.isNotEmpty()) Text(answer, style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center, color = Forest)
                if (winners.size > 1) {
                    if (tieBreak != null) Text("并列项 · ${winners.joinToString("、")}")
                    OutlinedButton({ tieBreak = winners.random() }) { Text("从并列项中抽一个") }
                }
            }
        }
        if (method == Method.RATE) {
            Choices(Rule.entries.map { it.metric }, rule.metric) { metric ->
                rule = Rule.entries.first { it.metric == metric }
                tieBreak = null
            }
            Hint(rule.description)
        }
        if (answer.isNotEmpty()) {
            if (winners.size > 1 && tieBreak == null) {
                Hint("并列时，点选最终决定或从中抽一个。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    winners.forEach { item -> OutlinedButton({ tieBreak = item }) { Text(item) } }
                }
            } else MainButton("确认决定并记录") { record(round.entry(answer, rule.takeIf { method == Method.RATE })) }
        }
        if (answer.isNotEmpty()) OutlinedButton({
            val text = buildString {
                appendLine("一起决定 · ${method.title}")
                if (setup.included.isNotEmpty()) appendLine("候选项：${setup.included.joinToString("、")}")
                if (method == Method.RATE) appendLine("评分方式：${rule.title}")
                append("$label：$answer")
            }
            onNote(setup.question.trim(), text)
        }, Modifier.fillMaxWidth()) { Text("转为手记草稿") }
        when (method) {
            Method.ROTATE -> Hint("确认保存后将轮到 ${round.playerAt(round.passes + 1)}。")
            Method.NEEDS -> Positions(round)
            Method.DRAW -> NoteCard {
                Text("本轮候选 · ${setup.included.size} 项", style = MaterialTheme.typography.titleMedium)
                Text(setup.included.joinToString("、"))
                Hint("每项机会相同，重新抽取也可能得到相同结果。")
            }
            Method.ELIMINATE -> NoteCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("淘汰过程", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton({ update(round.undo()) }) { Text("撤销上轮") }
                }
                round.removed.forEachIndexed { index, item ->
                    Hint("${index + 1}.  ${round.playerAt(index)}  淘汰了  $item")
                }
            }
            Method.RATE -> {
                Text("全部评分", style = MaterialTheme.typography.titleMedium)
                ratings.forEach { rating ->
                    NoteCard {
                        Text(rating.option, style = MaterialTheme.typography.titleMedium)
                        Text(if (rating.rejected) "有人不接受，已排除"
                            else "${rule.metric} · ${rating.value(rule)} 分",
                            color = if (rating.rejected) MaterialTheme.colorScheme.secondary else Forest,
                            style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rating.scores.forEachIndexed { i, score ->
                                Hint("${setup.names[i]}  " + if (score == VETO) "不接受" else "$score 分")
                            }
                        }
                    }
                }
            }
        }
    }
}
