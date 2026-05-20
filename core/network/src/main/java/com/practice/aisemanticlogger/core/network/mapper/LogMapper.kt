package com.practice.aisemanticlogger.core.network.mapper

import com.practice.aisemanticlogger.core.domain.model.LogEntry
import com.practice.aisemanticlogger.core.domain.model.LogMetadata
import com.practice.aisemanticlogger.core.domain.model.LogSession
import com.practice.aisemanticlogger.core.domain.model.LogTag
import com.practice.aisemanticlogger.core.domain.model.Severity
import com.practice.aisemanticlogger.core.network.dto.LogEntryDto
import com.practice.aisemanticlogger.core.network.dto.LogResponseDto
import kotlinx.datetime.Instant
import kotlinx.serialization.InternalSerializationApi

@OptIn(InternalSerializationApi::class)
fun LogEntryDto.toDomain(): LogEntry = LogEntry(
    id = id,
    timestamp = Instant.parse(timestamp),
    severity = runCatching { Severity.valueOf(severity.uppercase()) }
        .getOrDefault(Severity.DEBUG),
    tag = LogTag.fromRaw(tag),
    message = message,
    metadata = LogMetadata(
        latencyMs = metadata.latencyMs,
        isAiGenerated = metadata.isAiGenerated,
    ),
)

@OptIn(InternalSerializationApi::class)
fun LogResponseDto.toDomain(): LogSession = LogSession(
    totalCount = totalCount,
    sessionId = sessionId,
    entries = data.map { it.toDomain() }
        .sortedByDescending { it.timestamp },
)
