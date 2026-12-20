package com.kaisarnajar.secondbrain.ui.navigation

import android.content.Context
import android.content.Intent
import com.kaisarnajar.secondbrain.MainActivity

/** Ways into the app from outside it: the home-screen widget and long-press shortcuts. */
enum class QuickAction(val action: String) {
    NEW_NOTE("com.kaisarnajar.secondbrain.action.NEW_NOTE"),
    VOICE_NOTE("com.kaisarnajar.secondbrain.action.VOICE_NOTE"),
    ASK("com.kaisarnajar.secondbrain.action.ASK");

    /** Opens the app at this action, on top of what's already open. */
    fun intent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    companion object {
        fun from(intent: Intent?): QuickAction? = entries.firstOrNull { it.action == intent?.action }
    }
}
