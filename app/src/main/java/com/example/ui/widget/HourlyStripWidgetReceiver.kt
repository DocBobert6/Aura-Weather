package com.example.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.example.data.work.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The Build E hourly-strip widget receiver (Item 3: classic
 * RemoteViews, replacing Glance). The platform routes updates here;
 * onUpdate re-renders from the repository cache via [WidgetUpdater].
 * The first widget placed (of either widget type) starts the shared
 * periodic update work; the last one removed stops it —
 * [WidgetUpdateScheduler.cancelIfNoWidgetsPlaced] checks both
 * receivers, so removing one widget type never strands the other
 * without updates.
 */
class HourlyStripWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // onUpdate is synchronous: the render runs off-thread and
        // goAsync keeps the broadcast alive until it finishes.
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WidgetUpdater.updateStrip(context, appWidgetManager)
            } finally {
                result.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdateScheduler.enqueue(context)
    }

    /**
     * Resize (0.4.2, audit #3 item 3): the platform never called
     * this before, so a resize left the old fixed-size render in
     * place — small content in more navy when grown, clipped
     * content when shrunk. Now the resized widget re-renders from
     * the cache at its new size ([WidgetUpdater.updateStripForWidget]).
     */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val minWidth = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val minHeight = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WidgetUpdater.updateStripForWidget(
                    context, appWidgetManager, appWidgetId, minWidth, minHeight
                )
            } finally {
                result.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        WidgetUpdateScheduler.cancelIfNoWidgetsPlaced(context)
    }
}
