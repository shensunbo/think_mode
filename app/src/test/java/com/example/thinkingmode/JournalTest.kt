package com.example.thinkingmode

import com.example.thinkingmode.model.*
import com.example.thinkingmode.storage.RecordStore
import org.junit.Assert.*
import org.junit.Test

class JournalTest {
    @Test fun eachModelHasCompleteExampleAndStableUniqueKeys() {
        val ids = Templates.all.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(setOf("note", "matrix", "pros_cons", "nvc", "first_principles", "review",
            "why", "horizons", "premortem"), ids.toSet())
        val examples = Templates.all.map { template ->
            val example = Templates.example(template.id)
            val keys = template.fields.map { it.key }
            assertEquals(keys.size, keys.distinct().size)
            assertEquals(keys.toSet(), example.fields.keys)
            assertTrue(example.fields.values.all { it.isNotBlank() })
            assertTrue(example.outcome().isNotBlank())
            example
        }
        assertEquals(examples, RecordStore.decode(RecordStore.encode(examples)))
    }

    @Test fun oldBackupCanStillBeEditedAndExported() {
        val old = """{"formatVersion":1,"records":[{"id":"old","templateId":"pros_cons",
            "title":"旧记录","fields":{"choice":"坐公交","tradeoffs":"时间"},"createdAt":1,"updatedAt":2}]}"""
        val saved = RecordStore.decode(old).single()
        assertEquals("坐公交", saved.outcome())
        val updated = saved.copy(title = "新标题")
        assertEquals(updated, RecordStore.decode(RecordStore.encode(listOf(updated))).single())
    }

    @Test fun reviewsStartFromTheRelevantAnswer() {
        Templates.all.filterNot { it.id == "review" }.forEach {
            val source = Templates.example(it.id)
            val review = Templates.create("review", source)
            assertEquals(source.id, review.sourceId)
            assertEquals(source.outcome(), review.fields["expectation"])
            assertFalse(review.reviewCompleted)
        }
    }

    @Test fun quickNotesHaveReadableTitlesAndPreviews() {
        val record = Templates.create("note").copy(fields = mapOf("text" to " 今天的灵感\n第二行"))
        assertEquals("今天的灵感", record.displayTitle())
        assertEquals("自选标题", record.copy(title = " 自选标题 ").displayTitle())
        assertEquals("未命名随手记", Templates.create("note").displayTitle())
        assertNull(record.copy(title = "一行", fields = mapOf("text" to "一行")).preview())
    }

    @Test fun searchFiltersSourcesScoresAndModels() {
        val matrix = Templates.example("matrix").copy(title = "Commute")
        val review = Templates.create("review", matrix).copy(fields = emptyMap())
        val records = listOf(matrix, review)
        assertEquals(listOf(matrix), records.searchRecords(" 骑行 "))
        assertEquals(listOf(matrix), records.searchRecords("费用", "matrix"))
        assertEquals(listOf(review), records.searchRecords("commute", completedReviews = false))
        assertTrue(records.searchRecords("费用", "nvc").isEmpty())
    }

    @Test fun pendingReviewsPrioritizeDueDatesAndKeepUndatedReviewsVisible() {
        val first = Templates.create("review").copy(reminderAt = 60, updatedAt = 10)
        val second = Templates.create("review").copy(reminderAt = 80, updatedAt = 20)
        val later = Templates.create("review").copy(updatedAt = 30)
        val done = Templates.create("review").copy(reviewCompleted = true)
        val records = listOf(later, second, done, Templates.example("note"), first)
        assertEquals(listOf(first, second, later), records.searchRecords("", completedReviews = false))
        assertEquals(listOf(done), records.searchRecords("", completedReviews = true))
    }

    @Test fun largeFiniteWeightDoesNotOverflowTheScore() {
        val matrix = DecisionMatrix(listOf(Criterion("a", "时间", "1e308")),
            listOf(OptionScore(scores = mapOf("a" to "9"))))
        assertEquals(9.0, matrix.results().single().second!!, 0.0)
    }

    @Test fun fullJournalCanBeReadRepeatedlyAndOverflowIsRejected() {
        val records = List(5000) { Templates.create("note").copy(title = "手记$it") }
        val encoded = RecordStore.encode(records)
        repeat(3) { assertEquals(records, RecordStore.decode(encoded)) }
        assertThrows(IllegalArgumentException::class.java) {
            RecordStore.decode(RecordStore.encode(records + Templates.create("note")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RecordStore.decode(" ".repeat(RecordStore.MAX_BACKUP_BYTES + 1))
        }
    }
}
