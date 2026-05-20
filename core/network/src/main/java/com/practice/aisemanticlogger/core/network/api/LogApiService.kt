package com.practice.aisemanticlogger.core.network.api

import com.practice.aisemanticlogger.core.network.dto.LogResponseDto
import kotlinx.serialization.InternalSerializationApi
import retrofit2.http.GET

interface LogApiService {
    @OptIn(InternalSerializationApi::class)
    @GET("v0/b/fieldinspectiondev.firebasestorage.app/o/data%2Flogs_5k.json?alt=media&token=15c66bf6-9716-44da-b3d1-ba9bb241baf8")
    suspend fun getLogs(): LogResponseDto
}
