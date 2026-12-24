package com.example.thinkingmode

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.reminder.Reminders
import com.example.thinkingmode.storage.RecordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ThoughtViewModel(application: Application) : AndroidViewModel(application) {
    private val store = RecordStore(application)
    var records by mutableStateOf<List<ThoughtRecord>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    var storageHealthy by mutableStateOf(true); private set
    init { reload() }
    fun reload() {
        viewModelScope.launch {
            busy = true
            try { records = withContext(Dispatchers.IO) { store.load() }; storageHealthy = true; Reminders.replace(getApplication(), emptyList(), records) }
            catch (_: Exception) { storageHealthy = false; error = "本地记录未能读取，原文件已保留。请重试或从有效备份恢复。" }
            loaded = true; busy = false
        }
    }
    private fun change(next: List<ThoughtRecord>, forceReminders: Boolean = false, callback: () -> Unit = {}) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { store.write(next) }
                val previous = records; records = next; storageHealthy = true
                runCatching { Reminders.replace(getApplication(), previous, next, forceReminders) }.onFailure { error = "记录已保存，但提醒安排失败。可以重新编辑提醒时间。" }
                callback()
            } catch (failure: Exception) { error = if (failure is IllegalArgumentException) "${failure.message} 原有记录仍然保留。" else "保存失败，原有记录仍然保留。请检查设备剩余空间后重试。" }
            finally { busy = false }
        }
    }
    fun save(record: ThoughtRecord, callback: () -> Unit) {
        if (!storageHealthy) { error = "请先恢复本地记录，避免覆盖尚未读取的数据。"; return }
        val safe = record.copy(title = record.title.trim().ifBlank { "未命名${com.example.thinkingmode.model.Templates.get(record.templateId).title}" }, updatedAt = System.currentTimeMillis(), reminderAt = if (record.reviewCompleted) null else record.reminderAt)
        change(records.filterNot { it.id == safe.id } + safe, callback = callback)
    }
    fun delete(record: ThoughtRecord, callback: () -> Unit) = change(records.filterNot { it.id == record.id }.map { if (it.sourceId == record.id) it.copy(sourceId = null, sourceTitle = record.title) else it }, callback = callback)
    fun restore(records: List<ThoughtRecord>, callback: () -> Unit) = change(records, forceReminders = true, callback = callback)
}
