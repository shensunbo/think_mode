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
import com.example.thinkingmode.sync.*

private enum class Operation(val title: String) {
    TOKEN("设置 GitHub 令牌"), UPLOAD("备份到 GitHub"), DOWNLOAD("下载并预览")
}

@Composable
fun RemoteBackup(model: ThoughtViewModel, busy: Boolean) {
    var operation by remember { mutableStateOf<Operation?>(null) }
    NoteCard {
        Text("GitHub 远程备份", style = MaterialTheme.typography.titleLarge)
        Text("$REPOSITORY · $BRANCH", style = MaterialTheme.typography.labelLarge, color = Forest)
        Hint(BACKUP_PATH)
        Hint("仓库公开。手记在本机加密，只有手动确认后才会上传。备份密码不保存，遗失后无法恢复。")
        if (model.lastUpload > 0) Hint("本机上次上传 · ${dateText(model.lastUpload, true)}")
        model.backupStatus?.let { Text(it, color = Forest) }
        Button({ operation = if (model.authorized) Operation.UPLOAD else Operation.TOKEN },
            Modifier.fillMaxWidth(), enabled = !busy && (!model.authorized || model.storageHealthy && model.records.isNotEmpty())) {
            Text(if (model.authorized) "备份到 GitHub" else "设置 GitHub 令牌")
        }
        if (model.authorized && model.records.isEmpty()) Hint("保存第一篇手记后即可上传。")
        OutlinedButton({ operation = Operation.DOWNLOAD }, Modifier.fillMaxWidth(), enabled = !busy) {
            Text("下载并预览")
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
                Operation.UPLOAD -> model.prepareUpload(secret.toCharArray())
                Operation.DOWNLOAD -> model.download(secret.toCharArray())
            }
        }
    }
}

@Composable
private fun SecretDialog(action: Operation, dismiss: () -> Unit, submit: (String) -> Unit) {
    // Deliberately not saveable. Neither password nor token belongs in an Activity Bundle.
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val token = action == Operation.TOKEN
    val uploading = action == Operation.UPLOAD
    AlertDialog(onDismissRequest = dismiss, title = { Text(action.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Hint(when (action) {
                    Operation.TOKEN -> "创建仅限 $REPOSITORY 的细粒度令牌，授予 Contents 读写权限。令牌将用 Android Keystore 加密保存在本机。"
                    Operation.UPLOAD -> "首次备份请设置 12 至 256 位独立长密码，已有备份请使用原密码。请另行保管，不要填 GitHub 令牌。"
                    Operation.DOWNLOAD -> "输入创建备份时的密码。公开仓库可免令牌下载。预览不会更改本机手记。"
                })
                SecretInput(if (token) "GitHub 令牌" else "备份密码", secret) {
                    if (it.length <= (if (token) 512 else 256)) secret = it
                }
                if (uploading) {
                    SecretInput("再次输入密码", confirm) { if (it.length <= 256) confirm = it }
                    if (confirm.isNotEmpty() && confirm != secret) Hint("两次密码不一致")
                }
            }
        },
        confirmButton = {
            TextButton({ submit(secret) }, enabled = secret.isNotBlank() &&
                (token || secret.length >= 12) && (!uploading || secret == confirm)) {
                Text(when (action) {
                    Operation.TOKEN -> "保存令牌"
                    Operation.UPLOAD -> "检查远端"
                    Operation.DOWNLOAD -> "下载预览"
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
        AlertDialog(onDismissRequest = model::cancelPreview, title = { Text("确认上传加密备份？") },
            text = {
                val previous = plan.previousTime?.let { "将替换 ${dateText(it, true)} 的备份（${plan.previousCount} 篇）。" }
                    ?: "将创建第一份备份。"
                Text("本机共 ${model.records.size} 篇。$previous\n\n$REPOSITORY · $BRANCH\n$BACKUP_PATH\n\n仓库和提交历史公开，历史版本会保留密文。")
            },
            confirmButton = { TextButton(model::upload, enabled = !model.busy) { Text("确认上传") } },
            dismissButton = { TextButton(model::cancelPreview) { Text("取消") } })
    }
    model.preview?.let { backup ->
        AlertDialog(onDismissRequest = model::cancelPreview, title = { Text(model.previewSource) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${dateText(backup.exportedAt, true)} · ${backup.records.size} 篇")
                    backup.records.sortedByDescending { it.updatedAt }.take(3).forEach { Hint(it.title.take(50)) }
                    Text("恢复将替换本机 ${model.records.size} 篇手记并重新安排提醒。当前非空记录会先保存为一份本地副本，替换上次的副本。")
                }
            },
            confirmButton = {
                TextButton({ model.restore(backup.records) { restored(backup.records.size) } }, enabled = !model.busy) {
                    Text("替换并恢复")
                }
            }, dismissButton = { TextButton(model::cancelPreview, enabled = !model.busy) { Text("取消") } })
    }
}
