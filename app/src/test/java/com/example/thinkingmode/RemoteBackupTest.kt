package com.example.thinkingmode

import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.together.Pool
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
    private val sha = "a".repeat(40)
    private val path = "/repos/$REPOSITORY/contents/$BACKUP_PATH"
    private val snapshot by lazy { RecordStore.encode(notes).toByteArray() }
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

    @Test fun noJsonDoesNotAutomaticallyDownloadTheLegacyBackup() {
        val remote = service { request ->
            assertEquals("GET", request.method)
            assertNull(request.header("Authorization"))
            assertEquals("/repos/$REPOSITORY/contents/data/thinking_mode/backup.json", request.url.encodedPath)
            404 to ByteArray(0)
        }
        assertNull(remote.preview())
    }

    @Test fun legacyPreviewIsReadOnlyAndSeparateFromNewUploads() {
        // Synthetic 0.3.0 fixture containing an empty journal.
        val fixture = Base64.getDecoder().decode("VE0wMXNhbXBsZS1zYWx0LTAwMDFzYW1wbGUtaXYtMDE=") +
            Base64.getDecoder().decode("7EsZqsaVKjEfJu6RbArvytItoqvmzpAmG8Wd4sc07r+HbvLCWGV4hqv1IcghNoIXIJrOSfG4N8bmRhFibd0H7g==")
        val remote = service { request ->
            assertEquals("GET", request.method)
            assertNull(request.header("Authorization"))
            if (request.url.encodedPath.endsWith("/backup.enc")) {
                200 to metadata.replace("backup.json", "backup.enc").replace(snapshot.size.toString(), fixture.size.toString()).toByteArray()
            } else {
                assertEquals("/repos/$REPOSITORY/git/blobs/$sha", request.url.encodedPath)
                200 to fixture
            }
        }
        assertEquals(42L, remote.previewLegacy("test-fixture-only".toCharArray()).exportedAt)
        assertThrows(BackupFailure::class.java) { remote.previewLegacy("incorrect-test-value".toCharArray()) }
    }

    @Test fun firstUploadProducesReadableLocalFormatWithoutCredentials() {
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
                assertEquals("data/thinking_mode/backup.json", BACKUP_PATH)
                val json = file.decodeToString()
                assertTrue(json.contains(notes.first().title))
                assertFalse(json.contains(fakeToken))
                assertEquals(notes, RecordStore.decode(json))
                201 to ok.toByteArray()
            }
        }
        val plan = remote.prepare(fakeToken, notes)!!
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
        assertNull(remote.prepare(fakeToken, notes))
        assertEquals(notes, remote.preview()!!.records)
    }

    @Test fun poolChangeAloneTriggersUploadAndCanBePreviewed() {
        val pools = listOf(Pool("周末", listOf("散步", "露营")))
        var saved = snapshot
        val remote = service { request ->
            when {
                request.method == "PUT" -> {
                    val body = uploadBody(request)
                    assertEquals(sha, body.getValue("sha").jsonPrimitive.content)
                    saved = Base64.getDecoder().decode(body.getValue("content").jsonPrimitive.content)
                    assertFalse(saved.decodeToString().contains("favorites"))
                    assertFalse(saved.decodeToString().contains("ballots"))
                    200 to ok.toByteArray()
                }
                request.url.encodedPath == path -> 200 to metadata.toByteArray()
                else -> 200 to saved
            }
        }
        val plan = remote.prepare(fakeToken, notes, pools)!!
        remote.upload(fakeToken, plan)
        assertEquals(pools, remote.preview()!!.pools)
        assertNull(remote.prepare(fakeToken, notes, pools))
        assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, emptyList(), pools) }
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
        val plan = remote.prepare(fakeToken, notes.take(1))!!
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
        assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, emptyList()) }
        val error = assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, notes) }
        assertFalse(error.message.orEmpty().contains(fakeToken))
        assertEquals(1, calls)
    }

    @Test fun rejectOversizedAndInvalidJsonBeforePreviewOrOverwrite() {
        val oversized = service { 200 to metadata.replace(snapshot.size.toString(), "9000000").toByteArray() }
        assertThrows(BackupFailure::class.java) { oversized.preview() }
        for (data in listOf("broken".toByteArray(), byteArrayOf(-1), snapshot.copyOf(32),
            """{"formatVersion":2,"records":[]}""".toByteArray())) {
            val remote = service { request ->
                assertEquals("GET", request.method)
                200 to if (request.url.encodedPath == path) metadata.toByteArray() else data
            }
            assertThrows(BackupFailure::class.java) { remote.preview() }
            assertThrows(BackupFailure::class.java) { remote.prepare(fakeToken, notes) }
        }
    }
}
