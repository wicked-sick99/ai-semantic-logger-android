package com.practice.aisemanticlogger.core.domain.usecase

import com.practice.aisemanticlogger.core.domain.model.*
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterLogsUseCaseTest {

    private val useCase = FilterLogsUseCase()

    private val sampleEntries = listOf(
        LogEntry(
            id = "1",
            timestamp = Instant.fromEpochMilliseconds(1000),
            severity = Severity.DEBUG,
            tag = LogTag.UI,
            message = "UI button clicked",
            metadata = LogMetadata(10, false)
        ),
        LogEntry(
            id = "2",
            timestamp = Instant.fromEpochMilliseconds(2000),
            severity = Severity.ERROR,
            tag = LogTag.NETWORK,
            message = "Network timeout",
            metadata = LogMetadata(5000, false)
        ),
        LogEntry(
            id = "3",
            timestamp = Instant.fromEpochMilliseconds(3000),
            severity = Severity.INFO,
            tag = LogTag.NEURAL_ENGINE,
            message = "AI model loaded",
            metadata = LogMetadata(1200, true)
        )
    )

    @Test
    fun `query filters by message`() {
        val criteria = FilterCriteria(query = "button")
        val result = useCase(sampleEntries, criteria)
        assertEquals(1, result.size)
        assertEquals("1", result[0].id)
    }

    @Test
    fun `query filters by tag raw value`() {
        val criteria = FilterCriteria(query = "network")
        val result = useCase(sampleEntries, criteria)
        assertEquals(1, result.size)
        assertEquals("2", result[0].id)
    }

    @Test
    fun `severity filter filters correctly`() {
        val criteria = FilterCriteria(selectedSeverities = setOf(Severity.ERROR))
        val result = useCase(sampleEntries, criteria)
        assertEquals(1, result.size)
        assertEquals(Severity.ERROR, result[0].severity)
    }

    @Test
    fun `AI filter AI_ONLY returns only AI generated logs`() {
        val criteria = FilterCriteria(aiFilter = AiFilter.AI_ONLY)
        val result = useCase(sampleEntries, criteria)
        assertEquals(1, result.size)
        assertEquals(true, result[0].metadata.isAiGenerated)
    }

    @Test
    fun `multiple filters combine with AND logic`() {
        val criteria = FilterCriteria(
            query = "AI",
            aiFilter = AiFilter.AI_ONLY
        )
        val result = useCase(sampleEntries, criteria)
        assertEquals(1, result.size)
        assertEquals("3", result[0].id)
    }
    
    @Test
    fun `empty criteria returns all entries`() {
        val criteria = FilterCriteria()
        val result = useCase(sampleEntries, criteria)
        assertEquals(sampleEntries.size, result.size)
    }
}
