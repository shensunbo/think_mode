package com.example.thinkingmode.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.thinkingmode.ThoughtViewModel
import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.sync.*

internal fun Backup.poolNotice() = pools?.let { "将用备份中的 ${it.size} 组选项池替换本机选项池。" }
    ?: "旧版备份不含选项池，将保留本机选项池。"

private enum class Operation(val title: String) {
    TOKEN("设置 GitHub 令牌"), LEGACY("恢复旧版加密备份")
}

@Composable
fun RemoteBackup(model: ThoughtViewModel, busy: Boolean) {
    var operation by remember { mutableStateOf<Operation?>(null) }
    NoteCard {
        Text("GitHub 远程备份", style = MaterialTheme.typography.titleLarge)
        Text("$REPOSITORY · $BRANCH", style = MaterialTheme.typography.labelLarge, color = Forest)
        Hint(BACKUP_PATH)
        Hint("手记和 ${model.pools.size} 组自定义选项池将公开上传。共同决策历史和常用参与人只留在本机。")
        if (model.lastUpload > 0) Hint("本机上次上传 · ${dateText(model.lastUpload, true)}")
        model.backupStatus?.let { Text(it, color = Forest) }
        Button({ if (model.authorized) model.prepareUpload() else operation = Operation.TOKEN },
            Modifier.fillMaxWidth(), enabled = !busy && (!model.authorized || model.storageHealthy && (model.records.isNotEmpty() || model.pools.isNotEmpty()))) {
            Text(if (model.authorized) "备份到 GitHub" else "设置 GitHub 令牌")
        }
        if (model.authorized && model.records.isEmpty() && model.pools.isEmpty()) Hint("保存手记或选项池后即可上传。")
        OutlinedButton(model::download, Modifier.fillMaxWidth(), enabled = !busy) {
            Text("下载并预览")
        }
        if (model.noJsonBackup) {
            TextButton({ operation = Operation.LEGACY }, enabled = !busy) { Text("恢复旧版加密备份") }
        }
        if (model.authorized) Row {
            TextButton({ operation = Operation.TOKEN }, enabled = !busy) { Text("更新令牌") }
            TextButton({ model.saveToken(null) }, enabled = !busy) { Text("清除本机令牌") }
        }
    }
    operation?.let { action ->
        SecretDialog(action, { operation = null }) { secret ->
            operation = null
            when (action) {
                Operation.TOKEN -> model.saveToken(secret)
                Operation.LEGACY -> model.downloadLegacy(secret.toCharArray())
            }
        }
    }
}

@Composable
private fun SecretDialog(action: Operation, dismiss: () -> Unit, submit: (String) -> Unit) {
    // Deliberately not saveable. Neither password nor token belongs in an Activity Bundle.
    var secret by remember { mutableStateOf("") }
    val token = action == Operation.TOKEN
    AlertDialog(onDismissRequest = dismiss, title = { Text(action.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Hint(when (action) {
                    Operation.TOKEN -> "创建仅限 $REPOSITORY 的细粒度令牌，授予 Contents 读写权限。令牌将用 Android Keystore 加密保存在本机。"
                    Operation.LEGACY -> "仅用于读取 0.3.0 创建的 backup.enc。预览不会上传手记，也不会修改旧文件。"
                })
                SecretInput(if (token) "GitHub 令牌" else "旧版备份密码", secret) {
                    if (it.length <= (if (token) 512 else 256)) secret = it
                }
            }
        },
        confirmButton = {
            TextButton({ submit(secret) }, enabled = secret.isNotBlank()) {
                Text(when (action) {
                    Operation.TOKEN -> "保存令牌"
                    Operation.LEGACY -> "预览旧备份"
                })
            }
        }, dismissButton = { TextButton(dismiss) { Text("取消") } })
}

@Composable
private fun SecretInput(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false))
}

@Composable
fun BackupDialogs(model: ThoughtViewModel, restored: (Int) -> Unit) {
    if (model.remoteBusy) {
        AlertDialog(onDismissRequest = {}, title = { Text("正在处理备份…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {})
    }
    model.uploadPlan?.let { plan ->
        AlertDialog(onDismissRequest = model::cancelPreview, title = { Text("公开上传手记？") },
            text = {
                val previous = plan.previousTime?.let { "将替换 ${dateText(it, true)} 的备份（${plan.previousCount} 篇手记、${plan.previousPools ?: 0} 组选项池）。" }
                    ?: "将创建 JSON 备份。"
                Text("本机共 ${model.records.size} 篇手记、${model.pools.size} 组选项池。$previous\n\n$REPOSITORY · $BRANCH\n$BACKUP_PATH\n\n手记和选项池将以明文 JSON 上传。任何人都能查看正文，Git 历史中也会保留旧版本。")
            },
            confirmButton = { TextButton(model::upload, enabled = !model.busy) { Text("确认公开上传") } },
            dismissButton = { TextButton(model::cancelPreview) { Text("取消") } })
    }
    model.preview?.let { backup ->
        AlertDialog(onDismissRequest = model::cancelPreview, title = { Text(model.previewSource) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${dateText(backup.exportedAt, true)} · ${backup.records.size} 篇")
                    backup.records.sortedByDescending { it.updatedAt }.take(3).forEach { Hint(it.title.take(50)) }
                    Text(backup.poolNotice())
                    Text("恢复将替换本机 ${model.records.size} 篇手记并重新安排提醒。当前非空记录会先保存为一份本地副本，替换上次的副本。")
                }
            },
            confirmButton = {
                TextButton({ model.restore(backup) { restored(backup.records.size) } }, enabled = !model.busy) {
                    Text("替换并恢复")
                }
            }, dismissButton = { TextButton(model::cancelPreview, enabled = !model.busy) { Text("取消") } })
    }
}
