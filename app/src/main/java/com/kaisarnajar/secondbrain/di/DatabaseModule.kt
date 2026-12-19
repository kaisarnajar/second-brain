package com.kaisarnajar.secondbrain.di

import android.content.Context
import androidx.room.Room
import com.kaisarnajar.secondbrain.data.local.ALL_MIGRATIONS
import com.kaisarnajar.secondbrain.data.local.AttachmentDao
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.ConversationDao
import com.kaisarnajar.secondbrain.data.local.NoteDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "second_brain_db"
        )
            .addMigrations(*ALL_MIGRATIONS)
            .build()
    }

    @Provides
    @Singleton
    fun provideNoteDao(database: AppDatabase): NoteDao {
        return database.noteDao()
    }

    @Provides
    @Singleton
    fun provideChunkDao(database: AppDatabase): ChunkDao = database.chunkDao()

    @Provides
    @Singleton
    fun provideConversationDao(database: AppDatabase): ConversationDao = database.conversationDao()

    @Provides
    @Singleton
    fun provideAttachmentDao(database: AppDatabase): AttachmentDao = database.attachmentDao()
}
