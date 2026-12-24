package com.example.thinkingmode

import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.storage.RecordStore
import com.example.thinkingmode.sync.*
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class RemoteBackupTest {
    private val notes = listOf(Templates.example("matrix"), Templates.example("nvc"))
    private val password get() = "本地测试用密码-only-for-tests".toCharArray()
    private val sha = "a".repeat(40)
    private val path = "/repos/$REPOSITORY/contents/$BACKUP_PATH"
    private val snapshot by lazy { BackupCipher.encrypt(notes, password) }
    private val metadata get() = """{"type":"file","path":"$BACKUP_PATH","sha":"$sha","size":${snapshot.size}}"""
    private val ok = """{"content":{"path":"$BACKUP_PATH"}}"""
    private val fakeToken = "not-a-real-token"

    private fun service(mock: (Request) -> Pair<Int, ByteArray>): GithubBackup {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertTrue(request.url.isHttps)
            assertEquals("api.github.com", request.url.host)
            val (code, bytes) = mock(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(code).message("mock").body(bytes.toResponseBody()).build()
        }.build()
        return GithubBackup(client)
    }

    private fun uploadBody(request: Request): JsonObject {
        assertEquals("PUT", request.method)
        assertEquals(path, request.url.encodedPath)
        val buffer = Buffer()
        request.body!!.writeTo(buffer)
        return Json.parseToJsonElement(buffer.readUtf8()).jsonObject
    }

    @Test fun encryptedRoundTripUsesFreshRandomnessAndAuthenticatesContents() {
        assertFalse(snapshot.contentEquals(BackupCipher.encrypt(notes, password)))
        assertEquals(notes, BackupCipher.decrypt(snapshot, password).records)
        assertThrows(BackupFailure::class.java) { BackupCipher.decrypt(snapshot, "wrong-password".toCharArray()) }
        val damaged = snapshot.clone()
        damaged[damaged.lastIndex] = (damaged.last().toInt() xor 1).toByte()
        assertThrows(BackupFailure::class.java) { BackupCipher.decrypt(damaged, password) }
    }

    @Test fun firstUploadOnlySendsEncryptedBytesToTheBackupFile() {
        var calls = 0
        val remote = service { request ->
            calls++
            assertEquals("Bearer $fakeToken", request.header("Authorization"))
            if (request.method == "GET") {
                assertEquals("$path?ref=master", request.url.encodedPath + "?" + request.url.encodedQuery)
                404 to ByteArray(0)
            } else {
                val body = uploadBody(request)
                assertFalse(body.containsKey("sha"))
                assertEquals(BRANCH, body.getValue("branch").jsonPrimitive.content)
                val file = Base64.getDecoder().decode(body.getValue("content").jsonPrimitive.content)
                assertFalse(file.decodeToString().contains(notes.first().title))
                assertEquals(notes, BackupCipher.decrypt(file, password).records)
                201 to ok.toByteArray()
            }
        }
        val plan = remote.prepare(fakeToken, password, notes)!!
        assertEquals(1, calls)
        remote.upload(fakeToken, plan)
        assertEquals(2, calls)
    }

    @Test fun unchangedSnapshotNeedsNoWriteAndPreviewUsesExactBlob() {
        val remote = service { request ->
            assertEquals("GET", request.method)
            if (request.url.encodedPath == path) 200 to metadata.toByteArray()
            else {
                assertEquals("/repos/$REPOSITORY/git/blobs/$sha", request.url.encodedPath)
                assertEquals("application/vnd.github.raw+json", request.header("Accept"))
                200 to snapshot
            }
        }
        assertNull(remote.prepare(fakeToken, password, notes))
        assertEquals(notes, remote.preview(null, password).records)
        assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, "wrong-password".toCharArray(), notes) }
    }

    @Test fun changedFileIsNeverBlindlyRetried() {
        var writes = 0
        val remote = service { request ->
            when {
                request.method == "PUT" -> {
                    writes++
                    assertEquals(sha, uploadBody(request).getValue("sha").jsonPrimitive.content)
                    409 to ByteArray(0)
                }
                request.url.encodedPath == path -> 200 to metadata.toByteArray()
                else -> 200 to snapshot
            }
        }
        val plan = remote.prepare(fakeToken, password, notes.take(1))!!
        assertEquals(notes.size, plan.previousCount)
        assertThrows(BackupFailure::class.java) { remote.upload(fakeToken, plan) }
        assertEquals(1, writes)
    }

    @Test fun rejectionDoesNotExposeCredentialsOrStartUploads() {
        var calls = 0
        val remote = service { request ->
            calls++
            assertEquals("GET", request.method)
            401 to fakeToken.toByteArray()
        }
        assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, password, emptyList()) }
        val error = assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, password, notes) }
        assertFalse(error.message.orEmpty().contains(fakeToken))
        assertEquals(1, calls)
    }

    @Test fun refuseOversizeAndTruncatedFilesBeforeDecryption() {
        assertThrows(BackupFailure::class.java) { BackupCipher.decrypt(ByteArray(3), password) }
        assertThrows(BackupFailure::class.java) { BackupCipher.decrypt(ByteArray(BackupCipher.MAX_FILE + 1), password) }
        val remote = service { 200 to """{"type":"file","path":"$BACKUP_PATH","sha":"$sha","size":9000000}""".toByteArray() }
        assertThrows(BackupFailure::class.java) { remote.preview(null, password) }
        assertEquals(RecordStore.MAX_BACKUP_BYTES + 48, BackupCipher.MAX_FILE)
    }
}
