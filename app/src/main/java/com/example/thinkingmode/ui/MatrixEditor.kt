package com.example.thinkingmode.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.model.*
import java.util.Locale

@Composable fun MatrixResults(matrix: DecisionMatrix) {
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("加权参考分", style=MaterialTheme.typography.titleMedium)
        Hint("按权重占比计算，满分 10 分。所有正权重标准都填写有效评分后才显示结果；分数仅供参考。")
        val total = matrix.criteria.sumOf { it.weight.toDoubleOrNull()?.takeIf { n -> n.isFinite() && n >= 0 } ?: 0.0 }
        if (total <= 0) Text("请填写大于 0 的总权重", color=MaterialTheme.colorScheme.secondary)
        matrix.results().forEachIndexed { index, (option, score) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
                Text(option.name.ifBlank { "方案 ${index+1}" }, Modifier.weight(1f))
                Text(score?.let { String.format(Locale.CHINA, "%.2f / 10", it) } ?: "待补充", color=Forest, style=MaterialTheme.typography.labelLarge)
            }
        }
    }
}
@Composable fun MatrixEditor(matrix: DecisionMatrix, onChange: (DecisionMatrix) -> Unit) {
    NoteCard {
        Text("比较标准与权重", style=MaterialTheme.typography.titleLarge)
        Hint("权重可填写任意非负数，例如 60、40。越重要的标准，权重越高。")
        matrix.criteria.forEachIndexed { index, criterion ->
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(criterion.name, { value -> onChange(matrix.copy(criteria=matrix.criteria.map { if (it.id == criterion.id) it.copy(name=value.take(1000)) else it })) }, label={Text("标准 ${index+1}")}, modifier=Modifier.fillMaxWidth())
                val valid = criterion.weight.isBlank() || criterion.weight.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true
                OutlinedTextField(criterion.weight, { value -> if (value.length <= 12 && value.all { it.isDigit() || it == '.' }) onChange(matrix.copy(criteria=matrix.criteria.map { if (it.id == criterion.id) it.copy(weight=value) else it })) }, label={Text("权重")}, keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal), isError=!valid, supportingText={ Text(if (valid) "非负数；0 表示此标准不参与计算" else "请输入有效的非负数") }, modifier=Modifier.fillMaxWidth())
                if (matrix.criteria.size > 1) TextButton(onClick={ onChange(matrix.copy(criteria=matrix.criteria.filterNot { it.id == criterion.id }, options=matrix.options.map { it.copy(scores=it.scores - criterion.id) })) }) { Text("移除标准 ${index+1}") }
                HorizontalDivider()
            }
        }
        OutlinedButton(onClick={ onChange(matrix.copy(criteria=matrix.criteria + Criterion())) }, enabled=matrix.criteria.size < 30) { Text("＋ 添加标准") }
    }
    NoteCard {
        Text("候选方案与评分", style=MaterialTheme.typography.titleLarge)
        Hint("每项 0–10 分，越高越好。对于费用、用时等指标，请统一换算为“越低越好”的高分。")
        matrix.options.forEachIndexed { index, option ->
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(option.name, { value -> onChange(matrix.copy(options=matrix.options.map { if (it.id == option.id) it.copy(name=value.take(1000)) else it })) }, label={Text("方案 ${index+1}")}, modifier=Modifier.fillMaxWidth())
                matrix.criteria.forEachIndexed { criterionIndex, criterion ->
                    val score = option.scores[criterion.id].orEmpty()
                    val valid = score.isBlank() || score.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..10.0 } == true
                    OutlinedTextField(score, { value -> if (value.length <= 8 && value.all { it.isDigit() || it == '.' }) onChange(matrix.copy(options=matrix.options.map { if (it.id == option.id) it.copy(scores=it.scores + (criterion.id to value)) else it })) }, label={ Text("${criterion.name.ifBlank { "标准 ${criterionIndex+1}" }} · 评分") }, keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal), isError=!valid, supportingText={Text(if (valid) "0–10 分，可暂时留空" else "请输入 0–10 的有效评分")}, modifier=Modifier.fillMaxWidth())
                }
                if (matrix.options.size > 1) TextButton(onClick={onChange(matrix.copy(options=matrix.options.filterNot { it.id == option.id }))}) { Text("移除方案 ${index+1}") }
                HorizontalDivider()
            }
        }
        OutlinedButton(onClick={onChange(matrix.copy(options=matrix.options + OptionScore()))}, enabled=matrix.options.size < 30) { Text("＋ 添加方案") }
    }
    NoteCard { MatrixResults(matrix) }
}
