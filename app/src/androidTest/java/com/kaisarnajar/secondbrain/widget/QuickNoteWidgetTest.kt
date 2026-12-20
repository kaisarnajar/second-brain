package com.kaisarnajar.secondbrain.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The widget's layout builds as a home screen would, and draws (saved as widget-preview.png in the cache). */
@RunWith(AndroidJUnit4::class)
class QuickNoteWidgetTest {

    @Test
    fun widgetLayoutInflatesAndDraws() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            val parent = FrameLayout(context)
            val view = RemoteViews(context.packageName, R.layout.widget_quick_note).apply(context, parent)
            assertEquals("Write a note", view.findViewById<TextView>(R.id.widget_write_label).text.toString())
            val density = context.resources.displayMetrics.density
            val w = (360 * density).toInt()
            val h = (72 * density).toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(context.cacheDir, "widget-preview.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
