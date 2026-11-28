package com.example.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.AuraWeatherApp
import com.example.ui.radar.engine.CoalescingFetcher
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The radar widget's render path (Item 4): one entry point for every
 * trigger — the receiver's onUpdate and the 15-minute
 * [com.example.data.work.RadarWidgetWorker] — so both stay in step.
 *
 * Data is fetched fresh here (unlike the main/strip widgets, which
 * re-render from the weather cache): a radar image cannot come from
 * the weather cache. No radar without network: a failed bake shows
 * the last baked image labelled stale ([RadarWidgetCache]), never
 * invented weather, never a blank. No selected place renders the
 * empty prompt, like the other widgets.
 *
 * Size-aware (0.4.2, audit #3 item 3): every placed widget bakes
 * at ITS OWN size — the updater groups placed widgets by their
 * sizing ([radarWidgetSizing] from each id's options) and bakes
 * once per distinct size, so a resized widget gets a bake of its
 * own shape instead of a center-cropped default. The resize path
 * ([updateRadarForWidget]) bakes just the resized widget at its
 * new size; when the cached bake already matches that size it
 * re-renders from the cache instead (no network — a resize inside
 * the DEFAULT band re-bakes to the same 830x290, so this is the
 * common case).
 *
 * A widget failure must never crash the caller, so every failure
 * inside here is contained and reported as an [Outcome], never
 * thrown — but it is LOGGED with its reason (Item 4 refinement):
 * the 23:41 placement bake failed with no trace at all, which is
 * what made it undiagnosable. A failed bake with no cached image
 * renders "WAITING FOR RADAR" the first time (a retry is pending —
 * see [RadarWidgetScheduler.enqueueRetry]) and "RADAR UNAVAILABLE"
 * once a bake has already failed and left nothing to show (Item 5);
 * the wording strings live in [RadarWidgetModel] so Worker B's
 * bitmap-text rendering can share them.
 */
object RadarWidgetUpdater {

    private const val TAG = "RadarWidget"

    /** SharedPreferences holding the failed-bake flag (see below). */
    private const val PREFS_NAME = "radar-widget"

    /**
     * True once a bake has failed with no image to show. Drives the
     * waiting/unavailable wording: the first such failure is still
     * "waiting" (a retry is scheduled), a repeat is "unavailable".
     * Cleared on any successful bake. Fail-soft — a preferences
     * failure just shows the waiting wording again.
     */
    private const val KEY_HAS_FAILED_BAKE = "has_failed_bake"

    enum class Outcome {
        /** Fresh bake rendered. */
        UPDATED,

        /** Bake failed; the last baked image rendered, labelled stale. */
        STALE_SHOWN,

        /** No selected place; the empty prompt rendered. */
        NO_PLACE,

        /** Nothing to show (no bake, no cache); the unavailable label rendered. */
        UNAVAILABLE,

        /** No radar widget placed; nothing done (and nothing fetched). */
        NO_WIDGETS
    }

    /** Re-render every placed radar widget, each at its own bake size. */
    suspend fun updateRadar(context: Context): Outcome {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, RadarWidgetReceiver::class.java)
        )
        if (ids.isEmpty()) return Outcome.NO_WIDGETS
        return runCatching {
            withContext(Dispatchers.IO) { updateRadarInternal(context, manager, ids) }
        }.getOrElse {
            // An unexpected failure (e.g. the repository throwing)
            // still shows the stale image rather than crashing the
            // caller — or the unavailable label when there is none.
            // Logged: the old code swallowed this with no trace.
            Log.w(TAG, "radar widget update threw; showing stale or unavailable", it)
            renderStaleOrUnavailable(context, manager, ids)
        }
    }

    /**
     * Re-render ONE radar widget at its new size (the resize path):
     * [minWidthDp] / [minHeightDp] come from the
     * `onAppWidgetOptionsChanged` bundle. A failed resize bake shows
     * the stale image, never a blank — and never enqueues the
     * placement retry (a drag can fire this repeatedly).
     */
    suspend fun updateRadarForWidget(
        context: Context,
        appWidgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int
    ): Outcome {
        val manager = AppWidgetManager.getInstance(context)
        return runCatching {
            withContext(Dispatchers.IO) {
                updateRadarForWidgetInternal(context, manager, appWidgetId, minWidthDp, minHeightDp)
            }
        }.getOrElse {
            Log.w(TAG, "radar widget resize update threw; showing stale or unavailable", it)
            renderStaleOrUnavailable(context, manager, intArrayOf(appWidgetId))
        }
    }

    private suspend fun updateRadarForWidgetInternal(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int
    ): Outcome {
        val container = (context.applicationContext as AuraWeatherApp).container
        val place = container.weatherRepository.getSelectedPlace()
            ?: run {
                manager.updateAppWidget(
                    appWidgetId,
                    WidgetRemoteViews.buildRadar(
                        context, null, "", showEmptyPrompt = true,
                        sizing = radarWidgetSizing(minWidthDp, minHeightDp)
                    )
                )
                return Outcome.NO_PLACE
            }
        val sizing = radarWidgetSizing(minWidthDp, minHeightDp)
        val target = sizing.bakeSize
        val cached = RadarWidgetCache.load(context)
        if (cached != null &&
            cached.bitmap.width == target.widthPx &&
            cached.bitmap.height == target.heightPx
        ) {
            // The cached bake already IS this size: re-render it at
            // the new label size, no network. (A resize inside the
            // DEFAULT band targets 830x290, the size every periodic
            // bake already produces, so this is the common case.)
            Log.d(
                TAG,
                "radar resize: cached bake already " +
                    "${target.widthPx}x${target.heightPx}; re-rendering"
            )
            manager.updateAppWidget(
                appWidgetId,
                WidgetRemoteViews.buildRadar(
                    context, cached.bitmap, cached.label,
                    showEmptyPrompt = false, sizing = sizing
                )
            )
            return Outcome.UPDATED
        }
        val now = Instant.now()
        val fetcher = CoalescingFetcher()
        try {
            return when (
                val baked = RadarWidgetCompositor.bake(
                    place, now, fetcher, now.toEpochMilli(),
                    target.widthPx, target.heightPx
                )
            ) {
                is RadarWidgetBakeResult.Success -> {
                    RadarWidgetCache.save(context, baked.bitmap, baked.label, baked.frameTimeMs)
                    setHasFailedBake(context, failed = false)
                    Log.d(
                        TAG,
                        "radar widget resized: ${baked.label} " +
                            "at ${target.widthPx}x${target.heightPx}"
                    )
                    manager.updateAppWidget(
                        appWidgetId,
                        WidgetRemoteViews.buildRadar(
                            context, baked.bitmap, baked.label,
                            showEmptyPrompt = false, sizing = sizing
                        )
                    )
                    Outcome.UPDATED
                }
                is RadarWidgetBakeResult.Failed -> {
                    Log.d(
                        TAG,
                        "radar resize bake failed: ${baked.reason}; " +
                            "showing stale or unavailable"
                    )
                    renderStaleOrUnavailable(
                        context, manager, intArrayOf(appWidgetId), sizing
                    )
                }
            }
        } finally {
            fetcher.close()
        }
    }

    private suspend fun updateRadarInternal(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ): Outcome {
        val container = (context.applicationContext as AuraWeatherApp).container
        val place = container.weatherRepository.getSelectedPlace()
            ?: run {
                ids.forEach { id ->
                    manager.updateAppWidget(
                        id,
                        WidgetRemoteViews.buildRadar(
                            context, null, "", showEmptyPrompt = true,
                            sizing = radarSizingFor(manager, id)
                        )
                    )
                }
                return Outcome.NO_PLACE
            }
        val now = Instant.now()
        val fetcher = CoalescingFetcher()
        try {
            // One bake per distinct placement size (usually one — a
            // single placed widget); each group renders its own bake
            // at its own size, so a resized widget is never stuck
            // with another placement's bake.
            val groups = ids.toList().groupBy { id -> radarSizingFor(manager, id) }
            var anyUpdated = false
            var anyStaleShown = false
            var lastOutcome = Outcome.UNAVAILABLE
            for ((sizing, groupIds) in groups) {
                val target = sizing.bakeSize
                val outcome = when (
                    val baked = RadarWidgetCompositor.bake(
                        place, now, fetcher, now.toEpochMilli(),
                        target.widthPx, target.heightPx
                    )
                ) {
                    is RadarWidgetBakeResult.Success -> {
                        RadarWidgetCache.save(context, baked.bitmap, baked.label, baked.frameTimeMs)
                        setHasFailedBake(context, failed = false)
                        Log.d(
                            TAG,
                            "radar widget updated: ${baked.label} " +
                                "at ${target.widthPx}x${target.heightPx}"
                        )
                        groupIds.forEach { id ->
                            manager.updateAppWidget(
                                id,
                                WidgetRemoteViews.buildRadar(
                                    context, baked.bitmap, baked.label,
                                    showEmptyPrompt = false, sizing = sizing
                                )
                            )
                        }
                        Outcome.UPDATED
                    }
                    is RadarWidgetBakeResult.Failed -> {
                        Log.d(
                            TAG,
                            "radar widget bake failed: ${baked.reason}; " +
                                "showing stale or unavailable"
                        )
                        renderStaleOrUnavailable(
                            context, manager, groupIds.toIntArray(), sizing
                        )
                    }
                }
                if (outcome == Outcome.UPDATED) anyUpdated = true
                if (outcome == Outcome.STALE_SHOWN) anyStaleShown = true
                lastOutcome = outcome
            }
            return when {
                anyUpdated -> Outcome.UPDATED
                anyStaleShown -> Outcome.STALE_SHOWN
                else -> lastOutcome
            }
        } finally {
            fetcher.close()
        }
    }

    /**
     * One widget's sizing from the manager's options. A
     * missing/unreadable bundle reports 0x0, which [WidgetSizing]
     * maps to today's rendering (the default sizing) — a widget
     * never bakes at a degenerate size for a missing bundle.
     */
    private fun radarSizingFor(manager: AppWidgetManager, appWidgetId: Int): RadarWidgetSizing {
        val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull()
        val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        return radarWidgetSizing(width, height)
    }

    /**
     * The stale path: the last baked image with " · STALE" on its
     * label, or the empty-state wording when there has never been a
     * bake. The cached label already states its frame
     * ("LIVE NOW · HH:MM"); appending " · STALE" is the honest
     * re-show — the pixels are old and the label says so. The
     * no-cache wording distinguishes waiting from unavailable
     * (Item 5): "WAITING FOR RADAR" on the first failure (a retry
     * is pending), "RADAR UNAVAILABLE" once a bake has already
     * failed and left nothing to show. Wording-only: the centred
     * empty view's text is fixed in the layout (Worker B), so the
     * label bar carries the state until the layout can carry it
     * centred.
     */
    private fun renderStaleOrUnavailable(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        sizing: RadarWidgetSizing = defaultRadarWidgetSizing()
    ): Outcome {
        val cached = RadarWidgetCache.load(context)
        return when (radarWidgetFailedBakeOutcome(cached != null)) {
            RadarWidgetFailedBakeOutcome.STALE_SHOWN -> {
                val staleLabel = "${cached!!.label} · STALE"
                ids.forEach { id ->
                    manager.updateAppWidget(
                        id,
                        WidgetRemoteViews.buildRadar(
                            context, cached.bitmap, staleLabel,
                            showEmptyPrompt = false, sizing = sizing
                        )
                    )
                }
                Outcome.STALE_SHOWN
            }
            RadarWidgetFailedBakeOutcome.UNAVAILABLE -> {
                val hasFailedBefore = hasFailedBakeBefore(context)
                val label = radarWidgetEmptyStateLabel(hasFailedBefore)
                setHasFailedBake(context, failed = true)
                ids.forEach { id ->
                    manager.updateAppWidget(
                        id,
                        WidgetRemoteViews.buildRadar(
                            context, null, label,
                            showEmptyPrompt = false, sizing = sizing
                        )
                    )
                }
                Outcome.UNAVAILABLE
            }
        }
    }

    private fun hasFailedBakeBefore(context: Context): Boolean = runCatching {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HAS_FAILED_BAKE, false)
    }.getOrDefault(false)

    private fun setHasFailedBake(context: Context, failed: Boolean) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_HAS_FAILED_BAKE, failed).apply()
        }
    }
}
