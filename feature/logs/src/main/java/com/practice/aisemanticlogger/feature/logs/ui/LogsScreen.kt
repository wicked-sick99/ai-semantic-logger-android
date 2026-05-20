package com.practice.aisemanticlogger.feature.logs.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.practice.aisemanticlogger.core.domain.model.*
import com.practice.aisemanticlogger.feature.logs.ui.theme.AiLogTheme
import com.practice.aisemanticlogger.feature.logs.ui.theme.AiSemanticLoggerTheme
import com.practice.aisemanticlogger.feature.logs.ui.theme.color
import kotlinx.datetime.Instant

@Composable
fun LogsScreen(viewModel: LogsViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedLog by viewModel.selectedLog.collectAsStateWithLifecycle()

    LogsScreenContent(
        uiState = uiState,
        selectedLog = selectedLog,
        onIntent = viewModel::onIntent
    )
}

@Composable
private fun LogsScreenContent(
    uiState: LogsUiState,
    selectedLog: LogEntry?,
    onIntent: (LogsIntent) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AiLogTheme.BgBase)
    ) {
        when (uiState) {
            is LogsUiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }

            is LogsUiState.Error -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = uiState.message, color = AiLogTheme.ColorError)
                    Button(onClick = { onIntent(LogsIntent.LoadLogs) }) {
                        Text("Retry")
                    }
                }
            }

            is LogsUiState.Success -> {
                SuccessContent(uiState, onIntent)

//                if (uiState.isRefreshing) {
//                    Box(
//                        modifier = Modifier
//                            .fillMaxSize()
//                            .background(Color.Black.copy(alpha = 0.2f))
//                            .clickable(enabled = false) {},
//                        contentAlignment = Alignment.Center
//                    ) {
//                        CircularProgressIndicator(color = AiLogTheme.AiBadge)
//                    }
//                }
            }
        }

        if (selectedLog != null) {
            LogDetailBottomSheet(
                log = selectedLog,
                onDismiss = { onIntent(LogsIntent.DismissDetail) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuccessContent(state: LogsUiState.Success, onIntent: (LogsIntent) -> Unit) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "AI SEMANTIC LOG",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = AiLogTheme.MonoFont
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "SESSION: ${state.sessionId}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = AiLogTheme.MonoFont,
                                color = AiLogTheme.TextSecondary
                            )
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onIntent(LogsIntent.Refresh) },
                        enabled = !state.isRefreshing
                    ) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = AiLogTheme.AiBadge
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = AiLogTheme.BgBase,
                    titleContentColor = AiLogTheme.TextPrimary
                )
            )
        },
        containerColor = AiLogTheme.BgBase
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            SearchBar(
                query = state.filterState.query,
                onQueryChange = { onIntent(LogsIntent.UpdateQuery(it)) }
            )
            AiFilterSegmentedRow(
                currentFilter = state.filterState.aiFilter,
                onFilterSelected = { onIntent(LogsIntent.SetAiFilter(it)) }
            )
            SeverityFilterChipsRow(
                selectedSeverities = state.filterState.selectedSeverities,
                distribution = state.severityDistribution,
                onToggle = { onIntent(LogsIntent.ToggleSeverity(it)) }
            )
            TagFilterChipsRow(
                availableTags = state.availableTags,
                selectedTags = state.filterState.selectedTags,
                onToggle = { onIntent(LogsIntent.ToggleTag(it)) }
            )
            DonutRingCard(
                distribution = state.severityDistribution,
                totalCount = state.filteredCount
            )
            LogList(
                logs = state.displayedLogs,
                onLogClick = { onIntent(LogsIntent.SelectLog(it)) })
        }
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        placeholder = { Text("> search logs...", color = AiLogTheme.TextSecondary) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                }
            }
        },
        shape = RoundedCornerShape(4.dp),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = AiLogTheme.BgElevated,
            unfocusedContainerColor = AiLogTheme.BgElevated,
            focusedTextColor = AiLogTheme.TextPrimary,
            unfocusedTextColor = AiLogTheme.TextPrimary,
            focusedBorderColor = AiLogTheme.AiBadge
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiFilterSegmentedRow(currentFilter: AiFilter, onFilterSelected: (AiFilter) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        AiFilter.entries.forEachIndexed { index, filter ->
            SegmentedButton(
                selected = currentFilter == filter,
                onClick = { onFilterSelected(filter) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = AiFilter.entries.size
                )
            ) {
                val label = when (filter) {
                    AiFilter.ALL -> "ALL"
                    AiFilter.AI_ONLY -> "AI ✦"
                    AiFilter.NON_AI -> "NON-AI"
                }
                Text(label, fontFamily = AiLogTheme.MonoFont, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SeverityFilterChipsRow(
    selectedSeverities: Set<Severity>,
    distribution: Map<Severity, Int>,
    onToggle: (Severity) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        items(Severity.entries) { severity ->
            val isSelected = severity in selectedSeverities
            val count = distribution[severity] ?: 0
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(severity) },
                label = { Text("${severity.name} ($count)", fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = severity.color(),
                    labelColor = AiLogTheme.TextPrimary,
                    selectedLabelColor = Color.Black
                )
            )
        }
    }
}

@Composable
private fun TagFilterChipsRow(
    availableTags: List<LogTag>,
    selectedTags: Set<LogTag>,
    onToggle: (LogTag) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        items(availableTags) { tag ->
            val isSelected = tag in selectedTags
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(tag) },
                label = { Text(tag.raw, fontFamily = AiLogTheme.MonoFont, fontSize = 10.sp) }
            )
        }
    }
}

@Composable
private fun DonutRingCard(distribution: Map<Severity, Int>, totalCount: Int) {
    Card(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AiLogTheme.BgSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, AiLogTheme.BgElevated)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DonutCanvas(distribution, totalCount, modifier = Modifier.size(100.dp))
            Spacer(modifier = Modifier.width(24.dp))
            SeverityLegend(distribution)
        }
    }
}

@Composable
private fun DonutCanvas(distribution: Map<Severity, Int>, totalCount: Int, modifier: Modifier) {
    val animatedSweeps = Severity.entries.map { severity ->
        val count = distribution[severity] ?: 0
        val sweep = if (totalCount > 0) (count.toFloat() / totalCount) * 360f else 0f
        animateFloatAsState(targetValue = sweep, animationSpec = tween(600), label = severity.name)
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            var startAngle = -90f
            if (totalCount == 0) {
                drawArc(
                    color = AiLogTheme.BgElevated,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 14.dp.toPx())
                )
            } else {
                animatedSweeps.forEachIndexed { index, sweep ->
                    val severity = Severity.entries[index]
                    if (sweep.value > 0) {
                        drawArc(
                            color = severity.color(),
                            startAngle = startAngle,
                            sweepAngle = sweep.value - 2f, // Gap
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx())
                        )
                        startAngle += sweep.value
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$totalCount",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AiLogTheme.MonoFont,
                    color = AiLogTheme.TextPrimary
                )
            )
            Text(
                "entries",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = AiLogTheme.TextSecondary
                )
            )
        }
    }
}

@Composable
private fun SeverityLegend(distribution: Map<Severity, Int>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Severity.entries.forEach { severity ->
            val count = distribution[severity] ?: 0
            if (count > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(severity.color(), RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        severity.name,
                        fontFamily = AiLogTheme.MonoFont,
                        fontSize = 10.sp,
                        color = AiLogTheme.TextSecondary,
                        modifier = Modifier.width(60.dp)
                    )
                    Text(
                        "$count",
                        fontFamily = AiLogTheme.MonoFont,
                        fontSize = 10.sp,
                        color = AiLogTheme.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LogList(logs: List<LogEntry>, onLogClick: (LogEntry) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(logs, key = { it.id }) { log ->
            LogEntryRow(log, onClick = { onLogClick(log) })
            HorizontalDivider(color = AiLogTheme.BgElevated)
        }
    }
}

@Composable
private fun LogEntryRow(log: LogEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(log.severity.color())
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    log.timestamp.toString().substringAfter('T').substringBefore('Z'),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AiLogTheme.MonoFont,
                        color = AiLogTheme.TextSecondary
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = AiLogTheme.BgElevated,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Text(
                        log.tag.raw,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontFamily = AiLogTheme.MonoFont,
                            color = AiLogTheme.TextMono
                        )
                    )
                }
            }
            Text(
                log.message,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = AiLogTheme.MonoFont,
                    color = AiLogTheme.TextPrimary
                )
            )
        }
        if (log.metadata.isAiGenerated) {
            Text(
                "✦ AI",
                modifier = Modifier.padding(end = 16.dp),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = AiLogTheme.AiBadge
                )
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LogsScreenPreview() {
    AiSemanticLoggerTheme {
        LogsScreenContent(
            uiState = LogsUiState.Success(
                displayedLogs = listOf(
                    LogEntry(
                        id = "1",
                        timestamp = Instant.fromEpochMilliseconds(1700000000000L),
                        severity = Severity.DEBUG,
                        tag = LogTag.UI,
                        message = "View attached to window",
                        metadata = LogMetadata(10, false)
                    ),
                    LogEntry(
                        id = "2",
                        timestamp = Instant.fromEpochMilliseconds(1700000060000L),
                        severity = Severity.INFO,
                        tag = LogTag.NETWORK,
                        message = "GET /api/v1/logs HTTP/1.1",
                        metadata = LogMetadata(150, false)
                    ),
                    LogEntry(
                        id = "3",
                        timestamp = Instant.fromEpochMilliseconds(1700000120000L),
                        severity = Severity.WARN,
                        tag = LogTag.NEURAL_ENGINE,
                        message = "High latency detected in semantic analysis",
                        metadata = LogMetadata(800, true)
                    ),
                    LogEntry(
                        id = "4",
                        timestamp = Instant.fromEpochMilliseconds(1700000180000L),
                        severity = Severity.ERROR,
                        tag = LogTag.DB,
                        message = "SQLiteConstraintException: FOREIGN KEY constraint failed",
                        metadata = LogMetadata(5, false)
                    )
                ),
                filteredCount = 4, totalFetchedCount = 10,
                sessionId = "SESSION_DEBUG_X",
                severityDistribution = mapOf(
                    Severity.DEBUG to 1,
                    Severity.INFO to 1,
                    Severity.WARN to 1,
                    Severity.ERROR to 1
                ),
                availableTags = LogTag.entries.toList(),
                filterState = FilterCriteria(),
                isRefreshing = false
            ),
            selectedLog = null,
            onIntent = {}
        )
    }
}
