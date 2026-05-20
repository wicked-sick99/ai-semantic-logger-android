package com.practice.aisemanticlogger.feature.logs.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practice.aisemanticlogger.core.domain.model.AiFilter
import com.practice.aisemanticlogger.core.domain.model.FilterCriteria
import com.practice.aisemanticlogger.core.domain.model.LogEntry
import com.practice.aisemanticlogger.core.domain.model.LogTag
import com.practice.aisemanticlogger.core.domain.model.Severity
import com.practice.aisemanticlogger.core.domain.repository.LogRepository
import com.practice.aisemanticlogger.core.domain.usecase.FilterLogsUseCase
import com.practice.aisemanticlogger.core.domain.usecase.GetSeverityDistributionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class LogsViewModel @Inject constructor(
    private val repository: LogRepository,
    private val filterLogsUseCase: FilterLogsUseCase,
    private val getSeverityDistributionUseCase: GetSeverityDistributionUseCase,
) : ViewModel() {

    private val _filterCriteria = MutableStateFlow(FilterCriteria())

    private val _rawQuery = MutableStateFlow("")
    
    // Debounce the query for filtering logic, but use a StateFlow to provide an immediate initial value.
    private val debouncedQuery: StateFlow<String> = _rawQuery
        .debounce(300L)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ""
        )

    private val _isRefreshing = MutableStateFlow(false)

    val selectedLog = MutableStateFlow<LogEntry?>(null)

    val uiState: StateFlow<LogsUiState> = combine(
        repository.session,
        _rawQuery,
        debouncedQuery,
        _filterCriteria,
        _isRefreshing,
    ) { session, rawQuery, debounced, criteria, refreshing ->

        if (session == null) return@combine LogsUiState.Loading

        // Use the debounced query for the actual filtering logic to avoid jitter while typing.
        val filtered = filterLogsUseCase(session.entries, criteria.copy(query = debounced))

        LogsUiState.Success(
            displayedLogs = filtered,
            filteredCount = filtered.size,
            totalFetchedCount = session.totalCount,
            sessionId = session.sessionId,
            severityDistribution = getSeverityDistributionUseCase(filtered),
            availableTags = session.entries
                .map { it.tag }
                .distinct()
                .sortedBy { it.raw },
            // Pass the raw query back to the UI so the search bar updates immediately.
            filterState = criteria.copy(query = rawQuery),
            isRefreshing = refreshing,
        )
    }
        .catch { e -> emit(LogsUiState.Error(e.message ?: "Unknown error")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LogsUiState.Loading,
        )

    fun onIntent(intent: LogsIntent) {
        when (intent) {
            is LogsIntent.LoadLogs -> loadLogs()
            is LogsIntent.Refresh -> loadLogs()
            is LogsIntent.UpdateQuery -> _rawQuery.value = intent.query
            is LogsIntent.ToggleSeverity -> toggleSeverity(intent.s)
            is LogsIntent.ToggleTag -> toggleTag(intent.t)
            is LogsIntent.SetAiFilter -> _filterCriteria.update { it.copy(aiFilter = intent.f) }
            is LogsIntent.SelectLog -> selectedLog.value = intent.entry
            is LogsIntent.DismissDetail -> selectedLog.value = null
        }
    }

    private fun loadLogs() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.fetchLogs()
            } catch (e: Exception) {
                // Handled via uiState catch
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun toggleSeverity(s: Severity) {
        _filterCriteria.update { c ->
            val next = if (s in c.selectedSeverities)
                c.selectedSeverities - s
            else
                c.selectedSeverities + s
            c.copy(selectedSeverities = next)
        }
    }

    private fun toggleTag(t: LogTag) {
        _filterCriteria.update { c ->
            val next = if (t in c.selectedTags)
                c.selectedTags - t
            else
                c.selectedTags + t
            c.copy(selectedTags = next)
        }
    }

    init {
        onIntent(LogsIntent.LoadLogs)
    }
}
