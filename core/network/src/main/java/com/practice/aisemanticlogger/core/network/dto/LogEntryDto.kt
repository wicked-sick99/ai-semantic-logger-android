package com.practice.aisemanticlogger.core.network.dto

import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.Serializable

@InternalSerializationApi
@Serializable
data class LogEntryDto(
    val id: String,
    val timestamp: String,
    val severity: String,
    val tag: String,
    val message: String,
    val metadata: LogMetadataDto,
)
