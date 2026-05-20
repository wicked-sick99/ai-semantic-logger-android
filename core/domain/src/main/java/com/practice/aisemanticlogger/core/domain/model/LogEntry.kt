package com.practice.aisemanticlogger.core.domain.model

import kotlinx.datetime.Instant

data class LogEntry(
    val id: String,
    val timestamp: Instant,
    val severity: Severity,
    val tag: LogTag,
    val message: String,
    val metadata: LogMetadata,
)
