package com.kaisarnajar.secondbrain.di

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.kaisarnajar.secondbrain.data.local.ALL_MIGRATIONS
import com.kaisarnajar.secondbrain.data.local.AttachmentDao
import com.kaisarnajar.secondbrain.data.local.AppDatabase
import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.ConversationDao
import com.kaisarnajar.secondbrain.data.local.DatabaseEncryption
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.security.SealedKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        val file = context.getDatabasePath(DATABASE_NAME)
        val key = SealedKey(File(context.noBackupFilesDir, "database.key"))
        if (DatabaseEncryption.stateOf(file) == DatabaseEncryption.State.ENCRYPTED && !key.exists()) {
            // Encrypted with a key this phone doesn't have (moved from another phone): it can't be
            // read. Keep it aside rather than delete it, and start with an empty one.
            Log.w(TAG, "Notes database can't be opened without its key; kept aside")
            file.renameTo(File(file.path + ".unreadable"))
        }
        val passphrase = SealedKey.passphrase(key.get())
        try {
            DatabaseEncryption.encrypt(file, passphrase)
        } catch (e: Exception) {
            Log.e(TAG, "Couldn't encrypt the notes database; will try again next time", e)
        }
        val builder = Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(*ALL_MIGRATIONS)
        // Still plain only if encrypting failed above: open it as it is rather than lose the notes.
        if (DatabaseEncryption.stateOf(file) != DatabaseEncryption.State.PLAIN) {
            builder.openHelperFactory(SupportOpenHelperFactory(passphrase))
        }
        return builder.build()
    }

    private const val DATABASE_NAME = "second_brain_db"
    private const val TAG = "DatabaseModule"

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

    @Provides
    @Singleton
    fun provideFolderDao(database: AppDatabase): com.kaisarnajar.secondbrain.data.local.FolderDao = database.folderDao()
}
