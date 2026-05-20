package com.practice.aisemanticlogger.core.domain.repository

import com.practice.aisemanticlogger.core.domain.model.LogSession
import kotlinx.coroutines.flow.StateFlow

interface LogRepository {
    /** The in-memory store. Null = not yet fetched. */
    val session: StateFlow<LogSession?>

    /** Triggers a fresh network fetch and overwrites the StateFlow. */
    suspend fun fetchLogs()
}
