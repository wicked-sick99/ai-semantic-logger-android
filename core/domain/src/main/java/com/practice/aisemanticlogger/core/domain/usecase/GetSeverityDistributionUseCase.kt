package com.practice.aisemanticlogger.core.domain.usecase

import com.practice.aisemanticlogger.core.domain.model.LogEntry
import com.practice.aisemanticlogger.core.domain.model.Severity

class GetSeverityDistributionUseCase {
    operator fun invoke(entries: List<LogEntry>): Map<Severity, Int> {
        val base = Severity.entries.associateWith { 0 }.toMutableMap()
        entries.forEach { base[it.severity] = base.getValue(it.severity) + 1 }
        return base
    }
}
