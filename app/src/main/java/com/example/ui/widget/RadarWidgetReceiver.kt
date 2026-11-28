package com.example.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.data.work.RadarWidgetScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The radar widget receiver (Item 4: classic RemoteViews, 4x2). The
 * platform routes updates here; onUpdate bakes a fresh image via
 * [RadarWidgetUpdater] (a network fetch — the radar image cannot
 * come from the weather cache). The first widget placed starts the
 * 15-minute periodic update work and the last one removed stops it,
 * so the device is never woken for a widget nobody placed. The
 * 15-min cadence is Robert's scoped approval for this widget only
 * (2026-11-16); the main/strip widgets keep their 60-min cadence.
 */
class RadarWidgetReceiver : AppWidgetProvider() {

    companion object {
        private const val TAG = "RadarWidget"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // onUpdate is synchronous: the bake runs off-thread and
        // goAsync keeps the broadcast alive until it finishes.
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val outcome = RadarWidgetUpdater.updateRadar(context)
                if (outcome == RadarWidgetUpdater.Outcome.UNAVAILABLE) {
                    // A placement bake that showed nothing must not
                    // wait up to 15 min for the next periodic tick:
                    // retry once shortly (Item 4 refinement). The
                    // worker maps a failed retry to Result.retry(),
                    // so a retry that also fails backs off and tries
                    // again on its own.
                    Log.d(
                        TAG,
                        "radar placement bake unavailable; retry in " +
                            "$RADAR_WIDGET_RETRY_DELAY_MINUTES min"
                    )
                    RadarWidgetScheduler.enqueueRetry(context)
                }
            } finally {
                result.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        RadarWidgetScheduler.enqueue(context)
    }

    /**
     * Resize (0.4.2, audit #3 item 3): the platform never called
     * this before, so a resize left the old 830x290 bake
     * center-cropped to the new placement. Now the resized widget
     * re-bakes at its new size ([RadarWidgetUpdater.updateRadarForWidget]).
     * A resize whose target bake size matches the cached bake
     * re-renders from the cache instead (no network); a failed
     * resize bake shows the stale image, never a blank — and never
     * enqueues the placement retry (a drag can fire this repeatedly).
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
                RadarWidgetUpdater.updateRadarForWidget(
                    context, appWidgetId, minWidth, minHeight
                )
            } finally {
                result.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        // onDisabled fires when the last radar widget is removed, so
        // this work belongs to the radar widget alone — no cross-type
        // check (unlike the shared 60-min work of the other two).
        RadarWidgetScheduler.cancel(context)
    }
}
