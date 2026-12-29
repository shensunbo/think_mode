package com.example.thinkingmode.together

import kotlinx.serialization.Serializable
import java.util.UUID

const val MAX_FAVORITES = 32
const val MAX_HISTORY = 1000

@Serializable
data class Position(
    val proposal: String = "",
    val need: String = "",
    val limit: String = "",
    val flexible: String = "",
) {
    fun valid() = proposal.isNotBlank() && need.isNotBlank() &&
        listOf(proposal, need, limit, flexible).all { it.length <= 200 }
}

@Serializable
data class Experience(
    val expected: Int? = null,
    val actual: Int? = null,
    val again: Boolean? = null,
) {
    val difference get() = actual?.let { result -> expected?.let { result - it } }
    fun valid() = listOfNotNull(expected, actual).all { it in 0..10 }
}

@Serializable
data class DecisionEntry(
    val id: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val round: Round,
    val answer: String,
    val rule: Rule? = null,
    val experiences: List<Experience>,
    val summary: String = "",
    val reviewedAt: Long? = null,
) {
    val setup get() = round.setup
    val decider get() = if (setup.method == Method.ROTATE) round.playerAt(round.passes) else null
    fun review(values: List<Experience>, text: String): DecisionEntry {
        require(values.size == setup.names.size && values.all { it.valid() && it.actual != null })
        require(values.map { it.expected } == experiences.map { it.expected })
        require(text.length <= 1000)
        return copy(experiences = values, summary = text.trim(), reviewedAt = System.currentTimeMillis())
    }
}

fun Round.entry(answer: String, rule: Rule? = null): DecisionEntry {
    require(stage == Stage.RESULT && answer.isNotBlank())
    val predicted = when (setup.method) {
        Method.RATE -> {
            require(rule != null)
            val result = results().single { it.option == answer }
            require(!result.rejected)
            result.scores.map { Experience(expected = it) }
        }
        else -> {
            require(answer == when (setup.method) {
                Method.ELIMINATE -> remaining.single()
                Method.DRAW -> drawn
                else -> agreed
            })
            setup.names.map { Experience() }
        }
    }
    return DecisionEntry(round = this, answer = answer, rule = rule, experiences = predicted)
}

data class Rotation(val last: String?, val nextIndex: Int, val counts: Map<String, Int>, val order: List<String>)

/** History is newest first. Preserve the original cycle even if the same group is entered in another order. */
fun Setup.rotation(history: List<DecisionEntry>): Rotation {
    val group = names.toSet()
    val relevant = history.filter {
        it.decider != null && it.setup.question.trim() == question.trim() && it.setup.names.toSet() == group
    }
    val last = relevant.firstOrNull()?.decider
    val order = relevant.firstOrNull()?.round?.cycle?.takeIf { it.isNotEmpty() } ?: names
    val next = order[(order.indexOf(last) + 1) % order.size]
    return Rotation(last, names.indexOf(next), relevant.mapNotNull { it.decider }.groupingBy { it }.eachCount(), order)
}

@Serializable
data class DecisionBook(
    val favorites: List<String> = emptyList(),
    val history: List<DecisionEntry> = emptyList(),
) {
    fun save(entry: DecisionEntry): DecisionBook {
        require(entry.experiences.size == entry.setup.names.size && entry.experiences.all { it.valid() })
        val index = history.indexOfFirst { it.id == entry.id }
        if (index >= 0) return copy(history = history.map { if (it.id == entry.id) entry else it })
        require(history.size < MAX_HISTORY) { "历史已达 $MAX_HISTORY 条，请先删除不需要的记录。" }
        return copy(history = listOf(entry) + history)
    }

    fun remove(id: String) = copy(history = history.filterNot { it.id == id })

    fun withFavorites(names: List<String>): DecisionBook {
        require(names.size <= MAX_FAVORITES && names.distinct().size == names.size &&
            names.all { it.isNotBlank() && it.length <= 12 })
        return copy(favorites = names)
    }
}
