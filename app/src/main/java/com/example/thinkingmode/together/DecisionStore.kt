package com.example.thinkingmode.together

import android.content.Context
import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** This local-only archive never enters the public journal backup. */
internal class DecisionStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "together_history.json"))
    private val limit = 8 * 1024 * 1024

    fun load(): DecisionBook {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return DecisionBook()
        val data = file.openRead().use { it.readNBytes(limit + 1) }
        require(data.size <= limit)
        val book = Json.decodeFromString<DecisionBook>(data.decodeToString(throwOnInvalidSequence = true))
        require(book.history.size <= MAX_HISTORY && book.history.distinctBy { it.id }.size == book.history.size)
        return book.withFavorites(book.favorites)
    }

    fun save(book: DecisionBook) {
        val bytes = Json.encodeToString(book).toByteArray()
        require(bytes.size <= limit) { "历史已达 8 MiB，请先清理不需要的记录。" }
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (failure: Exception) {
            file.failWrite(output)
            throw failure
        }
        check(file.openRead().use { it.readNBytes(limit + 1) }.contentEquals(bytes))
    }
}
