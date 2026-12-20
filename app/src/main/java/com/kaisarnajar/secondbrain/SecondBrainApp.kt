package com.kaisarnajar.secondbrain

import android.app.Application
import com.kaisarnajar.secondbrain.data.AttachmentStore
import com.kaisarnajar.secondbrain.search.SearchIndex
import kotlinx.coroutines.launch
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

@HiltAndroidApp
class SecondBrainApp : Application() {

    @Inject lateinit var searchIndex: SearchIndex
    @Inject lateinit var attachments: AttachmentStore

    /** Lives as long as the app process. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        searchIndex.start(appScope)
        searchIndex.requestIndexing() // Catch up on anything changed while the app was closed.
        appScope.launch {
            attachments.emptyTrash() // Originals of notes deleted last time.
            attachments.encryptExisting() // Originals kept before they were encrypted.
        }
    }
}
