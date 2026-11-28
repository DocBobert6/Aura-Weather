package com.example.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.example.AuraWeatherApp
import kotlinx.coroutines.flow.first

/**
 * Re-renders the classic RemoteViews widgets from the repository cache
 * (Item 3). One entry point for every trigger — the receivers'
 * onUpdate, the Application's weather-state collector, and the
 * 60-minute [com.example.data.work.WidgetUpdateWorker] — so all three
 * stay in step. Each type is a no-op when none of it is placed.
 *
 * Size-aware (0.4.2, audit #3 item 3): every placed widget renders
 * at ITS OWN allocated size — the updater reads each widget id's
 * options ([AppWidgetManager.getAppWidgetOptions]) and sizes it via
 * [WidgetSizing], so a resized widget grows/shrinks its icons and
 * bitmap text instead of keeping fixed sizes. The resize path
 * ([updateMainForWidget] / [updateStripForWidget]) re-renders just
 * the resized widget from the cache (no network) with the size from
 * the `onAppWidgetOptionsChanged` bundle.
 *
 * Data comes from [com.example.data.repo.WeatherRepository.getWidgetState]
 * (cache-first, never a network fetch from the widget itself, never
 * invented weather): no selected place or no cache renders the empty
 * prompt. A widget failure must never crash the caller, so call sites
 * guard this with runCatching.
 */
object WidgetUpdater {

    /** Re-render every placed widget of both types. */
    suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        updateMain(context, manager)
        updateStrip(context, manager)
    }

    /** Re-render every placed main widget, each at its own size. */
    suspend fun updateMain(
        context: Context,
        manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    ) {
        val ids = manager.getAppWidgetIds(
            ComponentName(context, AuraWeatherWidgetReceiver::class.java)
        )
        if (ids.isEmpty()) return
        val state = loadState(context)
        ids.forEach { id ->
            manager.updateAppWidget(
                id,
                WidgetRemoteViews.buildMain(context, state, mainSizingFor(manager, id))
            )
        }
    }

    /**
     * Re-render ONE main widget at its new size (the resize path):
     * [minWidthDp] / [minHeightDp] come from the
     * `onAppWidgetOptionsChanged` bundle, so this never re-reads the
     * manager's options. Cache-only, like [updateMain].
     */
    suspend fun updateMainForWidget(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int
    ) {
        val state = loadState(context)
        manager.updateAppWidget(
            appWidgetId,
            WidgetRemoteViews.buildMain(
                context, state, mainWidgetSizing(minWidthDp, minHeightDp)
            )
        )
    }

    /** Re-render every placed hourly-strip widget, each at its own size. */
    suspend fun updateStrip(
        context: Context,
        manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    ) {
        val ids = manager.getAppWidgetIds(
            ComponentName(context, HourlyStripWidgetReceiver::class.java)
        )
        if (ids.isEmpty()) return
        val state = loadState(context)
        ids.forEach { id ->
            manager.updateAppWidget(
                id,
                WidgetRemoteViews.buildStrip(context, state, stripSizingFor(manager, id))
            )
        }
    }

    /**
     * Re-render ONE hourly-strip widget at its new size (the resize
     * path): [minWidthDp] / [minHeightDp] come from the
     * `onAppWidgetOptionsChanged` bundle. Cache-only, like [updateStrip].
     */
    suspend fun updateStripForWidget(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int
    ) {
        val state = loadState(context)
        manager.updateAppWidget(
            appWidgetId,
            WidgetRemoteViews.buildStrip(
                context, state, stripWidgetSizing(minWidthDp, minHeightDp)
            )
        )
    }

    /**
     * One widget's allocated size from the manager's options. A
     * missing/unreadable bundle reports 0x0, which [WidgetSizing]
     * maps to today's rendering (the default sizing) — a widget
     * never renders at a degenerate size for a missing bundle.
     */
    private fun widgetMinSize(manager: AppWidgetManager, appWidgetId: Int): Pair<Int, Int> {
        val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull()
        val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        return width to height
    }

    private fun mainSizingFor(manager: AppWidgetManager, appWidgetId: Int): MainWidgetSizing {
        val (width, height) = widgetMinSize(manager, appWidgetId)
        return mainWidgetSizing(width, height)
    }

    private fun stripSizingFor(manager: AppWidgetManager, appWidgetId: Int): StripWidgetSizing {
        val (width, height) = widgetMinSize(manager, appWidgetId)
        return stripWidgetSizing(width, height)
    }

    private suspend fun loadState(context: Context): WidgetState? {
        val container = (context.applicationContext as AuraWeatherApp).container
        val useMetric = container.settingsManager.useMetricFlow.first()
        return container.weatherRepository.getWidgetState(useMetric)
    }
}
