package com.example.thinkingmode.together

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.R
import com.example.thinkingmode.ui.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class Session(val setup: Setup = Setup(), val round: Round? = null)

private val sessionSaver = Saver<Session, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<Session>(it) },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TogetherScreen(onClose: () -> Unit, onNote: (String, String) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { PoolStore(context) }
    var saved by remember(store) { mutableStateOf(runCatching { store.load() }.getOrNull()) }
    var session by rememberSaveable(stateSaver = sessionSaver) { mutableStateOf(Session()) }
    var showPools by rememberSaveable { mutableStateOf(false) }
    var exit by rememberSaveable { mutableStateOf(false) }
    val round = session.round
    val setup = session.setup

    fun back() {
        when {
            showPools -> showPools = false
            round == null -> onClose()
            round.stage == Stage.RESULT -> session = Session(setup)
            else -> exit = true
        }
    }
    BackHandler { back() }
    Scaffold(containerColor = WarmPaper, topBar = {
        TopAppBar(
            title = {
                Text(when {
                    showPools -> "常用选项池"
                    round == null -> "一起决定"
                    round.stage == Stage.RESULT -> "决定结果"
                    else -> setup.method.title
                }, style = MaterialTheme.typography.titleMedium)
            },
            navigationIcon = { IconButton(::back) { Glyph(R.drawable.ic_back, "返回") } },
            actions = {
                if (round == null && !showPools) TextButton({ showPools = true }) { Text("选项池") }
                if (round?.stage == Stage.RESULT) TextButton(onClose) { Text("完成") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = WarmPaper),
        )
    }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding(),
            contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                when {
                    showPools -> PoolLibrary(saved, setup, save = {
                        store.save(it)
                        saved = it
                    }, choose = {
                        session = Session(setup.use(it))
                        showPools = false
                    })
                    round == null -> SetupPage(setup, onChange = { session = Session(it) },
                        pools = { showPools = true }, start = { session = Session(setup, setup.begin()) })
                    else -> key(round.stage, round.ballots.size) {
                        val update: (Round) -> Unit = { session = Session(setup, it) }
                        when (round.stage) {
                            Stage.PASS, Stage.REVEAL -> PassPage(round, update)
                            Stage.RATE -> RatingPage(round, update)
                            Stage.ELIMINATE -> EliminationPage(round, update)
                            Stage.RESULT -> ResultsPage(round, update, { session = Session(setup) }, onNote)
                        }
                    }
                }
            }
        }
    }
    if (exit) AlertDialog(
        onDismissRequest = { exit = false },
        title = { Text("结束本轮决定？") },
        text = { Text("将清除本轮进度，保留问题、参与人和候选项。") },
        confirmButton = { TextButton({ exit = false; session = Session(setup) }) { Text("返回设置") } },
        dismissButton = { TextButton({ exit = false }) { Text("继续本轮") } },
    )
}

@Composable
internal fun Page(action: @Composable () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), content = body)
        Surface(color = WarmPaper) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) { action() }
        }
    }
}

@Composable
internal fun MainButton(text: String, enabled: Boolean = true, action: () -> Unit) {
    Button(action, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = enabled) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PassPage(round: Round, update: (Round) -> Unit) {
    val reveal = round.stage == Stage.REVEAL
    val index = round.ballots.size
    val count = round.setup.names.size
    Page(action = {
        MainButton(if (reveal) "一起揭晓" else "我准备好了") {
            update(if (reveal) round.reveal() else round.receive())
        }
    }) {
        Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Image(painterResource(R.drawable.together_landscape), null, Modifier.width(190.dp))
            Text(if (reveal) "全部评分完成" else "第 ${index + 1} / $count 位",
                style = MaterialTheme.typography.titleMedium, color = Forest)
            Text(if (reveal) "大家一起看结果吧" else "请把手机交给\n${round.setup.names[index]}",
                style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            Hint(if (reveal) "揭晓后可以查看每个人的评分。"
                else "独立打分，提交后隐藏。等所有人完成，再一起查看。")
        }
    }
}
