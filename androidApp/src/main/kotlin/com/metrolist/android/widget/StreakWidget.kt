/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import com.metrolist.android.App
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.streak.calculateListeningStreak
import com.metrolist.android.streak.decodeStreakRecovery
import com.metrolist.android.streak.drawFlameArtwork
import com.metrolist.android.streak.lastListeningStreak
import com.metrolist.android.streak.loadFlameArtwork
import com.metrolist.android.streak.streakLevel
import com.metrolist.android.utils.launchAsync
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

class StreakWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refresh(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        refresh(context)
    }

    private fun refresh(context: Context) {
        launchAsync {
            try {
                (context.applicationContext as App).startup.await()
                StreakWidgets.update(context)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.e(error, "Failed to refresh streak widgets")
            }
        }
    }
}

/** The widget only reads qualifying listening events; it never writes history or recovery data. */
object StreakWidgets : KoinComponent {
    private val database: MusicDatabase by inject()
    private val updateMutex = Mutex()

    private data class Snapshot(
        val current: Int,
        val color: Int,
        val variant: Int,
        val extinguished: Boolean,
        /** Monday to Sunday of the current week. */
        val week: List<Boolean>,
        val todayIndex: Int,
    )

    suspend fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val widgetIds = manager.getAppWidgetIds(ComponentName(context, StreakWidgetReceiver::class.java))
        if (widgetIds.isEmpty()) return
        updateMutex.withLock {
            val snapshot = snapshot()
            val open = openStreakIntent(context)
            val daysLabel = context.getString(R.string.streak_days)
            widgetIds.forEach { widgetId ->
                val bitmap = withContext(Dispatchers.Default) { render(context, snapshot, daysLabel, manager.getAppWidgetOptions(widgetId)) }
                val views = RemoteViews(context.packageName, R.layout.widget_streak)
                views.setImageViewBitmap(R.id.widget_streak_image, bitmap)
                views.setContentDescription(R.id.widget_streak_image, "${snapshot.current} $daysLabel")
                views.setOnClickPendingIntent(R.id.widget_streak_image, open)
                manager.updateAppWidget(widgetId, views)
            }
        }
    }

    private suspend fun snapshot(): Snapshot =
        withContext(Dispatchers.IO) {
            val timestamps = database.dao().qualifyingStreakTimestamps().first()
            val restored = decodeStreakRecovery(Settings.shared.streakRecoveryJson)?.recoveredDays.orEmpty()
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val days =
                (timestamps.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } + restored)
                    .filter { !it.isAfter(today) }
                    .toSet()
            val streak = calculateListeningStreak(timestamps, now, zone, restored)
            val extinguished = days.maxOrNull()?.isBefore(today.minusDays(1)) == true
            val level = streakLevel(if (extinguished) lastListeningStreak(timestamps, now, zone, restored) else streak.current)
            val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
            Snapshot(
                current = streak.current,
                color = if (extinguished) EXTINGUISHED_COLOR else level.color.toArgb(),
                variant = level.flameVariant,
                extinguished = extinguished,
                week = List(7) { monday.plusDays(it.toLong()) in days },
                todayIndex = today.dayOfWeek.value - 1,
            )
        }

    private fun render(
        context: Context,
        snapshot: Snapshot,
        daysLabel: String,
        options: Bundle,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        // Portrait bounds: launchers report the narrowest width together with the tallest height.
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: DEFAULT_SIDE_DP
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_SIDE_DP
        val pixelsPerDp = min(density, MAX_SIDE_PX.toFloat() / max(widthDp, heightDp))
        val width = (widthDp * pixelsPerDp).toInt().coerceAtLeast(1)
        val height = (heightDp * pixelsPerDp).toInt().coerceAtLeast(1)
        val side = min(width, height).toFloat()
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val accent = snapshot.color
        val corner = side * 0.14f
        val centerX = width / 2f

        paint.shader =
            LinearGradient(0f, 0f, 0f, height.toFloat(), ColorUtils.blendARGB(BASE_COLOR, accent, 0.4f), BASE_COLOR, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, paint)
        paint.shader =
            RadialGradient(
                centerX,
                height * 0.3f,
                side * 0.55f,
                ColorUtils.setAlphaComponent(accent, 110),
                ColorUtils.setAlphaComponent(accent, 0),
                Shader.TileMode.CLAMP,
            )
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, paint)
        paint.shader = null

        val border = 1.5f * pixelsPerDp
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = border
        paint.color = ColorUtils.setAlphaComponent(accent, 120)
        canvas.drawRoundRect(border / 2, border / 2, width - border / 2, height - border / 2, corner, corner, paint)
        paint.style = Paint.Style.FILL

        val artwork = loadFlameArtwork(context)[snapshot.variant.coerceIn(0, 6)]
        drawFlameArtwork(canvas, artwork, centerX, height * 0.27f, width * 0.5f, height * 0.4f, snapshot.extinguished)

        fun text(
            value: String,
            y: Float,
            size: Float,
            color: Int,
            font: Typeface,
        ) {
            paint.color = color
            paint.typeface = font
            paint.textSize = size
            paint.textAlign = Paint.Align.CENTER
            val measured = paint.measureText(value)
            val maxWidth = width * 0.88f
            if (measured > maxWidth) paint.textSize = size * maxWidth / measured
            canvas.drawText(value, centerX, y, paint)
        }
        text(snapshot.current.toString(), height * 0.68f, side * 0.27f, Color.WHITE, Typeface.create("sans-serif-black", Typeface.NORMAL))
        text(daysLabel, height * 0.78f, side * 0.075f, ColorUtils.setAlphaComponent(Color.WHITE, 200), Typeface.DEFAULT_BOLD)

        val radius = side * 0.032f
        val dotY = height * 0.89f
        snapshot.week.forEachIndexed { index, counted ->
            val x = centerX + (index - 3) * side * 0.11f
            paint.color = if (counted) accent else ColorUtils.setAlphaComponent(Color.WHITE, 45)
            canvas.drawCircle(x, dotY, radius, paint)
            if (!counted && index == snapshot.todayIndex) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = radius * 0.45f
                paint.color = accent
                canvas.drawCircle(x, dotY, radius, paint)
                paint.style = Paint.Style.FILL
            }
        }
        return bitmap
    }

    private fun openStreakIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_STREAK)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private const val MAX_SIDE_PX = 480
    private const val DEFAULT_SIDE_DP = 160
    private const val REQUEST_OPEN = 710
    private const val BASE_COLOR = 0xFF120A0C.toInt()
    private const val EXTINGUISHED_COLOR = 0xFF8A8A92.toInt()
}
