package com.kaisarnajar.secondbrain.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        NoteEntity::class, ChunkEntity::class, ConversationEntity::class, MessageEntity::class,
        AttachmentEntity::class, FolderEntity::class, NoteFts::class
    ],
    version = 7,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun chunkDao(): ChunkDao
    abstract fun conversationDao(): ConversationDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun folderDao(): FolderDao
}
