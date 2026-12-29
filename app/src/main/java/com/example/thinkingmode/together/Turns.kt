package com.example.thinkingmode.together

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ui.*

@Composable
internal fun EliminationPage(round: Round, update: (Round) -> Unit) {
    val turn = round.removed.size
    val left = round.remaining
    var selected by rememberSaveable(turn) { mutableStateOf<String?>(null) }
    Page(action = {
        MainButton(if (selected == null) "请选择要淘汰的选项" else if (left.size == 2) "确认淘汰，查看结果"
            else "确认淘汰，交给下一位", selected != null) {
            selected?.let { update(round.eliminate(it)) }
        }
    }) {
        Text(round.setup.question, style = MaterialTheme.typography.titleLarge)
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("第 ${turn + 1} 轮 · 还剩 ${left.size} 项", style = MaterialTheme.typography.labelLarge)
                Text("轮到 ${round.playerAt(turn)}", style = MaterialTheme.typography.headlineMedium)
                Text(if (left.size == 2) "选出不想要的那一项，留下最终选择。"
                    else "淘汰一项后，请把手机交给 ${round.playerAt(turn + 1)}。", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("最不想选哪一个？", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (turn > 0) TextButton({ update(round.undo()) }) { Text("撤销上轮") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            left.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { option ->
                        val active = option == selected
                        Surface({ selected = if (active) null else option },
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 62.dp), shape = RoundedCornerShape(16.dp),
                            color = if (active) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                            border = if (active) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null) {
                            Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                                Text(if (active) "×  $option" else option, style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (turn != 0) Hint("已淘汰 · ${round.removed.joinToString("、")}")
    }
}

@Composable
internal fun RatingPage(round: Round, update: (Round) -> Unit) {
    val options = round.setup.included
    val player = round.ballots.size
    val end = player + 1 == round.setup.names.size
    var scores by rememberSaveable { mutableStateOf(IntArray(options.size) { -2 }) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val last = index == options.lastIndex
    val score = scores[index]
    Page(action = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (index > 0) TextButton({ index-- }) { Text("上一项") }
            Box(Modifier.weight(1f)) {
                MainButton(when {
                    !last -> "下一项"
                    end -> "提交并隐藏"
                    else -> "提交并交接"
                }, score >= VETO) {
                    if (!last) index++ else update(round.submit(scores.toList()))
                }
            }
        }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(round.setup.names[player], Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Forest)
            Hint("第 ${index + 1} / ${options.size} 项")
        }
        LinearProgressIndicator(progress = { scores.count { it >= VETO }.toFloat() / options.size },
            modifier = Modifier.fillMaxWidth())
        NoteCard {
            Hint(round.setup.question)
            Text(options[index], style = MaterialTheme.typography.headlineLarge)
            Text(when (score) {
                VETO -> "不能接受 · 排除这一项"
                -2 -> "你有多想选它？"
                else -> "我的评分 · $score 分"
            }, color = Forest, style = MaterialTheme.typography.titleMedium)
        }
        val buttons = (0..10).toList() + VETO
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { value ->
                        val active = value == score
                        Surface({
                            scores = scores.copyOf().apply { this[index] = value }
                        }, Modifier.weight(1f).heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp),
                            color = if (active) Forest else MaterialTheme.colorScheme.surface) {
                            Box(Modifier.padding(3.dp), contentAlignment = Alignment.Center) {
                                if (value == VETO) Text("不接受", style = MaterialTheme.typography.labelLarge)
                                else Text(value.toString(), style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
        Hint("0 分表示很不想选，10 分表示特别期待。只有「不接受」会把这项从推荐中排除。")
    }
}
