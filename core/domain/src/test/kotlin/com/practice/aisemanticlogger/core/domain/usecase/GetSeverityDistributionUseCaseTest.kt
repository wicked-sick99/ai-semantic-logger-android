package com.practice.aisemanticlogger.core.domain.usecase

import com.practice.aisemanticlogger.core.domain.model.*
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class GetSeverityDistributionUseCaseTest {

    private val useCase = GetSeverityDistributionUseCase()

    private fun createLog(severity: Severity) = LogEntry(
        id = "id",
        timestamp = Instant.fromEpochMilliseconds(0),
        severity = severity,
        tag = LogTag.UI,
        message = "msg",
        metadata = LogMetadata(0, false)
    )

    @Test
    fun `distribution contains all severity levels even if empty`() {
        val result = useCase(emptyList())
        assertEquals(Severity.entries.size, result.size)
        Severity.entries.forEach {
            assertEquals(0, result[it])
        }
    }

    @Test
    fun `distribution correctly counts occurrences`() {
        val logs = listOf(
            createLog(Severity.ERROR),
            createLog(Severity.ERROR),
            createLog(Severity.INFO),
            createLog(Severity.DEBUG)
        )
        val result = useCase(logs)
        assertEquals(2, result[Severity.ERROR])
        assertEquals(1, result[Severity.INFO])
        assertEquals(1, result[Severity.DEBUG])
        assertEquals(0, result[Severity.WARN])
        assertEquals(0, result[Severity.FATAL])
    }
}
