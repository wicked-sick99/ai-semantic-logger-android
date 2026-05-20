package com.practice.aisemanticlogger.di

import com.practice.aisemanticlogger.core.domain.repository.LogRepository
import com.practice.aisemanticlogger.feature.logs.repository.LogRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindLogRepository(impl: LogRepositoryImpl): LogRepository
}
