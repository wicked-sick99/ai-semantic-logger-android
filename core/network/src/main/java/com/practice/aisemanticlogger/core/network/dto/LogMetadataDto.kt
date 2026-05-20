package com.practice.aisemanticlogger.core.network.dto

import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@InternalSerializationApi
@Serializable
data class LogMetadataDto(
    @SerialName("latency_ms") val latencyMs: Int,
    @SerialName("is_ai_generated") val isAiGenerated: Boolean,
)
