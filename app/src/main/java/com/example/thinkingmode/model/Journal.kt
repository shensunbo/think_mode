package com.example.thinkingmode.model

fun ThoughtRecord.outcome() = fields[Templates.get(templateId).outcomeKey].orEmpty()

fun ThoughtRecord.displayTitle(): String {
    val first = Templates.get(templateId).fields.first()
    val text = fields[first.key].orEmpty().trim().lineSequence().first().take(32)
    return title.trim().ifEmpty { text.ifEmpty { "未命名${Templates.get(templateId).title}" } }
}

fun ThoughtRecord.preview(): String? {
    val template = Templates.get(templateId)
    return (sequenceOf(outcome()) + template.fields.asSequence().map { fields[it.key].orEmpty() })
        .firstOrNull { it.isNotBlank() && it.trim() != title }?.trim()?.take(160)
}

fun List<ThoughtRecord>.searchRecords(
    query: String,
    templateId: String? = null,
    completedReviews: Boolean? = null,
): List<ThoughtRecord> {
    val text = query.trim()
    val matches = filter { record ->
        (completedReviews == null || record.templateId == "review" && record.reviewCompleted == completedReviews) &&
            (templateId == null || record.templateId == templateId) &&
            (text.isEmpty() || record.title.contains(text, true) ||
                record.fields.values.any { it.contains(text, true) } ||
                record.sourceTitle?.contains(text, true) == true ||
                record.matrix?.let { matrix ->
                    matrix.options.any { it.name.contains(text, true) } ||
                        matrix.criteria.any { it.name.contains(text, true) }
                } == true)
    }
    return if (completedReviews == false) {
        matches.sortedWith(compareBy<ThoughtRecord> { it.reminderAt ?: Long.MAX_VALUE }.thenByDescending { it.updatedAt })
    } else matches.sortedByDescending { it.updatedAt }
}
