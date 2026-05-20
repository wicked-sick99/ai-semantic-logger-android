package com.practice.aisemanticlogger.core.domain.model

data class LogMetadata(
    val latencyMs: Int,
    val isAiGenerated: Boolean,
)
