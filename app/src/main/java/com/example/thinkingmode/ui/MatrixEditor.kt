package com.example.thinkingmode.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.model.*
import java.util.Locale

@Composable
fun MatrixResults(matrix: DecisionMatrix) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("加权参考分", style = MaterialTheme.typography.titleMedium)
        val results = matrix.results()
        Hint(if (results.any { it.second == null }) "总权重需大于 0。补全正权重项目的评分后即可查看结果。"
            else "按权重占比计算，满分 10 分。最终选择由你决定。")
        results.forEachIndexed { index, (option, score) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(option.name.ifBlank { "方案 ${index + 1}" }, Modifier.weight(1f))
                Text(score?.let { String.format(Locale.CHINA, "%.2f / 10", it) } ?: "待补充",
                    color = Forest, style = MaterialTheme.typography.labelLarge)
            }
            if (score != null) LinearProgressIndicator(progress = { (score / 10).toFloat() }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NumberInput(label: String, value: String, weight: Boolean = false, onChange: (String) -> Unit) {
    val valid = value.isBlank() || value.toDoubleOrNull()?.let {
        it.isFinite() && it >= 0 && (weight || it <= 10)
    } == true
    OutlinedTextField(value, { text ->
        if (text.length <= 12 && text.all { it.isDigit() || it == '.' }) onChange(text)
    }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = !valid,
        supportingText = if (valid) null else { { Text(if (weight) "请输入非负数" else "请输入 0–10 的评分") } })
}

fun LazyListScope.matrixEditor(matrix: DecisionMatrix, onChange: (DecisionMatrix) -> Unit) {
    item {
        Text("比较标准与权重", style = MaterialTheme.typography.titleLarge)
        Hint("用 6 和 4 就能表达六四开。权重为 0 的标准不参与计算。")
    }
    itemsIndexed(matrix.criteria, key = { _, criterion -> "criterion-${criterion.id}" }) { index, criterion ->
        fun update(next: Criterion) = onChange(matrix.copy(criteria = matrix.criteria.map {
            if (it.id == criterion.id) next else it
        }))
        NoteCard {
            OutlinedTextField(criterion.name, { update(criterion.copy(name = it.take(1000))) }, Modifier.fillMaxWidth(),
                label = { Text("标准 ${index + 1}") }, singleLine = true)
            NumberInput("权重", criterion.weight, weight = true) { update(criterion.copy(weight = it)) }
            if (matrix.criteria.size > 1) TextButton({
                onChange(matrix.copy(criteria = matrix.criteria - criterion,
                    options = matrix.options.map { it.copy(scores = it.scores - criterion.id) }))
            }) { Text("移除标准 ${index + 1}") }
        }
    }
    item {
        OutlinedButton({ onChange(matrix.copy(criteria = matrix.criteria + Criterion())) },
            enabled = matrix.criteria.size < 30) { Text("＋ 添加标准") }
    }
    item {
        Text("候选方案与评分", style = MaterialTheme.typography.titleLarge)
        Hint("每项 0–10 分，越符合期望就给越高分。例如开销越低，省钱这一项的分数就越高。")
    }
    itemsIndexed(matrix.options, key = { _, option -> "option-${option.id}" }) { index, option ->
        fun update(next: OptionScore) = onChange(matrix.copy(options = matrix.options.map {
            if (it.id == option.id) next else it
        }))
        NoteCard {
            OutlinedTextField(option.name, { update(option.copy(name = it.take(1000))) }, Modifier.fillMaxWidth(),
                label = { Text("方案 ${index + 1}") }, singleLine = true)
            matrix.criteria.forEachIndexed { criterionIndex, criterion ->
                val name = criterion.name.ifBlank { "标准 ${criterionIndex + 1}" }
                NumberInput("$name · 评分", option.scores[criterion.id].orEmpty()) {
                    update(option.copy(scores = option.scores + (criterion.id to it)))
                }
            }
            if (matrix.options.size > 1) TextButton({ onChange(matrix.copy(options = matrix.options - option)) }) {
                Text("移除方案 ${index + 1}")
            }
        }
    }
    item {
        OutlinedButton({ onChange(matrix.copy(options = matrix.options + OptionScore())) },
            enabled = matrix.options.size < 30) { Text("＋ 添加方案") }
    }
    item { NoteCard { MatrixResults(matrix) } }
}
