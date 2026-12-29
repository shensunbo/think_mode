package com.example.thinkingmode

import com.example.thinkingmode.together.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class TogetherTest {
    private val options = listOf("爬山", "看电影", "逛街", "喝咖啡")
    private val players = listOf("甲", "乙", "丙")
    private val setup = Setup(options = options, names = players)

    @Test fun poolEditingAndTemporaryExclusionsAreIndependent() {
        val pool = Pool("计划", parseOptions("爬山， 看电影\n逛街、喝咖啡,爬山\n"))
        assertTrue(pool.valid())
        assertEquals(options, pool.options)
        assertEquals(pool, Json.decodeFromString<Pool>(Json.encodeToString(pool)))
        val changed = setup.use(pool).toggle("爬山")
        assertFalse("爬山" in changed.included)
        assertEquals(options, changed.use(pool).included)
        assertEquals(options, changed.toggle("爬山").included)
        assertTrue(starters.all { it.valid() })
        assertFalse(pool.copy(options = listOf("重复", "重复")).valid())
        assertFalse(pool.copy(name = "").valid())
        assertFalse(pool.copy(options = List(21) { it.toString() }).valid())
    }

    @Test fun setupRejectsAmbiguousInputs() {
        for (invalid in listOf(setup.copy(names = listOf("甲")), setup.copy(names = listOf("乙", "乙")),
            setup.copy(options = listOf("A", "A")), setup.copy(excluded = options.drop(1).toSet()))) {
            assertThrows(IllegalArgumentException::class.java) { invalid.begin() }
        }
    }

    @Test fun eliminationPassesPhoneInOrderAndUndoesIncludingFinalStep() {
        val initial = setup.begin(Random(5))
        assertEquals(players.toSet(), (0..2).map { initial.playerAt(it) }.toSet())
        assertEquals(initial.playerAt(0), initial.playerAt(3))
        val after = initial.eliminate("喝咖啡")
        assertEquals(initial, after.undo())
        assertThrows(IllegalArgumentException::class.java) { after.eliminate("喝咖啡") }
        val beforeFinal = after.eliminate("爬山")
        val final = beforeFinal.eliminate("逛街")
        assertEquals(Stage.RESULT, final.stage)
        assertEquals(listOf("看电影"), final.remaining)
        assertEquals(beforeFinal, final.undo())
    }

    @Test fun ratingsRemainHiddenUntilEveryoneSubmitsAndReveals() {
        var round = setup.copy(method = Method.RATE).begin()
        players.forEachIndexed { i, _ ->
            assertEquals(Stage.PASS, round.stage)
            assertThrows(IllegalArgumentException::class.java) { round.results() }
            round = round.receive()
            assertThrows(IllegalArgumentException::class.java) { round.submit(listOf(1)) }
            assertThrows(IllegalArgumentException::class.java) { round.submit(listOf(-2, 5, 5, 5)) }
            assertThrows(IllegalArgumentException::class.java) { round.submit(listOf(11, 5, 5, 5)) }
            round = round.submit(List(4) { i })
            assertEquals(round, Json.decodeFromString<Round>(Json.encodeToString(round)))
        }
        assertEquals(Stage.REVEAL, round.stage)
        assertThrows(IllegalArgumentException::class.java) { round.results() }
        assertEquals(listOf(0, 1, 2), round.reveal().results().first().scores)
    }

    private fun rate(a: List<Int>, b: List<Int>) = Setup(options = options.take(a.size), method = Method.RATE)
        .begin().receive().submit(a).receive().submit(b).reveal().results()

    @Test fun scoreRulesUseEachPlayersOwnBestAndRetainTies() {
        val ratings = rate(listOf(10, 8, 3, 9), listOf(4, 7, 9, 6))
        assertEquals(listOf(5, 2, 7, 3), ratings.map { it.regret })
        assertEquals(listOf("看电影", "喝咖啡"), ratings.winners(Rule.TOTAL))
        assertEquals(listOf("看电影"), ratings.winners(Rule.REGRET))
        assertEquals(listOf("看电影"), ratings.winners(Rule.MINIMUM))
        val tradeoff = rate(listOf(10, 7), listOf(5, 7))
        assertEquals(listOf("爬山"), tradeoff.winners(Rule.TOTAL))
        assertEquals(listOf("看电影"), tradeoff.winners(Rule.MINIMUM))
    }

    @Test fun vetoIsDistinctFromZeroAndMayRuleOutEverything() {
        Rule.entries.forEach { rule ->
            assertEquals(listOf("看电影"), rate(listOf(10, 0), listOf(VETO, 0)).winners(rule))
            assertTrue(rate(listOf(VETO, 0), listOf(10, VETO)).winners(rule).isEmpty())
            assertEquals(options.take(2), rate(listOf(0, 0), listOf(0, 0)).winners(rule))
        }
    }

    @Test fun randomPicksOnlyActiveOptionsAndDoesNotReRollOnRestore() {
        val random = Random(17)
        var round = setup.toggle("爬山").copy(method = Method.DRAW).begin(random)
        val picks = mutableSetOf<String>()
        repeat(500) {
            assertEquals(it + 1, round.drawNumber)
            picks.add(round.drawn!!)
            assertEquals(Stage.RESULT, round.stage)
            round = round.drawAgain(random)
        }
        assertEquals(options.drop(1).toSet(), picks)
        assertEquals(round, Json.decodeFromString<Round>(Json.encodeToString(round)))
    }

    @Test fun fullRoundFitsInSmallSavedState() {
        val large = setup.copy(method = Method.RATE, names = List(MAX_PEOPLE) { "参与人$it" },
            options = List(MAX_OPTIONS) { "选项$it" })
        var round = large.begin()
        repeat(MAX_PEOPLE) { round = round.receive().submit(List(MAX_OPTIONS) { it % 11 }) }
        assertEquals(MAX_OPTIONS, round.reveal().results().size)
        assertTrue(Json.encodeToString(round).toByteArray().size < 16000)
    }
}
