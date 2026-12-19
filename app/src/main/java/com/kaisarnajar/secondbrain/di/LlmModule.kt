package com.kaisarnajar.secondbrain.di

import com.kaisarnajar.secondbrain.ai.llm.GemmaLlmEngine
import com.kaisarnajar.secondbrain.ai.llm.LlmEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class LlmModule {
    @Binds
    abstract fun bindLlmEngine(impl: GemmaLlmEngine): LlmEngine
}
