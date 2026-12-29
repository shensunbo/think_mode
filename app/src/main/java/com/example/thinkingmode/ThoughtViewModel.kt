package com.example.thinkingmode

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.together.*
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.sync.*
import kotlinx.coroutines.CancellationException
import com.example.thinkingmode.model.displayTitle
import com.example.thinkingmode.reminder.Reminders
import com.example.thinkingmode.storage.RecordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ThoughtViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RecordStore(application)
    private val decisionStore = DecisionStore(application)
    var book by mutableStateOf<DecisionBook?>(null)
        private set
    var pools by mutableStateOf<List<Pool>>(emptyList())
        private set

    fun saveBook(next: DecisionBook, done: () -> Unit) {
        if (busy || book == null) return
        busy = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { decisionStore.save(next) }
                book = next
                done()
            } catch (failure: Exception) {
                error = (failure as? IllegalArgumentException)?.message ?: "保存共同决策失败，请检查可用空间后重试。"
            } finally { busy = false }
        }
    }

    fun savePools(next: List<Pool>) {
        if (storageHealthy) change(records, nextPools = next)
    }
    var records by mutableStateOf<List<ThoughtRecord>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    var storageHealthy by mutableStateOf(true); private set
    // Large records must not be serialized into the activity's saved-state Bundle.
    var original by mutableStateOf<ThoughtRecord?>(null)
        private set
    var draft by mutableStateOf<ThoughtRecord?>(null)

    fun startEditing(record: ThoughtRecord?) {
        original = record
        draft = record
    }

    private val github by lazy { GithubBackup() }
    private val credentials = GithubCredentials(application)
    var authorized by mutableStateOf(credentials.configured)
        private set
    var lastUpload by mutableStateOf(credentials.lastUpload)
        private set
    var hasPrevious by mutableStateOf(false)
        private set
    var uploadPlan by mutableStateOf<UploadPlan?>(null)
        private set
    var preview by mutableStateOf<Backup?>(null)
        private set
    var previewSource by mutableStateOf("")
        private set
    var backupStatus by mutableStateOf<String?>(null)
        private set
    var noJsonBackup by mutableStateOf(false)
        private set
    var remoteBusy by mutableStateOf(false)
        private set

    fun cancelPreview() {
        if (busy) return
        preview = null
        uploadPlan = null
    }

    private fun <T> runBackup(work: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        remoteBusy = true
        backupStatus = null
        viewModelScope.launch {
            try {
                done(withContext(Dispatchers.IO) { work() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = (failure as? BackupFailure)?.message ?: "备份操作未能确认，请检查网络和授权。若上传中断，请先下载预览。"
            } finally {
                busy = false
                remoteBusy = false
            }
        }
    }

    fun saveToken(value: String?) = runBackup({ credentials.save(value) }) {
        authorized = credentials.configured
        backupStatus = if (authorized) "令牌已加密保存在本机。" else "已清除本机令牌。"
    }

    fun prepareUpload() {
        if (busy || !storageHealthy) return
        val snapshot = records
        val poolSnapshot = pools
        runBackup({ github.prepare(credentials.token(), snapshot, poolSnapshot) }) { plan ->
            noJsonBackup = false
            if (plan == null) backupStatus = "远端与本机一致，无需重复上传。"
            else uploadPlan = plan
        }
    }

    fun upload() {
        val plan = uploadPlan ?: return
        uploadPlan = null
        runBackup({
            github.upload(credentials.token(), plan)
            credentials.uploaded()
        }) {
            noJsonBackup = false
            lastUpload = credentials.lastUpload
            backupStatus = "已备份 ${records.size} 篇手记和 ${pools.size} 组选项池。"
        }
    }

    fun download() = runBackup({ github.preview() }) { backup ->
        noJsonBackup = backup == null
        if (backup == null) backupStatus = "还没有公开的 JSON 备份。"
        else {
            previewSource = "GitHub 备份"
            preview = backup
        }
    }

    fun downloadLegacy(password: CharArray) = runBackup({
        try { github.previewLegacy(password) }
        finally { password.fill(0.toChar()) }
    }) {
        previewSource = "旧版加密备份"
        preview = it
    }

    fun previous() = runBackup({ store.previous() }) {
        previewSource = "恢复前的本机副本"
        preview = it
    }

    init { reload() }
    fun reload() {
        viewModelScope.launch {
            busy = true
            book = runCatching { withContext(Dispatchers.IO) { decisionStore.load() } }
                .onFailure { error = "共同决策历史未能读取，原文件已保留。" }.getOrNull()
            try {
                hasPrevious = withContext(Dispatchers.IO) { store.hasPrevious() }
                val snapshot = withContext(Dispatchers.IO) { store.snapshot() }
                records = snapshot.records
                pools = snapshot.pools.orEmpty()
                storageHealthy = true
                runCatching { withContext(Dispatchers.IO) { Reminders.replace(getApplication(), emptyList(), records) } }
                    .onFailure { error = "手记已读取，部分提醒未能安排。" }
            }
            catch (_: Exception) { storageHealthy = false; error = "本地记录未能读取，原文件已保留。请重试或从有效备份恢复。" }
            loaded = true; busy = false
        }
    }
    private fun change(next: List<ThoughtRecord>, forceReminders: Boolean = false, nextPools: List<Pool> = pools, callback: () -> Unit = {}) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                hasPrevious = withContext(Dispatchers.IO) { store.write(next, nextPools, restoring = forceReminders); store.hasPrevious() }
                pools = nextPools
                backupStatus = null
                val previous = records; records = next; storageHealthy = true
                runCatching { withContext(Dispatchers.IO) { Reminders.replace(getApplication(), previous, next, forceReminders) } }.onFailure { error = "记录已保存，但提醒安排失败。可以重新编辑提醒时间。" }
                callback()
            } catch (failure: Exception) { error = if (failure is IllegalArgumentException) "${failure.message} 原有记录仍然保留。" else "保存失败，原有记录仍然保留。请检查设备剩余空间后重试。" }
            finally { busy = false }
        }
    }
    fun save(record: ThoughtRecord, callback: () -> Unit) {
        if (!storageHealthy) { error = "请先恢复本地记录，避免覆盖尚未读取的数据。"; return }
        val safe = record.copy(title = record.displayTitle(), updatedAt = System.currentTimeMillis(), reminderAt = if (record.reviewCompleted) null else record.reminderAt)
        change(records.filterNot { it.id == safe.id } + safe, callback = callback)
    }
    fun delete(record: ThoughtRecord, callback: () -> Unit) = change(records.filterNot { it.id == record.id }.map { if (it.sourceId == record.id) it.copy(sourceId = null, sourceTitle = record.title) else it }, callback = callback)
    fun restore(backup: Backup, callback: () -> Unit) =
        change(backup.records, forceReminders = true, nextPools = backup.restoredPools(pools)) {
            preview = null
            callback()
        }
}
