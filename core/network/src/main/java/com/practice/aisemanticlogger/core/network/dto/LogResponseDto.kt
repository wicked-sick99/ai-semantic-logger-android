package com.practice.aisemanticlogger.core.network.dto

import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@InternalSerializationApi
@Serializable
data class LogResponseDto(
    @SerialName("total_count") val totalCount: Int,
    @SerialName("session_id") val sessionId: String,
    @SerialName("data") val data: List<LogEntryDto>,
)
