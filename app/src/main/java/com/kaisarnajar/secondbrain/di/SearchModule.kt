package com.kaisarnajar.secondbrain.di

import com.kaisarnajar.secondbrain.search.Embedder
import com.kaisarnajar.secondbrain.search.GemmaEmbedder
import com.kaisarnajar.secondbrain.search.Chunker
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SearchModule {
    @Binds
    abstract fun bindEmbedder(impl: GemmaEmbedder): Embedder

    companion object {
        @Provides
        fun provideChunker(): Chunker = Chunker()
    }
}
