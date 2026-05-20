package com.practice.aisemanticlogger.feature.logs.di

import com.practice.aisemanticlogger.core.domain.usecase.FilterLogsUseCase
import com.practice.aisemanticlogger.core.domain.usecase.GetSeverityDistributionUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LogsModule {

    @Provides
    @Singleton
    fun provideFilterLogsUseCase(): FilterLogsUseCase = FilterLogsUseCase()

    @Provides
    @Singleton
    fun provideGetSeverityDistributionUseCase(): GetSeverityDistributionUseCase =
        GetSeverityDistributionUseCase()
}
