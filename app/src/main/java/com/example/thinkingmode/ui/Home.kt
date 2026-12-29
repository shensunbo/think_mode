package com.example.thinkingmode.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.thinkingmode.R
import com.example.thinkingmode.model.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ModelLibrary(records: List<ThoughtRecord>, onCreate: (String) -> Unit, onResume: (ThoughtRecord) -> Unit, onTogether: () -> Unit) {
    var category by rememberSaveable { mutableStateOf("全部") }
    val templates = Templates.guided.filter { category == "全部" || category == it.category }
    val latest = remember(records) { records.maxByOrNull { it.updatedAt } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = ((maxWidth.value - 24) / (128 * LocalDensity.current.fontScale)).toInt().coerceIn(1, 3)
        LazyColumn(contentPadding = PaddingValues(18.dp, 14.dp, 18.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(R.drawable.ic_calendar, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日  EEEE", Locale.CHINA)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { QuickNote(onCreate) }
            item {
                Surface(onTogether, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFFFEEDB), contentColor = Color(0xFF603A23)) {
                    Box {
                        Image(painterResource(R.drawable.together_landscape), null,
                            Modifier.align(Alignment.BottomEnd).fillMaxWidth(.48f).heightIn(max = 100.dp),
                            contentScale = ContentScale.FillWidth, alignment = Alignment.BottomEnd)
                        Column(Modifier.fillMaxWidth(.61f).padding(start = 17.dp, top = 14.dp, bottom = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("一起决定", style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.width(6.dp))
                                Glyph(R.drawable.ic_next, size = 17.dp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("淘汰、评分或随机选", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (latest != null) item {
                Surface({ onResume(latest) }, shape = RoundedCornerShape(15.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        ModelIcon(latest.templateId, 30.dp)
                        Text("继续写", style = MaterialTheme.typography.labelLarge, color = Forest)
                        Text(latest.displayTitle(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium)
                        Glyph(R.drawable.ic_next, size = 16.dp, tint = Forest)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("思考模型", Modifier.padding(top = 9.dp), style = MaterialTheme.typography.titleLarge)
                    Choices(listOf("全部") + Templates.guided.map { it.category }.distinct(), category) { category = it }
                }
            }
            items(templates.chunked(columns)) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { template ->
                        Surface({ onCreate(template.id) }, Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(13.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    ModelIcon(template.id)
                                    Glyph(R.drawable.ic_arrow, size = 18.dp, tint = MaterialTheme.colorScheme.outline)
                                }
                                Spacer(Modifier.height(11.dp))
                                Text(template.title, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp)
                                Spacer(Modifier.height(3.dp))
                                Text(template.description, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun QuickNote(onCreate: (String) -> Unit) {
    var templateId by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    val selected = Templates.guided.find { it.id == templateId }
    Box(Modifier.fillMaxWidth().heightIn(min = 140.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFFEDF1DA))) {
        Image(painterResource(R.drawable.lake), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.Center)
        Column(Modifier.fillMaxWidth(.58f).padding(start = 17.dp, top = 14.dp, bottom = 13.dp)) {
            Text("随手记", color = Pine, style = MaterialTheme.typography.headlineMedium)
            Box {
                TextButton(
                    onClick = { expanded = true },
                    contentPadding = PaddingValues(horizontal = 0.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Pine),
                ) {
                    Text(selected?.title ?: "选择模板（可选）", style = MaterialTheme.typography.bodyMedium)
                    Glyph(R.drawable.ic_dropdown, size = 18.dp)
                }
                DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                    DropdownMenuItem(
                        text = { Text("不使用模板") },
                        leadingIcon = { ModelIcon("note", 30.dp) },
                        onClick = { templateId = null; expanded = false },
                    )
                    Templates.guided.forEach { template ->
                        DropdownMenuItem(
                            text = { Text(template.title) },
                            leadingIcon = { ModelIcon(template.id, 30.dp) },
                            onClick = { templateId = template.id; expanded = false },
                        )
                    }
                }
            }
            Button(onClick = {
                onCreate(selected?.id ?: "note")
                templateId = null
            }, contentPadding = PaddingValues(horizontal = 17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Pine, contentColor = Color.White)) {
                Glyph(R.drawable.ic_note, size = 17.dp)
                Spacer(Modifier.width(7.dp))
                Text("记一笔")
            }
        }
    }
}

@Composable
fun RecordList(records: List<ThoughtRecord>, reviews: Boolean, onRecord: (ThoughtRecord) -> Unit, onCreate: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(if (reviews) "待复盘" else "全部") }
    val options = if (reviews) listOf("待复盘", "已复盘") else listOf("全部") + Templates.all.map { it.title }
    val shown = remember(records, search, filter) {
        records.searchRecords(search, Templates.all.find { it.title == filter }?.id, if (reviews) filter == "已复盘" else null)
    }
    val filtered = search.isNotBlank() || (!reviews && filter != "全部")
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (reviews) "复盘" else "我的手记", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge)
                FilledTonalButton(onCreate) {
                    Glyph(R.drawable.ic_add, size = 18.dp)
                    Text(if (reviews) " 写复盘" else " 新建")
                }
            }
        }
        item {
            OutlinedTextField(search, { search = it.take(200) }, Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp), singleLine = true,
                placeholder = { Text(if (reviews) "搜索复盘和来源" else "搜索标题、内容和方案") },
                leadingIcon = { Glyph(R.drawable.ic_search) },
                trailingIcon = {
                    if (search.isNotEmpty()) IconButton({ search = "" }) { Glyph(R.drawable.ic_close, "清空搜索") }
                },
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface))
        }
        item {
            Column {
                Choices(options, filter) { filter = it }
                Hint("共 ${shown.size} 篇 · " + if (filter == "待复盘") "提醒时间较早的排在前面" else "最近更新在前")
            }
        }
        if (shown.isEmpty()) item {
            val title = when {
                filtered -> "没有找到匹配的手记"
                !reviews -> "还没有手记"
                filter == "已复盘" -> "还没有完成的复盘"
                else -> "暂时没有待复盘的事"
            }
            EmptyState(title, when {
                filtered -> "换个关键词，或清除筛选再看看。"
                reviews -> "可以独立写复盘，也可以从已有手记开始。"
                else -> "记下一个问题，或从一个思考模型开始。"
            }, when {
                filtered -> "清除筛选"
                reviews -> "写一篇复盘"
                else -> "开始记录"
            }) {
                if (filtered) {
                    search = ""
                    if (!reviews) filter = "全部"
                } else onCreate()
            }
        }
        items(shown, key = { it.id }) { record -> RecordCard(record) { onRecord(record) } }
    }
}
