package com.example.thinkingmode.sync

import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.model.ThoughtRecord
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.concurrent.TimeUnit

const val REPOSITORY = "shensunbo/think_mode"
const val BRANCH = "master"
const val BACKUP_PATH = "data/thinking_mode/backup.enc"
private const val REPO_URL = "https://api.github.com/repos/$REPOSITORY"
private const val FILE_URL = "$REPO_URL/contents/$BACKUP_PATH"

class UploadPlan(
    val encrypted: ByteArray,
    val expectedSha: String?,
    val previousCount: Int?,
    val previousTime: Long?,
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
        url: String, token: String?, body: JsonObject? = null, raw: Boolean = false, allowAbsent: Boolean = false,
    ): ByteArray? {
        val request = Request.Builder().url(url)
            .header("Accept", if (raw) "application/vnd.github.raw+json" else "application/vnd.github.object+json")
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
            val limit = if (raw) BackupCipher.MAX_FILE else 2 * 1024 * 1024
            val bytes = response.body?.byteStream()?.readNBytes(limit + 1) ?: throw BackupFailure("GitHub 响应为空。")
            if (bytes.size > limit) throw BackupFailure("远端文件或响应过大，已停止读取。")
            return bytes
        }
    }

    private fun ByteArray.asObject() = Json.parseToJsonElement(decodeToString(throwOnInvalidSequence = true)).jsonObject

    private fun metadata(token: String?): String? {
        val file = request("$FILE_URL?ref=$BRANCH", token, allowAbsent = true)?.asObject() ?: return null
        val sha = file["sha"]?.jsonPrimitive?.content.orEmpty()
        if (file["type"]?.jsonPrimitive?.content != "file" ||
            file["path"]?.jsonPrimitive?.content != BACKUP_PATH ||
            !sha.matches(Regex("[0-9a-f]{40}")) ||
            file["size"]?.jsonPrimitive?.intOrNull !in 1..BackupCipher.MAX_FILE)
            throw BackupFailure("远端备份路径、大小或类型异常，已停止操作。")
        return sha
    }

    private fun download(sha: String, token: String?, password: CharArray): Backup {
        val data = request("$REPO_URL/git/blobs/$sha", token, raw = true)!!
        return BackupCipher.decrypt(data, password)
    }

    fun preview(token: String?, password: CharArray): Backup {
        val sha = metadata(token) ?: throw BackupFailure("远端还没有备份，或当前无权访问。")
        return download(sha, token, password)
    }

    /** Read and authenticate any existing snapshot before proposing its replacement. */
    fun prepare(token: String, password: CharArray, local: List<ThoughtRecord>): UploadPlan? {
        if (local.isEmpty()) throw BackupFailure("没有可备份的手记。")
        val sha = metadata(token)
        val previous = sha?.let { download(it, token, password) }
        if (previous?.records == local) return null
        return UploadPlan(BackupCipher.encrypt(local, password), sha, previous?.records?.size, previous?.exportedAt)
    }

    fun upload(token: String, plan: UploadPlan) {
        // GitHub rejects a stale blob SHA or a create if another device already created the file.
        val body = buildJsonObject {
            put("message", "Update encrypted journal backup")
            put("branch", BRANCH)
            put("content", Base64.getEncoder().encodeToString(plan.encrypted))
            plan.expectedSha?.let { put("sha", it) }
        }
        val response = request(FILE_URL, token, body)!!.asObject()
        if (response["content"]?.jsonObject?.get("path")?.jsonPrimitive?.content != BACKUP_PATH)
            throw BackupFailure("无法确认写入结果，请下载预览后再试。")
    }
}
