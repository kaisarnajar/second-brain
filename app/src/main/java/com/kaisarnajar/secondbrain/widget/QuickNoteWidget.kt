package com.kaisarnajar.secondbrain.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.kaisarnajar.secondbrain.R
import com.kaisarnajar.secondbrain.ui.navigation.QuickAction

/**
 * Home-screen widget with three buttons: write a note, record a voice note, ask your notes.
 * It shows no note text, so nothing private sits on the home screen, and it never needs
 * updating.
 */
class QuickNoteWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_note).apply {
            setOnClickPendingIntent(R.id.widget_write, open(context, QuickAction.NEW_NOTE))
            setOnClickPendingIntent(R.id.widget_ask, open(context, QuickAction.ASK))
            // Voice notes need Android 13's on-device speech recognition.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setOnClickPendingIntent(R.id.widget_voice, open(context, QuickAction.VOICE_NOTE))
            } else {
                setViewVisibility(R.id.widget_voice, View.GONE)
            }
        }
        widgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    private fun open(context: Context, action: QuickAction): PendingIntent =
        PendingIntent.getActivity(
            context,
            action.ordinal,
            action.intent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
