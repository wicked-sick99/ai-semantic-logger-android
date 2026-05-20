package com.practice.aisemanticlogger.core.domain.model

data class FilterCriteria(
    val query: String = "",
    val selectedSeverities: Set<Severity> = emptySet(),
    val selectedTags: Set<LogTag> = emptySet(),
    val aiFilter: AiFilter = AiFilter.ALL,
)
