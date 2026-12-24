package com.example.thinkingmode

import com.example.thinkingmode.model.*
import com.example.thinkingmode.storage.RecordStore
import org.junit.Assert.*
import org.junit.Test

/** Risk-focused checks added after implementation; no UI or implementation-mirroring tests. */
class ModelValidationTest {
    private val criteria=listOf(Criterion("a", "时间", "60"), Criterion("b", "费用", "40"))
    @Test fun weightsAreNormalizedRegardlessOfTheirScale() {
        val scores=listOf(OptionScore(name="A", scores=mapOf("a" to "8", "b" to "4")))
        val matrix=DecisionMatrix(criteria, scores)
        assertEquals(6.4, matrix.results().single().second!!, 0.00001)
        assertEquals(6.4, matrix.copy(criteria=criteria.map {it.copy(weight=(it.weight.toDouble()/10).toString())}).results().single().second!!, 0.00001)
    }
    @Test fun zeroWeightDoesNotRequireScoreButZeroTotalDoesNotProduceScore() {
        val option=OptionScore(scores=mapOf("a" to "7"))
        assertEquals(7.0, DecisionMatrix(criteria.map {if(it.id == "b") it.copy(weight="0") else it}, listOf(option)).results().single().second!!, 0.00001)
        assertNull(DecisionMatrix(criteria.map {it.copy(weight="0")}, listOf(option)).results().single().second)
    }
    @Test fun missingInvalidAndOutOfRangeValuesDoNotProduceReferenceScores() {
        listOf("", "11", "-1", "NaN", "Infinity", "abc").forEach {invalid ->
            assertNull(DecisionMatrix(criteria, listOf(OptionScore(scores=mapOf("a" to "8", "b" to invalid)))).results().single().second)
        }
        listOf("", "-1", "NaN", "Infinity", "..").forEach {invalid ->
            assertNull(DecisionMatrix(criteria.map {if(it.id == "b") it.copy(weight=invalid) else it}, listOf(OptionScore(scores=mapOf("a" to "8", "b" to "4")))).results().single().second)
        }
    }
    @Test fun backupRoundTripPreservesTextMatrixRelationsReviewAndReminder() {
        val source=Templates.example("matrix")
        val review=Templates.create("review", source).copy(title="复盘", fields=mapOf("event" to "文本\n第二行 😀"), reminderAt=System.currentTimeMillis()+86400000)
        val completed=Templates.example("review").copy(reviewCompleted=true)
        val original=listOf(source, review, completed)
        assertEquals(original, RecordStore.decode(RecordStore.encode(original)))
    }
    @Test fun requiredBackupStructureAndFutureVersionsAreRejected() {
        listOf("{}", "[]", "{\"formatVersion\":1}", "{\"records\":[]}", "{\"formatVersion\":2,\"records\":[]}", "not json").forEach {bad -> rejected {RecordStore.decode(bad)} }
        assertTrue(RecordStore.decode("{\"formatVersion\":1,\"records\":[]}").isEmpty())
    }
    @Test fun duplicateIdsBrokenSourceAndWrongMatrixStructureAreRejected() {
        val source=Templates.example("pros_cons")
        rejected {RecordStore.decode(RecordStore.encode(listOf(source, source)))}
        rejected {RecordStore.decode(RecordStore.encode(listOf(Templates.create("review", source))))}
        rejected {RecordStore.decode(RecordStore.encode(listOf(source.copy(matrix=DecisionMatrix()))))}
        rejected {RecordStore.decode(RecordStore.encode(listOf(Templates.create("matrix").copy(matrix=null))))}
    }
    @Test fun detachedReviewAndIncompleteDraftSurviveBackup() {
        val review=Templates.create("review").copy(sourceTitle="已删除的来源")
        val draft=Templates.create("matrix").copy(matrix=DecisionMatrix(criteria=listOf(Criterion(weight="."))))
        assertEquals(listOf(review, draft), RecordStore.decode(RecordStore.encode(listOf(review,draft))))
    }
    private fun rejected(action: () -> Unit) {
        try {action(); fail("Expected invalid backup to be rejected")} catch (_: IllegalArgumentException) { }
    }
}
