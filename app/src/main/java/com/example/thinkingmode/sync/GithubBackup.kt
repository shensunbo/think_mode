package com.example.thinkingmode.sync

import com.example.thinkingmode.together.Pool
import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.model.ThoughtRecord
import com.example.thinkingmode.storage.RecordStore
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.concurrent.TimeUnit

const val REPOSITORY = "shensunbo/think_mode"
const val BRANCH = "master"
const val BACKUP_PATH = "data/thinking_mode/backup.json"
private const val LEGACY_PATH = "data/thinking_mode/backup.enc"
private const val REPO_URL = "https://api.github.com/repos/$REPOSITORY"
private const val CONTENTS_URL = "$REPO_URL/contents"

class BackupFailure(message: String) : Exception(message)

class UploadPlan(
    val json: ByteArray,
    val expectedSha: String?,
    val previousCount: Int?,
    val previousTime: Long?,
    val previousPools: Int?,
)

class GithubBackup(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build(),
) {
    private fun request(
        url: String, token: String?, body: JsonObject? = null, rawLimit: Int? = null, allowAbsent: Boolean = false,
    ): ByteArray? {
        val request = Request.Builder().url(url)
            .header("Accept", when {
                rawLimit != null -> "application/vnd.github.raw+json"
                body != null -> "application/vnd.github+json"
                else -> "application/vnd.github.object+json"
            })
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("Cache-Control", "no-cache")
            .apply {
                if (token != null) header("Authorization", "Bearer $token")
                if (body != null) put(body.toString().toRequestBody("application/json".toMediaType()))
            }.build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404 && allowAbsent) return null
            if (!response.isSuccessful) throw BackupFailure(when (response.code) {
                401 -> "GitHub 令牌无效或已过期，请重新设置。"
                403, 429 -> "GitHub 拒绝访问，请检查令牌权限、分支保护或稍后再试。"
                404 -> "找不到仓库、分支或备份，请检查访问权限。"
                409, 422 -> "远端文件已变化或分支拒绝写入，请重新下载预览。"
                else -> "GitHub 请求失败（${response.code}），请稍后重试。"
            })
            val limit = rawLimit ?: (2 * 1024 * 1024)
            val bytes = response.body?.byteStream()?.readNBytes(limit + 1) ?: throw BackupFailure("GitHub 响应为空。")
            if (bytes.size > limit) throw BackupFailure("远端文件或响应过大，已停止读取。")
            return bytes
        }
    }

    private fun ByteArray.asObject() = Json.parseToJsonElement(decodeToString(throwOnInvalidSequence = true)).jsonObject

    private fun metadata(token: String?, path: String = BACKUP_PATH, limit: Int = RecordStore.MAX_BACKUP_BYTES): String? {
        val file = request("$CONTENTS_URL/$path?ref=$BRANCH", token, allowAbsent = true)?.asObject() ?: return null
        val sha = file["sha"]?.jsonPrimitive?.content.orEmpty()
        if (file["type"]?.jsonPrimitive?.content != "file" ||
            file["path"]?.jsonPrimitive?.content != path ||
            !sha.matches(Regex("[0-9a-f]{40}")) ||
            file["size"]?.jsonPrimitive?.intOrNull !in 1..limit)
            throw BackupFailure("远端备份路径、大小或类型异常，已停止操作。")
        return sha
    }

    private fun download(sha: String, token: String?): Backup {
        val data = request("$REPO_URL/git/blobs/$sha", token, rawLimit = RecordStore.MAX_BACKUP_BYTES)!!
        return try {
            RecordStore.parseBackup(data.decodeToString(throwOnInvalidSequence = true))
        } catch (_: Exception) {
            throw BackupFailure("远端 JSON 备份未通过校验，未修改任何数据。")
        }
    }

    // Public downloads also work if the device's write token has expired.
    fun preview(): Backup? = metadata(null)?.let { download(it, null) }

    fun previewLegacy(password: CharArray): Backup {
        val sha = metadata(null, LEGACY_PATH, LegacyBackup.MAX_FILE)
            ?: throw BackupFailure("没有找到旧版加密备份。")
        val bytes = request("$REPO_URL/git/blobs/$sha", null, rawLimit = LegacyBackup.MAX_FILE)!!
        return LegacyBackup.decrypt(bytes, password)
    }

    fun prepare(token: String, local: List<ThoughtRecord>, pools: List<Pool> = emptyList()): UploadPlan? {
        if (local.isEmpty() && pools.isEmpty()) throw BackupFailure("没有可备份的手记或选项池。")
        val sha = metadata(token)
        val previous = sha?.let { download(it, token) }
        if (previous?.records == local && previous.pools.orEmpty() == pools) return null
        if (local.isEmpty() && !previous?.records.isNullOrEmpty())
            throw BackupFailure("本机手记为空，已阻止覆盖远端手记。请先下载预览。")
        val json = RecordStore.encode(local, pools)
        RecordStore.decode(json)
        return UploadPlan(json.toByteArray(), sha, previous?.records?.size, previous?.exportedAt, previous?.pools?.size)
    }

    fun upload(token: String, plan: UploadPlan) {
        // GitHub rejects a stale blob SHA or a create if another device already created the file.
        val body = buildJsonObject {
            put("message", "Update journal JSON backup")
            put("branch", BRANCH)
            put("content", Base64.getEncoder().encodeToString(plan.json))
            plan.expectedSha?.let { put("sha", it) }
        }
        val response = request("$CONTENTS_URL/$BACKUP_PATH", token, body)!!.asObject()
        if (response["content"]?.jsonObject?.get("path")?.jsonPrimitive?.content != BACKUP_PATH)
            throw BackupFailure("无法确认写入结果，请下载预览后再试。")
    }
}
