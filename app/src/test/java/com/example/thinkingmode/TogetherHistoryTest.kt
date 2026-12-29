package com.example.thinkingmode

import com.example.thinkingmode.model.Templates
import com.example.thinkingmode.storage.RecordStore
import com.example.thinkingmode.together.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class TogetherHistoryTest {
    private val group = listOf("小红", "小蓝", "小绿")
    private val rotation = Setup(method = Method.ROTATE, names = group)
    private val pool = Pool("周末", listOf("散步", "打球"))

    @Test fun turnsAreIndependentByQuestionAndGroupAndOnlySavedDecisionsAdvance() {
        val firstRound = rotation.begin()
        val first = firstRound.agree("火锅").entry("火锅")
        assertEquals(group.first(), first.decider)
        val list = listOf(first)
        assertEquals(1, rotation.rotation(list).nextIndex)
        assertEquals(0, rotation.copy(question = "周末？").rotation(list).nextIndex)
        assertEquals(0, rotation.copy(names = group.dropLast(1)).rotation(list).nextIndex)
        assertEquals(1, rotation.begin(history = list).first)
        val next = rotation.begin(history = list).passTurn().agree("日料").entry("日料")
        assertEquals(group.last(), next.decider)
        assertEquals(0, rotation.rotation(listOf(next, first)).nextIndex)
        assertEquals(mapOf("小绿" to 1, "小红" to 1), rotation.rotation(listOf(next, first)).counts)
        assertEquals("小蓝", rotation.copy(names = listOf("小蓝", "小红", "小绿")).let { it.names[it.rotation(list).nextIndex] })
    }

    @Test fun needsArePrivateUntilAllPositionsAreSubmittedAndNewPlansAreAllowed() {
        val start = Setup(method = Method.NEEDS).begin().receive()
        assertThrows(IllegalArgumentException::class.java) { start.share(Position()) }
        val waiting = start.share(Position("爬山", "放松", "不闷在家", "不一定爬山"))
        assertEquals(Stage.PASS, waiting.stage)
        assertThrows(IllegalArgumentException::class.java) { waiting.reveal() }
        val discussion = waiting.receive().share(Position("休息", "睡够", "不早起")).reveal()
        assertEquals(Stage.CHOOSE, discussion.stage)
        assertEquals(2, discussion.needs.size)
        val entry = discussion.agree("下午散步").entry("下午散步")
        assertEquals("不早起", entry.round.needs.last().limit)
    }

    @Test fun favoriteRemovalDoesNotRewriteHistoryAndReviewDoesNotReorderTurns() {
        val a = rotation.begin().agree("A").entry("A")
        val b = rotation.begin(history = listOf(a)).agree("B").entry("B")
        val book = DecisionBook().withFavorites(group).save(a).save(b).withFavorites(emptyList())
        val review = a.review(group.map { Experience(actual = 0, again = false) }, "下次改时间")
        val updated = book.save(review)
        assertEquals(listOf(b, review), updated.history)
        assertEquals(group, updated.history.last().setup.names)
        assertEquals(2, rotation.rotation(updated.history).nextIndex)
        assertEquals(1, rotation.rotation(updated.remove(b.id).history).nextIndex)
        assertEquals(updated, Json.decodeFromString<DecisionBook>(Json.encodeToString(updated)))
        assertThrows(IllegalArgumentException::class.java) { book.withFavorites(listOf("甲", "甲")) }
    }

    @Test fun ratingsPrefillForecastAndCannotBeChangedDuringReview() {
        val round = Setup(method = Method.RATE, options = pool.options).begin()
            .receive().submit(listOf(7, VETO)).receive().submit(listOf(9, 6)).reveal()
        val entry = round.entry("散步", Rule.TOTAL)
        assertEquals(listOf(7, 9), entry.experiences.map { it.expected })
        val done = entry.review(listOf(Experience(7, 8, true), Experience(9, 5, false)), "累")
        assertEquals(listOf(1, -4), done.experiences.map { it.difference })
        assertNotNull(done.reviewedAt)
        assertThrows(IllegalArgumentException::class.java) { entry.review(entry.experiences, "") }
        assertThrows(IllegalArgumentException::class.java) { entry.review(listOf(Experience(8, 9), Experience(9, 5)), "") }
        assertThrows(IllegalArgumentException::class.java) { round.entry("打球", Rule.TOTAL) }
    }

    @Test fun existingModesKeepTheirProcessAndAnswers() {
        val chosen = Setup(method = Method.DRAW).begin().drawAgain()
        val draw = chosen.entry(chosen.drawn!!)
        val elimination = Setup(options = pool.options).begin().eliminate("散步").entry("打球")
        val book = DecisionBook().save(draw).save(elimination)
        assertEquals(listOf("散步"), book.history.first().round.removed)
        assertEquals(2, book.history.last().round.drawNumber)
        assertEquals(book, Json.decodeFromString<DecisionBook>(Json.encodeToString(book)))
    }

    @Test fun backupV1KeepsExistingPoolsV2RestoresExplicitPoolList() {
        val old = RecordStore.encode(listOf(Templates.example("note")))
        assertFalse(old.contains("\"pools\""))
        val original = RecordStore.parseBackup(old)
        val pools = listOf(pool)
        assertEquals(pools, original.restoredPools(pools))
        val new = RecordStore.parseBackup(RecordStore.encode(original.records, pools))
        assertEquals(2, new.formatVersion)
        assertEquals(pools, new.restoredPools(emptyList()))
        assertEquals(original.records, new.records)
        assertTrue(RecordStore.parseBackup(RecordStore.encode(original.records, emptyList())).restoredPools(pools).isEmpty())
        listOf(listOf(pool, pool), listOf(pool.copy(options = listOf("A", "A"))),
            List(MAX_POOLS + 1) { pool.copy(name = "池$it") }).forEach {
            assertThrows(IllegalArgumentException::class.java) { RecordStore.parseBackup(RecordStore.encode(emptyList(), it)) }
        }
    }
}
