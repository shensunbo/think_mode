package com.example.thinkingmode.together

import kotlinx.serialization.Serializable
import kotlin.random.Random

const val MAX_PEOPLE = 8
const val MAX_OPTIONS = 20
const val MAX_POOLS = 24
const val VETO = -1

enum class Method(val title: String, val description: String) {
    ELIMINATE("轮流淘汰", "随机选先手，每次排除一项"),
    RATE("独立评分", "轮流打分，最后一起揭晓"),
    ROTATE("轮流决策", "记住上次谁做主，按顺序轮换"),
    NEEDS("需求协商", "说出需求和底线，一起找方案"),
    DRAW("随机选择", "从入选项里等概率抽一个"),
}

enum class Rule(val metric: String, val title: String, val description: String) {
    TOTAL("总分", "总分最高", "把每个人的分数相加，越高越好。"),
    MINIMUM("最低分", "最低分最高", "比较每项的最低分，优先照顾打分最低的人。"),
    REGRET("最大遗憾", "最大遗憾最小", "每人用自己给出的最高分减去该项得分。取其中最大的差值，越小越好。"),
}

@Serializable
data class Pool(val name: String, val options: List<String>) {
    fun valid() = name.isNotBlank() && name.length <= 32 && options.size in 2..MAX_OPTIONS &&
        options.all { it.isNotBlank() && it.length <= 32 } && options.distinct().size == options.size
}

val starters = listOf(
    Pool("今天吃什么？", listOf("火锅", "烧烤", "日料", "粤菜", "湘菜", "烤肉")),
    Pool("周末做什么？", listOf("爬山", "打羽毛球", "看电影", "逛街", "公园散步", "在家休息")),
    Pool("去哪儿约会？", listOf("咖啡馆", "看展", "野餐", "手工体验", "骑行", "逛书店")),
    Pool("朋友聚会玩什么？", listOf("桌游", "唱歌", "聚餐", "密室逃脱", "保龄球")),
    Pool("在家做什么？", listOf("看剧", "做饭", "拼图", "读书", "一起运动")),
)

fun parseOptions(input: String) = input.split('\n', '，', ',', '、')
    .map { it.trim() }.filter { it.isNotEmpty() }.distinct()

@Serializable
data class Setup(
    val question: String = starters.first().name,
    val options: List<String> = starters.first().options,
    val excluded: Set<String> = emptySet(),
    val method: Method = Method.ELIMINATE,
    val names: List<String> = listOf("玩家 1", "玩家 2"),
) {
    val included get() = options.filterNot { it in excluded }

    fun use(pool: Pool) = copy(question = pool.name, options = pool.options, excluded = emptySet())

    fun toggle(option: String) = copy(excluded = if (option in excluded) excluded - option else excluded + option)

    fun begin(random: Random = Random.Default, history: List<DecisionEntry> = emptyList()): Round {
        val choices = included
        require(choices.size <= MAX_OPTIONS && choices.distinct().size == choices.size)
        require(choices.size >= 2 || method == Method.NEEDS || method == Method.ROTATE)
        require(names.size in 2..MAX_PEOPLE && names.distinct().size == names.size)
        return when (method) {
            Method.ELIMINATE -> Round(this, Stage.ELIMINATE, first = random.nextInt(names.size))
            Method.RATE, Method.NEEDS -> Round(this, Stage.PASS)
            Method.ROTATE -> {
                val rotation = rotation(history)
                Round(this, Stage.CHOOSE, first = rotation.nextIndex, cycle = rotation.order)
            }
            Method.DRAW -> Round(this, Stage.RESULT, drawn = choices.random(random))
        }
    }
}

enum class Stage { ELIMINATE, PASS, RATE, NEEDS, REVEAL, CHOOSE, RESULT }

@Serializable
data class Round(
    val setup: Setup,
    val stage: Stage,
    val first: Int = 0,
    val removed: List<String> = emptyList(),
    val ballots: List<List<Int>> = emptyList(),
    val needs: List<Position> = emptyList(),
    val agreed: String? = null,
    val passes: Int = 0,
    val cycle: List<String> = emptyList(),
    val drawn: String? = null,
    val drawNumber: Int = 1,
) {
    val remaining get() = setup.included - removed.toSet()
    fun playerAt(turn: Int): String {
        val order = cycle.ifEmpty { setup.names }
        val start = if (cycle.isEmpty()) first else order.indexOf(setup.names[first])
        return order[(start + turn) % order.size]
    }

    fun eliminate(option: String): Round {
        require(stage == Stage.ELIMINATE && option in remaining)
        return copy(removed = removed + option, stage = if (remaining.size == 2) Stage.RESULT else Stage.ELIMINATE)
    }

    fun undo(): Round {
        require(removed.isNotEmpty())
        return copy(removed = removed.dropLast(1), stage = Stage.ELIMINATE)
    }

    fun receive(): Round {
        require(stage == Stage.PASS)
        return copy(stage = if (setup.method == Method.NEEDS) Stage.NEEDS else Stage.RATE)
    }

    fun submit(scores: List<Int>): Round {
        require(stage == Stage.RATE && scores.size == setup.included.size && scores.all { it in VETO..10 })
        val next = ballots + listOf(scores.toList())
        return copy(ballots = next, stage = if (next.size == setup.names.size) Stage.REVEAL else Stage.PASS)
    }

    fun share(position: Position): Round {
        require(stage == Stage.NEEDS && position.valid())
        val next = needs + position
        return copy(needs = next, stage = if (next.size == setup.names.size) Stage.REVEAL else Stage.PASS)
    }

    fun passTurn(): Round {
        require(stage == Stage.CHOOSE && setup.method == Method.ROTATE)
        return copy(passes = passes + 1)
    }

    fun agree(choice: String): Round {
        require(stage == Stage.CHOOSE && choice.isNotBlank() && choice.length <= 200)
        return copy(stage = Stage.RESULT, agreed = choice.trim())
    }

    fun reveal(): Round {
        require(stage == Stage.REVEAL)
        return copy(stage = if (setup.method == Method.NEEDS) Stage.CHOOSE else Stage.RESULT)
    }

    fun drawAgain(random: Random = Random.Default): Round {
        require(drawn != null)
        return copy(drawn = setup.included.random(random), drawNumber = drawNumber + 1)
    }

    fun results(): List<Rating> {
        require(stage == Stage.RESULT && setup.method == Method.RATE)
        val best = ballots.map { it.max() }
        return setup.included.mapIndexed { index, label ->
            val scores = ballots.map { it[index] }
            Rating(label, scores, scores.indices.maxOf { best[it] - scores[it] })
        }
    }
}

data class Rating(val option: String, val scores: List<Int>, val regret: Int) {
    val rejected get() = VETO in scores
    fun value(rule: Rule): Int = when (rule) {
        Rule.TOTAL -> scores.sum()
        Rule.MINIMUM -> scores.min()
        Rule.REGRET -> regret
    }
}

fun List<Rating>.winners(rule: Rule): List<String> {
    val valid = filterNot { it.rejected }
    if (valid.isEmpty()) return emptyList()
    val best = if (rule == Rule.REGRET) valid.minOf { it.value(rule) } else valid.maxOf { it.value(rule) }
    return valid.filter { it.value(rule) == best }.map { it.option }
}
