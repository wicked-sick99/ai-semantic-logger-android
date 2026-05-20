package com.practice.aisemanticlogger.core.domain.model

data class LogSession(
    val totalCount: Int,
    val sessionId: String,
    val entries: List<LogEntry>,
)
