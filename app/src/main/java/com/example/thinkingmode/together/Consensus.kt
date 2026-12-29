package com.example.thinkingmode.together

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ui.*

@Composable
internal fun NeedsPage(round: Round, update: (Round) -> Unit) {
    var proposal by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableStateOf("") }
    var flexible by rememberSaveable { mutableStateOf("") }
    val position = Position(proposal.trim(), reason.trim(), limit.trim(), flexible.trim())
    Page(action = {
        MainButton("提交并隐藏", position.valid()) { update(round.share(position)) }
    }) {
        Text(round.setup.question, style = MaterialTheme.typography.titleLarge)
        NoteCard {
            Text(round.setup.names[round.needs.size], style = MaterialTheme.typography.titleMedium, color = Forest)
            Hint("先各自写下想法，全部提交后一起看。")
            NeedField("我的主张", "我希望怎么安排？", proposal) { proposal = it }
            NeedField("真正的需求", "为什么这件事对我重要？", reason) { reason = it }
            NeedField("不能接受的事（可选）", "例如不能早起、预算有限", limit) { limit = it }
            NeedField("可以让步的地方（可选）", "例如可以缩短活动时间", flexible) { flexible = it }
        }
    }
}

@Composable
private fun NeedField(label: String, hint: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= 200) change(it) }, Modifier.fillMaxWidth(),
        label = { Text(label) }, placeholder = { Text(hint) }, maxLines = 4, shape = RoundedCornerShape(12.dp))
}

@Composable
internal fun Positions(round: Round) {
    round.needs.forEachIndexed { i, position ->
        NoteCard {
            Text(round.setup.names[i], color = Forest, style = MaterialTheme.typography.titleMedium)
            Text(position.proposal)
            Hint("需求 · ${position.need}")
            if (position.limit.isNotBlank()) Text("底线 · ${position.limit}", color = MaterialTheme.colorScheme.secondary)
            if (position.flexible.isNotBlank()) Hint("可让步 · ${position.flexible}")
        }
    }
}

@Composable
internal fun ChoosePage(round: Round, history: List<DecisionEntry>, update: (Round) -> Unit) {
    val setup = round.setup
    val rotating = setup.method == Method.ROTATE
    var choice by rememberSaveable(round.passes) { mutableStateOf("") }
    val suggestions = (round.needs.map { it.proposal } + setup.included).distinct()
    Page(action = {
        MainButton(if (rotating) "选好了，查看结果" else "我们都同意这个方案", choice.isNotBlank()) {
            update(round.agree(choice))
        }
    }) {
        Text(setup.question, style = MaterialTheme.typography.titleLarge)
        if (rotating) {
            val rotation = remember(setup, history) { setup.rotation(history) }
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rotation.last?.let { "上次由 $it 决定" } ?: "第一次，从第一位开始")
                    Text("这次由 ${round.playerAt(round.passes)} 决定", style = MaterialTheme.typography.headlineMedium)
                    if (round.passes > 0) Text("已让出 ${round.passes} 次")
                    OutlinedButton({ update(round.passTurn()) }) { Text("让给下一位") }
                }
            }
            Hint("同一问题、同一组昵称单独轮换。确认保存后才会更新顺序。")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                setup.names.forEach { Hint("$it · ${rotation.counts[it] ?: 0} 次") }
            }
        } else {
            Text("大家的想法", style = MaterialTheme.typography.titleMedium)
            Positions(round)
            Hint("哪些需求是一致的？试着调整时间、地点或活动强度，找一个不越过任何人底线的方案。")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { option ->
                FilterChip(choice == option, { choice = option }, label = { Text(option) })
            }
        }
        OutlinedTextField(choice, { if (it.length <= 200) choice = it }, Modifier.fillMaxWidth(),
            label = { Text(if (rotating) "最终选择" else "共同方案") },
            placeholder = { Text("从上面选择，也可以写一个新方案") }, maxLines = 5)
    }
}
