package com.practice.aisemanticlogger.core.domain.usecase

import com.practice.aisemanticlogger.core.domain.model.AiFilter
import com.practice.aisemanticlogger.core.domain.model.FilterCriteria
import com.practice.aisemanticlogger.core.domain.model.LogEntry

class FilterLogsUseCase {
    operator fun invoke(entries: List<LogEntry>, criteria: FilterCriteria): List<LogEntry> {
        val q = criteria.query.trim().lowercase()
        return entries
            .filter { entry ->
                // severity: empty set = pass all
                criteria.selectedSeverities.isEmpty() || entry.severity in criteria.selectedSeverities
            }
            .filter { entry ->
                criteria.selectedTags.isEmpty() || entry.tag in criteria.selectedTags
            }
            .filter { entry ->
                when (criteria.aiFilter) {
                    AiFilter.ALL -> true
                    AiFilter.AI_ONLY -> entry.metadata.isAiGenerated
                    AiFilter.NON_AI -> !entry.metadata.isAiGenerated
                }
            }
            .filter { entry ->
                if (q.isEmpty()) true
                else entry.message.lowercase().contains(q)
                        || entry.tag.raw.contains(q)
                        || entry.severity.name.lowercase().contains(q)
            }
    }
}
