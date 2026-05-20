package com.practice.aisemanticlogger.feature.logs.ui

import app.cash.turbine.test
import com.practice.aisemanticlogger.core.domain.model.*
import com.practice.aisemanticlogger.core.domain.repository.LogRepository
import com.practice.aisemanticlogger.core.domain.usecase.FilterLogsUseCase
import com.practice.aisemanticlogger.core.domain.usecase.GetSeverityDistributionUseCase
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogsViewModelTest {

    private val repository: LogRepository = mockk()
    private val filterLogsUseCase = FilterLogsUseCase()
    private val getSeverityDistributionUseCase = GetSeverityDistributionUseCase()

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var viewModel: LogsViewModel

    private val sessionFlow = MutableStateFlow<LogSession?>(null)

    private val sampleSession = LogSession(
        totalCount = 2,
        sessionId = "test-session",
        entries = listOf(
            LogEntry(
                id = "1",
                timestamp = Instant.fromEpochMilliseconds(0),
                severity = Severity.INFO,
                tag = LogTag.UI,
                message = "Message 1",
                metadata = LogMetadata(0, false)
            ),
            LogEntry(
                id = "2",
                timestamp = Instant.fromEpochMilliseconds(0),
                severity = Severity.ERROR,
                tag = LogTag.NETWORK,
                message = "Message 2",
                metadata = LogMetadata(0, true)
            )
        )
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { repository.session } returns sessionFlow
        coEvery { repository.fetchLogs() } just Runs
        
        viewModel = LogsViewModel(
            repository = repository,
            filterLogsUseCase = filterLogsUseCase,
            getSeverityDistributionUseCase = getSeverityDistributionUseCase
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is Loading`() = runTest {
        viewModel.uiState.test {
            assertEquals(LogsUiState.Loading, awaitItem())
        }
    }

    @Test
    fun `when session is updated, state becomes Success`() = runTest {
        viewModel.uiState.test {
            assertEquals(LogsUiState.Loading, awaitItem())
            
            sessionFlow.value = sampleSession
            
            val state = awaitItem() as LogsUiState.Success
            assertEquals(2, state.displayedLogs.size)
            assertEquals("test-session", state.sessionId)
        }
    }

    @Test
    fun `when query is updated, displayed logs are filtered after debounce`() = runTest {
        sessionFlow.value = sampleSession
        
        viewModel.uiState.test {
            // Wait for initial Success
            var item = awaitItem()
            while (item !is LogsUiState.Success) { item = awaitItem() }
            
            viewModel.onIntent(LogsIntent.UpdateQuery("Message 2"))
            
            // 1. Emission from raw query change (filter not applied yet)
            val state1 = awaitItem() as LogsUiState.Success
            assertEquals("Message 2", state1.filterState.query)
            
            // 2. Advance time for debounce
            testDispatcher.scheduler.advanceTimeBy(301L)
            
            // 3. Emission from debounced query change (filter applied)
            val state2 = awaitItem() as LogsUiState.Success
            assertEquals(1, state2.displayedLogs.size)
            assertEquals("2", state2.displayedLogs[0].id)
        }
    }

    @Test
    fun `when severity is toggled, logs are filtered immediately`() = runTest {
        sessionFlow.value = sampleSession
        
        viewModel.uiState.test {
            var item = awaitItem()
            while (item !is LogsUiState.Success) { item = awaitItem() }
            
            viewModel.onIntent(LogsIntent.ToggleSeverity(Severity.ERROR))
            
            val state = awaitItem() as LogsUiState.Success
            assertEquals(1, state.displayedLogs.size)
            assertEquals(Severity.ERROR, state.displayedLogs[0].severity)
        }
    }

    @Test
    fun `when refreshing, isRefreshing state transitions correctly`() = runTest {
        // 1. Mock fetchLogs with delay to prevent StateFlow conflation.
        // StateFlow conflates values if they change too fast, so without a delay,
        // the 'true' state might be skipped by the collector.
        coEvery { repository.fetchLogs() } coAnswers { delay(1000) }
        
        sessionFlow.value = sampleSession
        
        viewModel.uiState.test {
            // 2. Skip initial Loading and any lingering Success state from the ViewModel init block.
            var item = awaitItem()
            while (item !is LogsUiState.Success || item.isRefreshing) {
                if (item is LogsUiState.Success && item.isRefreshing) {
                    advanceTimeBy(1001) // Finish the init-block's load
                }
                item = awaitItem()
            }
            
            // 3. Trigger Refresh intent
            viewModel.onIntent(LogsIntent.Refresh)
            
            // 4. Capture start of refresh (isRefreshing = true)
            val refreshingState = awaitItem() as LogsUiState.Success
            assertTrue("Expected isRefreshing to be true", refreshingState.isRefreshing)
            
            // 5. Advance time to allow fetchLogs delay to pass
            advanceTimeBy(1001)
            
            // 6. Capture end of refresh (isRefreshing = false)
            val finishedState = awaitItem() as LogsUiState.Success
            assertEquals("Expected isRefreshing to be false", false, finishedState.isRefreshing)
        }
    }

    @Test
    fun `when log is selected, selectedLog flow is updated`() = runTest {
        val log = sampleSession.entries[0]
        
        viewModel.selectedLog.test {
            assertEquals(null, awaitItem())
            
            viewModel.onIntent(LogsIntent.SelectLog(log))
            assertEquals(log, awaitItem())
            
            viewModel.onIntent(LogsIntent.DismissDetail)
            assertEquals(null, awaitItem())
        }
    }
}
