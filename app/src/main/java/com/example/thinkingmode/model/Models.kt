package com.example.thinkingmode.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import com.example.thinkingmode.together.Pool
import java.util.UUID

@Serializable
data class Criterion(val id: String = UUID.randomUUID().toString(), val name: String = "", val weight: String = "")
@Serializable
data class OptionScore(val id: String = UUID.randomUUID().toString(), val name: String = "", val scores: Map<String, String> = emptyMap())
@Serializable
data class DecisionMatrix(val criteria: List<Criterion> = listOf(Criterion()), val options: List<OptionScore> = listOf(OptionScore(), OptionScore()))
@Serializable
data class ThoughtRecord(
    val id: String = UUID.randomUUID().toString(),
    val templateId: String,
    val title: String = "",
    val fields: Map<String, String> = emptyMap(),
    val matrix: DecisionMatrix? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val sourceId: String? = null,
    val sourceTitle: String? = null,
    val reviewCompleted: Boolean = false,
    val reminderAt: Long? = null,
)
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Backup(
    val formatVersion: Int,
    val exportedAt: Long = System.currentTimeMillis(),
    val records: List<ThoughtRecord>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pools: List<Pool>? = null,
) {
    fun restoredPools(local: List<Pool>) = pools ?: local
}

data class FieldDefinition(val key: String, val title: String, val hint: String)
data class ThoughtTemplate(val id: String, val title: String, val category: String, val outcomeKey: String, val description: String, val fields: List<FieldDefinition>)

/** Add a template and its stable field keys here. Persisted records retain those keys. */
object Templates {
    val all = listOf(
        ThoughtTemplate("pros_cons", "利弊分析", "决策", "choice", "权衡收益与代价", listOf(
            FieldDefinition("problem", "要做的决定", "我正在纠结什么？"),
            FieldDefinition("context", "背景与目标", "限制条件是什么？我最看重什么？"),
            FieldDefinition("options", "候选方案", "列出可行的选择，也可以包含暂不行动。"),
            FieldDefinition("tradeoffs", "各方案的利与弊", "逐个写下收益、代价和风险。"),
            FieldDefinition("choice", "最终选择与理由", "我决定怎么做？接受了哪些代价？"))),
        ThoughtTemplate("matrix", "加权决策矩阵", "决策", "choice", "给不同方案打分", listOf(
            FieldDefinition("problem", "决策问题", "这次需要选出什么？"),
            FieldDefinition("context", "背景与目标", "哪些约束与偏好会影响选择？"),
            FieldDefinition("choice", "最终选择与理由", "分数只是参考；写下自己的判断。"))),
        ThoughtTemplate("nvc", "非暴力沟通", "沟通", "request", "表达感受与请求", listOf(
            FieldDefinition("context", "沟通背景", "和谁沟通？发生了什么？"),
            FieldDefinition("observation", "客观观察", "只描述看见或听到的事实，避免评价。"),
            FieldDefinition("feeling", "我的感受", "我感到担心、失落，还是欣喜？"),
            FieldDefinition("need", "我的需要", "感受背后，什么需要还没有被满足？"),
            FieldDefinition("request", "具体请求", "希望对方何时做什么？让请求可以执行。"),
            FieldDefinition("actual", "事后实际沟通", "实际说了什么？对方如何回应？"))),
        ThoughtTemplate("first_principles", "第一性原理", "分析", "validation", "从事实重新推导", listOf(
            FieldDefinition("problem", "问题定义", "真正要解决的是什么？"),
            FieldDefinition("assumptions", "已有假设", "哪些只是习惯、经验或未经证实的说法？"),
            FieldDefinition("facts", "事实与依据", "确定知道什么？依据来自哪里？"),
            FieldDefinition("elements", "基本要素", "拆到不能再简化的关键因素。"),
            FieldDefinition("solution", "重新推导的方案", "从这些要素出发，可以怎么做？"),
            FieldDefinition("validation", "验证行动", "用什么小实验检验想法？"))),
        ThoughtTemplate("horizons", "10-10-10", "决策", "choice", "比较长短期影响", listOf(
            FieldDefinition("problem", "我在考虑的选择", "如果今天就做决定，我会怎么选？"),
            FieldDefinition("minutes", "10 分钟后", "当下最直接的感受和代价是什么？"),
            FieldDefinition("months", "10 个月后", "到时我的日常会发生什么变化？"),
            FieldDefinition("years", "10 年后", "回头看，我会在意什么？会后悔放弃什么？"),
            FieldDefinition("choice", "我的决定", "哪个影响最重要？我准备怎么做？"))),
        ThoughtTemplate("premortem", "失败预演", "决策", "action", "找出潜在风险", listOf(
            FieldDefinition("plan", "准备做的事", "写下目标、时间和成功标准。"),
            FieldDefinition("failure", "假设计划失败了", "想象已经到了截止日，最可能出了什么事？"),
            FieldDefinition("risks", "关键风险", "哪个原因既可能发生，又会影响结果？"),
            FieldDefinition("signal", "预警信号", "哪些迹象一出现，就需要调整计划？"),
            FieldDefinition("action", "预防与应对", "现在能做什么？出现信号时，备用方案是什么？"))),
        ThoughtTemplate("why", "五个为什么", "分析", "action", "追溯问题根源", listOf(
            FieldDefinition("problem", "发生了什么", "描述一次具体事件，先不判断责任。"),
            FieldDefinition("why1", "为什么会发生", "最直接的原因是什么？"),
            FieldDefinition("why2", "为什么有这个原因", "接着上一条追问，哪些事实支持这个解释？"),
            FieldDefinition("why3", "什么让它反复出现", "是信息、资源还是流程出了问题？"),
            FieldDefinition("why4", "为什么没能及时阻止", "原本可以在哪一步发现或避免？"),
            FieldDefinition("why5", "更深一层的原因", "还有其他解释吗？证据不足可以停在上一步。"),
            FieldDefinition("action", "验证与改进", "改变一个可控因素，如何观察问题有没有减少？"))),
        ThoughtTemplate("review", "期望与结果", "复盘", "learning", "对照预期和结果", listOf(
            FieldDefinition("event", "这次的事情", "发生了什么，或将要做什么？"),
            FieldDefinition("expectation", "事前期望", "原本希望得到什么结果？"),
            FieldDefinition("criteria", "达成标准", "怎样才算达到期望？"),
            FieldDefinition("actual", "事后实际结果", "实际发生了什么？尽量写具体事实。"),
            FieldDefinition("reason", "差异与原因", "期望和实际哪里不同？为什么？"),
            FieldDefinition("learning", "经验与收获", "什么值得保留，什么需要改变？"),
            FieldDefinition("next", "下一步行动", "接下来做什么，什么时候做？"))),
        ThoughtTemplate("note", "随手记", "随记", "text", "记下此刻的想法", listOf(
            FieldDefinition("text", "想法", "有什么想记下来的？"))),
    )
    val guided = all.filterNot { it.id == "note" }
    fun get(id: String) = all.first { it.id == id }
    fun create(id: String, source: ThoughtRecord? = null) = ThoughtRecord(
        templateId = id, matrix = if (id == "matrix") DecisionMatrix() else null,
        sourceId = source?.id, sourceTitle = source?.title,
        fields = if (source != null) mapOf("event" to "回看：${source.title}", "expectation" to source.outcome().take(100000)) else emptyMap(),
    )
    fun example(id: String): ThoughtRecord {
        val template = get(id)
        val values = when (id) {
            "pros_cons" -> listOf("周末如何安排学习时间", "希望学习新技能，同时留出休息时间。", "A：上午学习；B：下午学习", "A：精神好，但需要早起。B：安排轻松，但容易被打断。", "选择上午学习 90 分钟，下午自由安排。")
            "matrix" -> listOf("选择通勤方式", "在费用、用时和舒适度之间找到平衡。", "先试一周骑行，再根据天气调整。")
            "nvc" -> listOf("和同事讨论会议时间", "本周两次会议比约定晚开始 15 分钟。", "我有些着急。", "我需要可预期的时间安排。", "下次能否提前 5 分钟确认参会情况？", "这里可以在沟通后补充。")
            "first_principles" -> listOf("减少每天找东西的时间", "我以为买更多收纳盒就能解决。", "钥匙一周有三次没有放在固定位置。", "物品需要固定位置，归位步骤需要足够少。", "在门口放一个托盘，只放出门必需品。", "试用七天，记录寻找钥匙的次数。")
            "note" -> listOf("路过社区球馆，想到周末可以约朋友一起打球。先问问大家的时间。")
            "horizons" -> listOf("要不要报名周三晚上的陶艺课？", "付学费有点心疼，也有点期待。", "每周多了固定放松的时间，得提前安排晚饭。", "我会记得亲手做的第一只碗，大概早忘了少刷的几部剧。", "先上一次体验课，再决定要不要报整期。")
            "premortem" -> listOf("周末组织一场 12 人羽毛球比赛。", "比赛当天只有 7 人到场。", "几位朋友只口头表示感兴趣，没有确认时间。", "周四晚确认人数仍不足 10 人。", "今天发报名表，周四人数不足就改成自由双打。")
            "why" -> listOf("本月有三次早会迟到。", "出门比计划晚了 15 分钟。", "在找电脑和充电线。", "前一晚在客厅工作后没有收拾。", "早上出门才检查背包。", "工作结束时没有固定的收尾步骤。", "睡前把电脑和线放进包里，观察两周内迟到次数。")
            "review" -> listOf("尝试一周晨间阅读", "每天阅读 15 分钟。", "一周至少完成 5 天。", "完成了 4 天，共读 60 分钟。", "两天起床较晚；周日主动休息。", "提前放好书能减少开始的阻力。", "下周把书放在餐桌，早餐后读 10 分钟。")
            else -> error("缺少模型示例 $id")
        }
        return create(id).copy(title = "示例 · ${template.title}", fields = template.fields.mapIndexed { i, f -> f.key to values[i] }.toMap(),
            matrix = if (id == "matrix") DecisionMatrix(listOf(Criterion("time", "时间", "60"), Criterion("cost", "费用", "40")), listOf(OptionScore(name="骑行", scores=mapOf("time" to "8", "cost" to "9")), OptionScore(name="公交", scores=mapOf("time" to "7", "cost" to "7")))) else null)
    }
}

/** Scores are shown only when all positively weighted criteria have valid scores. */
fun DecisionMatrix.results(): List<Pair<OptionScore, Double?>> {
    val weights = criteria.map { it to it.weight.toDoubleOrNull()?.takeIf { n -> n.isFinite() && n >= 0 } }
    val total = weights.sumOf { it.second ?: 0.0 }
    return options.map { option ->
        val complete = weights.all { (criterion, weight) -> weight != null && (weight == 0.0 || option.scores[criterion.id]?.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..10.0 } == true) }
        val score = if (!complete || total <= 0 || !total.isFinite()) null else weights.sumOf { (criterion, weight) -> if (weight == 0.0) 0.0 else option.scores[criterion.id]!!.toDouble() * (weight!! / total) }
        option to score
    }
}
