package com.practice.aisemanticlogger.feature.logs.ui

import com.practice.aisemanticlogger.core.domain.model.*

sealed interface LogsIntent {
    data object LoadLogs : LogsIntent
    data object Refresh : LogsIntent
    data class UpdateQuery(val query: String) : LogsIntent
    data class ToggleSeverity(val s: Severity) : LogsIntent
    data class ToggleTag(val t: LogTag) : LogsIntent
    data class SetAiFilter(val f: AiFilter) : LogsIntent
    data class SelectLog(val entry: LogEntry) : LogsIntent
    data object DismissDetail : LogsIntent
}

sealed interface LogsUiState {
    data object Loading : LogsUiState

    data class Error(val message: String) : LogsUiState

    data class Success(
        val displayedLogs: List<LogEntry>,
        val filteredCount: Int,
        val totalFetchedCount: Int,
        val sessionId: String,
        val severityDistribution: Map<Severity, Int>,
        val availableTags: List<LogTag>,
        val filterState: FilterCriteria,
        val isRefreshing: Boolean,
    ) : LogsUiState
}
