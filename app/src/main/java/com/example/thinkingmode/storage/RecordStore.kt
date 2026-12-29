package com.example.thinkingmode.storage

import android.content.Context
import android.util.AtomicFile
import com.example.thinkingmode.together.*
import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.model.ThoughtRecord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class RecordStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "thought_records.json"))
    private val oldPools = PoolStore(context)
    private val safety = AtomicFile(File(context.filesDir, "before_restore.json"))
    companion object {
        const val MAX_BACKUP_BYTES = 8 * 1024 * 1024
        val json = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = false }
        fun encode(records: List<ThoughtRecord>, pools: List<Pool>? = null): String =
            json.encodeToString(Backup(formatVersion = if (pools == null) 1 else 2, records = records, pools = pools))
        fun decode(text: String): List<ThoughtRecord> = parseBackup(text).records
        fun parseBackup(text: String): Backup {
            require(text.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) { "备份超过 8 MB，暂时无法导入。" }
            val backup = try { json.decodeFromString<Backup>(text) } catch (_: Exception) { throw IllegalArgumentException("文件不是有效的思考手记备份，或内容已损坏。") }
            require(backup.formatVersion == if (backup.pools == null) 1 else 2) { "备份版本与内容不匹配。" }
            backup.pools?.let { pools ->
                require(pools.size <= MAX_POOLS && pools.distinctBy { it.name }.size == pools.size &&
                    pools.all { it.valid() }) { "选项池数量、名称或内容无效。" }
            }
            require(backup.records.size <= 5000) { "备份记录超过 5000 条。" }
            val records = backup.records
            require(records.map { it.id }.distinct().size == records.size) { "备份含有重复记录编号。" }
            records.forEach { record ->
                require(record.id.isNotBlank() && record.id.length <= 100) { "备份记录编号无效。" }
                require(Templates.all.any { it.id == record.templateId }) { "备份包含尚不支持的模板。" }
                require(record.title.length <= 1000 && record.fields.size <= 100 && record.fields.all { it.key.length <= 100 && it.value.length <= 100000 }) { "备份字段过长或结构无效。" }
                require(record.createdAt > 0 && record.updatedAt > 0 && (record.reminderAt == null || record.reminderAt > 0)) { "备份时间无效。" }
                require(record.sourceId == null || (record.templateId == "review" && record.sourceId != record.id && records.any { it.id == record.sourceId })) { "备份中的来源关联无效。" }
                require(record.sourceTitle == null || record.sourceTitle.length <= 1000) { "备份来源标题过长。" }
                require(record.templateId == "review" || (!record.reviewCompleted && record.reminderAt == null)) { "非复盘记录含有复盘状态或提醒。" }
                require((record.templateId == "matrix") == (record.matrix != null)) { "备份矩阵结构不完整。" }
                record.matrix?.let { matrix ->
                    require(matrix.criteria.size in 1..30 && matrix.options.size in 1..30) { "矩阵最多支持 30 个标准和 30 个方案。" }
                    require(matrix.criteria.map { it.id }.distinct().size == matrix.criteria.size && matrix.options.map { it.id }.distinct().size == matrix.options.size) { "矩阵中含有重复编号。" }
                    require(matrix.criteria.all { it.id.isNotBlank() && it.id.length <= 100 && it.name.length <= 1000 && it.weight.length <= 32 }) { "矩阵标准无效。" }
                    require(matrix.options.all { o -> o.id.isNotBlank() && o.id.length <= 100 && o.name.length <= 1000 && o.scores.size <= 30 && o.scores.all { it.key in matrix.criteria.map { c -> c.id } && it.value.length <= 32 } }) { "矩阵评分结构无效。" }
                }
            }
            return backup
        }
    }

    private fun AtomicFile.exists() = baseFile.exists() || File(baseFile.path + ".bak").exists()

    private fun read(source: AtomicFile): Backup = source.openRead().use {
        val bytes = it.readNBytes(MAX_BACKUP_BYTES + 1)
        require(bytes.size <= MAX_BACKUP_BYTES) { "本地文件超过 8 MB。" }
        parseBackup(bytes.decodeToString(throwOnInvalidSequence = true))
    }

    @Synchronized fun load(): List<ThoughtRecord> = if (file.exists()) read(file).records else emptyList()
    @Synchronized fun snapshot(): Backup {
        val current = if (file.exists()) read(file) else Backup(1, records = emptyList())
        return if (current.pools != null) current else current.copy(formatVersion = 2, pools = oldPools.load())
    }
    @Synchronized fun previous(): Backup = read(safety)
    @Synchronized fun hasPrevious(): Boolean = safety.exists()

    @Synchronized fun write(records: List<ThoughtRecord>, pools: List<Pool>, restoring: Boolean = false) {
        val encoded = encode(records, pools)
        decode(encoded)
        if (restoring && file.exists()) {
            val current = file.openRead().use { it.readNBytes(MAX_BACKUP_BYTES + 1) }
            require(current.size <= MAX_BACKUP_BYTES) { "本地文件过大，未替换。" }
            val valid = runCatching { parseBackup(current.decodeToString(throwOnInvalidSequence = true)) }.getOrNull()
            if (valid == null) writeChecked(AtomicFile(File(file.baseFile.parentFile, "unreadable.json")), current)
            else {
                val previousPools = valid.pools ?: oldPools.load()
                if (valid.records.isNotEmpty() || previousPools.isNotEmpty()) {
                    val before = encode(valid.records, previousPools)
                    parseBackup(before)
                    writeChecked(safety, before.toByteArray())
                }
            }
        } else if (restoring) {
            val previousPools = oldPools.load()
            if (previousPools.isNotEmpty()) writeChecked(safety, encode(emptyList(), previousPools).toByteArray())
        }
        writeChecked(file, encoded.toByteArray())
    }

    private fun writeChecked(target: AtomicFile, encoded: ByteArray) {
        val stream = target.startWrite()
        try {
            stream.write(encoded)
            target.finishWrite(stream)
        } catch (error: Exception) {
            target.failWrite(stream)
            throw error
        }
        check(target.openRead().use { it.readNBytes(MAX_BACKUP_BYTES + 1) }.contentEquals(encoded))
    }
}
