package com.practice.aisemanticlogger.feature.logs.repository

import com.practice.aisemanticlogger.core.domain.model.LogSession
import com.practice.aisemanticlogger.core.domain.repository.LogRepository
import com.practice.aisemanticlogger.core.network.api.LogApiService
import com.practice.aisemanticlogger.core.network.mapper.toDomain
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LogRepositoryImpl @Inject constructor(
    private val api: LogApiService,
) : LogRepository {

    private val _session = MutableStateFlow<LogSession?>(null)
    override val session: StateFlow<LogSession?> = _session.asStateFlow()

    override suspend fun fetchLogs() {
        val dto = api.getLogs()
        _session.value = dto.toDomain()
    }
}
