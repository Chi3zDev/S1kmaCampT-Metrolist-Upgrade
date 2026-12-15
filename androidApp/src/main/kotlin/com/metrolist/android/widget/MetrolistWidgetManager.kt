/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.os.BundleCompat
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.metrolist.android.R
import com.metrolist.android.playback.MusicService
import com.metrolist.android.ui.theme.extractThemeColor
import com.metrolist.shared.discord.DiscordDefaults
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

class MetrolistWidgetManager(
    private val context: Context,
    private val playlistWidgetManager: PlaylistWidgetManager,
    private val imageLoader: ImageLoader,
) {
    private val updateMutex = Mutex()
    private var cachedArtworkUri: String? = null
    private var cachedAlbumArt: Bitmap? = null
    private var cachedRoundedArt: Bitmap? = null
    private var cachedDiscArt: Bitmap? = null
    private var cachedCardArt: Bitmap? = null
    private var cachedAvatarArt: Bitmap? = null
    private var cachedWideCardArt: Bitmap? = null
    private var cachedArtworkSeed: Color? = null
    private val roundedDefaultIcon by lazy { getRoundedCornerBitmap(appIconBitmap()) }
    private val avatarDefaultIcon by lazy { getCircleArtworkBitmap(appIconBitmap()) }
    private var transportBucket = -1L

    private val progressDemand = MutableStateFlow(false)
    internal val hasProgressWidgets = progressDemand.asStateFlow()
    private var publishedPlayback: Pair<String?, Long>? = null
    private val progressBuckets = mutableMapOf<Int, Long>()
    private val musicWidgetViews = mutableMapOf<Int, MusicWidgetRemoteViews>()

    @Volatile
    private var lastControls = WidgetControls()

    @Volatile
    private var lastSongId: String? = null

    @Volatile
    private var lastWidgetState =
        WidgetState(
            title = context.getString(R.string.not_playing),
            artist = context.getString(R.string.tap_to_play),
            artworkUri = null,
            isPlaying = false,
            isLiked = false,
            duration = 0,
            currentPosition = 0,
        )

    internal fun refreshProgressDemand() {
        val manager = AppWidgetManager.getInstance(context)
        val music = manager.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
        val playlists = manager.getAppWidgetIds(ComponentName(context, PlaylistWidgetReceiver::class.java))
        val transport =
            manager.getAppWidgetIds(ComponentName(context, ExpressiveWidgetReceiver::class.java)).isNotEmpty() ||
                manager.getAppWidgetIds(ComponentName(context, TurntableWidgetReceiver::class.java)).isNotEmpty()
        progressDemand.value = transport || music.any { id ->
            val options = manager.getAppWidgetOptions(id)
            widgetSizes(options).any { (width, height) ->
                musicWidgetSizePolicy(width, height, context.resources.configuration.fontScale).layout.showsProgress
            }
        } ||
            playlists.any { id ->
                manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= PLAYLIST_WIDGET_COMPACT_MAX_WIDTH_DP
            }
    }

    internal suspend fun updateProgress(
        songId: String,
        playbackInstanceId: Long,
        duration: Long,
        position: Long,
    ) = updateMutex.withLock {
        if (publishedPlayback != (songId to playbackInstanceId)) return@withLock
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
        progressBuckets.keys.retainAll(ids.toSet())
        musicWidgetViews.keys.retainAll(ids.toSet())
        lastWidgetState = lastWidgetState.copy(duration = duration, currentPosition = position)
        val bucket = position.coerceAtLeast(0L) / 1000L
        ids.forEach { id ->
            val previous = progressBuckets[id] ?: return@forEach
            if (previous == bucket) return@forEach
            val snapshot = musicWidgetViews[id] ?: return@forEach
            if (snapshot.sizes != widgetSizes(manager.getAppWidgetOptions(id))) return@forEach
            // Android merges only top-level actions, so wrapped layouts need their complete tree.
            if (safeUpdateAppWidget(manager, id, snapshot.create(duration, position))) {
                progressBuckets[id] = bucket
            }
        }
        if (bucket != transportBucket) {
            val expressive = manager.getAppWidgetIds(ComponentName(context, ExpressiveWidgetReceiver::class.java))
            val turntable = manager.getAppWidgetIds(ComponentName(context, TurntableWidgetReceiver::class.java))
            if (expressive.isNotEmpty() || turntable.isNotEmpty()) {
                transportBucket = bucket
                val state = lastWidgetState
                val albumArt = getCachedAlbumArt(state.artworkUri)
                renderTransportWidgets(manager, expressive, turntable, albumArt, resolveSchemesForArtwork(albumArt), state, lastControls)
            }
        }
        playlistWidgetManager.updateProgress(duration, position)
        refreshProgressDemand()
    }

    internal suspend fun updateWidgets(
        title: String,
        artist: String,
        artworkUri: String?,
        isPlaying: Boolean,
        isLiked: Boolean,
        duration: Long = 0,
        currentPosition: Long = 0,
        controls: WidgetControls = WidgetControls(),
        songId: String? = null,
        playbackInstanceId: Long = 0,
    ) = updateMutex.withLock {
        publishedPlayback = null
        lastWidgetState = WidgetState(title, artist, artworkUri, isPlaying, isLiked, duration, currentPosition)
        lastControls = controls
        lastSongId = songId
        renderPlaybackWidgets()
        try {
            playlistWidgetManager.updateWidgets(title, artist, artworkUri, isPlaying, isLiked, duration, currentPosition, controls)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.w(error, "Failed to update playlist widgets")
        }
        publishedPlayback = songId to playbackInstanceId
        refreshProgressDemand()
    }

    private suspend fun renderPlaybackWidgets() =
        withContext(Dispatchers.IO) {
            val (title, artist, artworkUri, _, isLiked, duration, currentPosition) = lastWidgetState
            val controls = lastControls
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val musicWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
            val expressiveWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, ExpressiveWidgetReceiver::class.java))
            val turntableWidgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TurntableWidgetReceiver::class.java))
            musicWidgetViews.keys.retainAll(musicWidgetIds.toSet())
            if (musicWidgetIds.isNotEmpty() || expressiveWidgetIds.isNotEmpty() || turntableWidgetIds.isNotEmpty()) {
                val albumArt = getCachedAlbumArt(artworkUri)
                val schemes = resolveSchemesForArtwork(albumArt)
                progressBuckets.clear()
                musicWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val snapshot =
                        createRemoteViewsForSize(
                            options = options,
                            title = title,
                            artist = artist,
                            albumArt = albumArt,
                            isLiked = isLiked,
                            duration = duration,
                            currentPosition = currentPosition,
                            controls = controls,
                            schemes = schemes,
                        )
                    if (safeUpdateAppWidget(appWidgetManager, widgetId, snapshot.create())) {
                        musicWidgetViews[widgetId] = snapshot
                        if (duration > 0 &&
                            widgetSizes(options).any { (width, height) ->
                                musicWidgetSizePolicy(width, height, context.resources.configuration.fontScale).layout.showsProgress
                            }
                        ) {
                            progressBuckets[widgetId] = currentPosition.coerceAtLeast(0L) / 1000L
                        }
                    }
                }

                transportBucket = currentPosition.coerceAtLeast(0L) / 1000L
                renderTransportWidgets(
                    appWidgetManager,
                    expressiveWidgetIds,
                    turntableWidgetIds,
                    albumArt,
                    schemes,
                    lastWidgetState,
                    controls,
                )
            }
        }

    internal suspend fun refreshWidgetsTheme() {
        updateMutex.withLock {
            if (MusicService.isRunning) {
                renderPlaybackWidgets()
                playlistWidgetManager.refreshWidgetsFromLastState()
            } else {
                lastWidgetState = idleWidgetState()
                lastControls = WidgetControls()
                publishedPlayback = null
                renderPlaybackWidgets()
                playlistWidgetManager.updateIdleWidgets()
            }
            refreshProgressDemand()
        }
        RecognizerWidgets.update(context)
    }

    suspend fun updateIdleMusicWidgets(appWidgetIds: IntArray) =
        updateMutex.withLock {
            if (appWidgetIds.isEmpty() || MusicService.isRunning) return@withLock
            publishedPlayback = null
            withContext(Dispatchers.IO) {
                updateMusicWidgets(appWidgetIds, idleWidgetState())
            }
        }

    suspend fun updateIdleExpressiveWidgets(appWidgetIds: IntArray) =
        updateMutex.withLock {
            if (appWidgetIds.isEmpty() || MusicService.isRunning) return@withLock
            withContext(Dispatchers.IO) {
                val state = idleWidgetState()
                val albumArt = getCachedAlbumArt(state.artworkUri)
                renderTransportWidgets(
                    AppWidgetManager.getInstance(context),
                    appWidgetIds,
                    IntArray(0),
                    albumArt,
                    resolveSchemesForArtwork(albumArt),
                    state,
                    WidgetControls(),
                )
            }
        }

    private suspend fun updateMusicWidgets(
        appWidgetIds: IntArray,
        state: WidgetState,
    ) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val albumArt = getCachedAlbumArt(state.artworkUri)
        val schemes = resolveSchemesForArtwork(albumArt)
        appWidgetIds.forEach { widgetId ->
            val snapshot =
                createRemoteViewsForSize(
                    options = appWidgetManager.getAppWidgetOptions(widgetId),
                    title = state.title,
                    artist = state.artist,
                    albumArt = albumArt,
                    isLiked = state.isLiked,
                    duration = state.duration,
                    currentPosition = state.currentPosition,
                    controls = WidgetControls(),
                    schemes = schemes,
                )
            if (safeUpdateAppWidget(appWidgetManager, widgetId, snapshot.create())) {
                musicWidgetViews[widgetId] = snapshot
            }
        }
    }

    suspend fun updateIdleTurntableWidgets(appWidgetIds: IntArray) =
        updateMutex.withLock {
            if (appWidgetIds.isEmpty() || MusicService.isRunning) return@withLock
            withContext(Dispatchers.IO) {
                updateTurntableWidgets(appWidgetIds, idleWidgetState())
            }
        }

    private suspend fun updateTurntableWidgets(
        appWidgetIds: IntArray,
        state: WidgetState,
    ) {
        val albumArt = getCachedAlbumArt(state.artworkUri)
        renderTransportWidgets(
            AppWidgetManager.getInstance(context),
            IntArray(0),
            appWidgetIds,
            albumArt,
            resolveSchemesForArtwork(albumArt),
            state,
            WidgetControls(),
        )
    }

    private fun safeUpdateAppWidget(
        appWidgetManager: AppWidgetManager,
        widgetId: Int,
        views: RemoteViews,
    ): Boolean =
        try {
            appWidgetManager.updateAppWidget(widgetId, views)
            true
        } catch (error: Exception) {
            Timber.w(error, "Failed to update widget %d", widgetId)
            false
        }

    private fun idleWidgetState() =
        WidgetState(
            title = context.getString(R.string.not_playing),
            artist = context.getString(R.string.tap_to_play),
            artworkUri = null,
            isPlaying = false,
            isLiked = false,
            duration = 0,
            currentPosition = 0,
        )

    private fun resolveSchemesForArtwork(albumArt: Bitmap?): WidgetColorSchemes {
        val config = WidgetThemeConfig.fromSettings()
        val seed =
            if (config.materialYouEnabled && config.dynamicTheme) {
                cachedArtworkSeed ?: albumArt?.extractThemeColor()?.also { cachedArtworkSeed = it }
            } else {
                null
            }
        return resolveWidgetColorSchemes(context, seed, config)
    }

    private fun createRemoteViewsForSize(
        options: Bundle,
        title: String,
        artist: String,
        albumArt: Bitmap?,
        isLiked: Boolean,
        duration: Long,
        currentPosition: Long,
        controls: WidgetControls,
        schemes: WidgetColorSchemes,
    ): MusicWidgetRemoteViews {
        val fraction = progressFraction(duration, currentPosition)
        var sliderLayers: WidgetProgressLayers? = null
        var glassLayers: WidgetProgressLayers? = null

        fun create(
            width: Int,
            height: Int,
        ): RemoteViews {
            val policy = musicWidgetSizePolicy(width, height, context.resources.configuration.fontScale)
            val views =
                when (policy.layout) {
                    MusicWidgetLayout.CONTROLS -> {
                        RemoteViews(context.packageName, R.layout.widget_compact_controls)
                    }

                    MusicWidgetLayout.COMPACT, MusicWidgetLayout.PLAYER -> {
                        val layers =
                            if (duration > 0) {
                                glassLayers ?: renderGlassProgressLayers(fraction).also { glassLayers = it }
                            } else {
                                null
                            }
                        createPlayerRemoteViews(title, artist, albumArt, duration, layers)
                    }

                    MusicWidgetLayout.SQUARE -> {
                        val layers =
                            if (duration > 0) {
                                sliderLayers ?: renderLinearSliderLayers(fraction).also { sliderLayers = it }
                            } else {
                                null
                            }
                        createCompactSquareRemoteViews(
                            title,
                            artist,
                            albumArt,
                            duration,
                            currentPosition,
                            layers,
                            policy.showArtwork,
                            schemes,
                        )
                    }
                }
            bindMusicControls(views, policy.layout, controls, isLiked)
            bindMusicColors(views, policy.layout, controls.playbackRequested, isLiked, schemes)
            applyResponsiveInsetPadding(views, policy.layout, width, height)
            return views
        }
        return remoteViewsForSizes(options, ::create)
    }

    private fun applyResponsiveInsetPadding(
        views: RemoteViews,
        layout: MusicWidgetLayout,
        width: Int,
        height: Int,
    ) {
        val density = context.resources.displayMetrics.density
        when (layout) {
            MusicWidgetLayout.CONTROLS,
            -> {
                // Keep 1-row pill widgets a sleek capsule vertically centered inside tall launcher rows.
                val targetPillHeight = maxOf(68f, 20f + 34f * context.resources.configuration.fontScale)
                val verticalDp = ((height - targetPillHeight) / 2f).coerceAtLeast(0f)
                val verticalPx = (verticalDp * density).roundToInt()
                views.setViewPadding(android.R.id.background, 0, verticalPx, 0, verticalPx)
            }

            MusicWidgetLayout.SQUARE -> {
                // Keep 2x2 cards close to expressive squircle proportions on extra-tall 5x5 grids.
                val maxCardHeight = maxOf(width * 1.28f, 196f)
                val verticalDp = ((height - maxCardHeight) / 2f).coerceAtLeast(0f)
                val verticalPx = (verticalDp * density).roundToInt()
                views.setViewPadding(android.R.id.background, 0, verticalPx, 0, verticalPx)
            }

            MusicWidgetLayout.COMPACT,
            MusicWidgetLayout.PLAYER,
            -> {
                // The glass card keeps a fixed height inside tall launcher rows instead of stretching.
                val cardHeight = maxOf(112f, 70f + 40f * context.resources.configuration.fontScale)
                val verticalDp = ((height - cardHeight) / 2f).coerceAtLeast(0f)
                val verticalPx = (verticalDp * density).roundToInt()
                views.setViewPadding(android.R.id.background, 0, verticalPx, 0, verticalPx)
            }
        }
    }

    private fun widgetSizes(options: Bundle): List<Pair<Int, Int>> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            if (!sizes.isNullOrEmpty()) return sizes.map { it.width.toInt() to it.height.toInt() }.distinct()
        }
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minWidth)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minHeight)
        return listOf(maxWidth to minHeight, minWidth to maxHeight)
    }

    private fun remoteViewsForSizes(
        options: Bundle,
        create: (Int, Int) -> RemoteViews,
    ): MusicWidgetRemoteViews {
        val sizes = widgetSizes(options)
        val useSizeMap =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java).isNullOrEmpty()
        return MusicWidgetRemoteViews(context, sizes, sizes.map { (width, height) -> create(width, height) }, useSizeMap)
    }

    private fun bindMusicControls(
        views: RemoteViews,
        layout: MusicWidgetLayout,
        controls: WidgetControls,
        isLiked: Boolean,
    ) {
        fun bind(
            id: Int,
            label: Int,
            enabled: Boolean,
            action: String,
            requestCode: Int,
        ) {
            views.setContentDescription(id, context.getString(label))
            views.setBoolean(id, "setEnabled", enabled)
            views.setOnClickPendingIntent(id, getMusicWidgetIntent(action, requestCode))
        }

        val playbackRequested = controls.playbackRequested
        val label = if (playbackRequested) R.string.pause else R.string.play
        bind(R.id.widget_prev_container, R.string.previous, controls.canPrevious, MusicWidgetReceiver.ACTION_PREVIOUS, 1)
        bind(R.id.widget_play_pause_container, label, controls.canPlayPause, MusicWidgetReceiver.ACTION_PLAY_PAUSE, 2)
        bind(R.id.widget_next_container, R.string.next, controls.canNext, MusicWidgetReceiver.ACTION_NEXT, 3)

        views.setImageViewResource(
            R.id.widget_play_pause,
            if (playbackRequested) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )

        val glass = layout == MusicWidgetLayout.COMPACT || layout == MusicWidgetLayout.PLAYER
        if (glass) {
            bind(
                R.id.widget_like_container,
                if (isLiked) R.string.unlike else R.string.action_like,
                controls.canLike,
                MusicWidgetReceiver.ACTION_LIKE,
                4,
            )
            views.setImageViewResource(
                R.id.widget_like_button,
                if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
            )
            views.setInt(R.id.widget_like_button, "setImageAlpha", if (controls.canLike) 255 else 97)
        } else {
            views.setImageViewBitmap(R.id.widget_play_background, cookie12MaskBitmap())
        }
        views.setInt(R.id.widget_prev, "setImageAlpha", if (controls.canPrevious) 255 else 97)
        views.setInt(R.id.widget_next, "setImageAlpha", if (controls.canNext) 255 else 97)
        views.setInt(R.id.widget_play_pause, "setImageAlpha", if (controls.canPlayPause) 255 else 97)
        views.setOnClickPendingIntent(android.R.id.background, getOpenAppIntent())
    }

    private fun bindMusicColors(
        views: RemoteViews,
        layout: MusicWidgetLayout,
        isPlaying: Boolean,
        isLiked: Boolean,
        schemes: WidgetColorSchemes,
    ) {
        views.setWidgetTint(context, R.id.widget_surface_background, schemes, ::widgetSurfaceRole)

        when (layout) {
            MusicWidgetLayout.CONTROLS -> {
                views.setWidgetTint(context, R.id.widget_prev, schemes) { it.onSurface }
                views.setWidgetTint(context, R.id.widget_next, schemes) { it.onSurface }
                views.setWidgetTint(context, R.id.widget_play_background, schemes) {
                    if (isPlaying) it.primary else it.primaryContainer
                }
                views.setWidgetTint(context, R.id.widget_play_pause, schemes) {
                    if (isPlaying) it.onPrimary else it.onPrimaryContainer
                }
            }

            MusicWidgetLayout.COMPACT, MusicWidgetLayout.PLAYER -> {
                views.setInt(R.id.widget_surface_background, "setImageAlpha", GLASS_SURFACE_ALPHA)
                views.setWidgetTextColor(context, R.id.widget_song_title, schemes) { it.onSurface }
                views.setWidgetTextColor(context, R.id.widget_artist_name, schemes) { it.onSurfaceVariant }
                views.setWidgetTint(context, R.id.widget_prev, schemes) { it.onSurface }
                views.setWidgetTint(context, R.id.widget_next, schemes) { it.onSurface }
                views.setWidgetTint(context, R.id.widget_play_pause, schemes) { it.onSurface }
                views.setWidgetTint(context, R.id.widget_like_background, schemes) {
                    if (isLiked) it.tertiary else it.secondaryContainer
                }
                views.setWidgetTint(context, R.id.widget_like_button, schemes) {
                    if (isLiked) it.onTertiary else it.onSecondaryContainer
                }
                views.setWidgetTint(context, R.id.widget_progress_track, schemes) { it.onSurface }
                views.setWidgetTint(context, R.id.widget_progress_fill, schemes) { it.onSurface }
            }

            MusicWidgetLayout.SQUARE -> {
                views.setWidgetTint(context, R.id.widget_prev_background, schemes) { it.tertiaryContainer }
                views.setWidgetTint(context, R.id.widget_next_background, schemes) { it.tertiaryContainer }
                views.setWidgetTint(context, R.id.widget_prev, schemes) { it.onTertiaryContainer }
                views.setWidgetTint(context, R.id.widget_next, schemes) { it.onTertiaryContainer }
                views.setWidgetTint(context, R.id.widget_play_background, schemes) {
                    if (isPlaying) it.primary else it.primaryContainer
                }
                views.setWidgetTint(context, R.id.widget_play_pause, schemes) {
                    if (isPlaying) it.onPrimary else it.onPrimaryContainer
                }
                views.setWidgetTint(context, R.id.widget_progress_track, schemes) { it.secondaryContainer }
                views.setWidgetTint(context, R.id.widget_progress_fill, schemes) { it.primary }
                views.setWidgetTextColor(context, R.id.widget_square_time, schemes) { it.onSurfaceVariant }
                views.setWidgetTextColor(context, R.id.widget_square_song_title, schemes) { it.onSurface }
                views.setWidgetTextColor(context, R.id.widget_square_artist_name, schemes) { it.onSurfaceVariant }
            }
        }
    }

    private fun createPlayerRemoteViews(
        title: String,
        artist: String,
        albumArt: Bitmap?,
        duration: Long,
        progressLayers: WidgetProgressLayers?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_music_player)
        views.setTextViewText(R.id.widget_song_title, title)
        views.setTextViewText(R.id.widget_artist_name, artist)
        views.setImageViewBitmap(R.id.widget_album_art, getCachedRoundedArt(albumArt) ?: roundedDefaultIcon)
        if (duration > 0 && progressLayers != null) {
            views.setViewVisibility(R.id.widget_progress_container, View.VISIBLE)
            views.setImageViewBitmap(R.id.widget_progress_track, progressLayers.track)
            views.setImageViewBitmap(R.id.widget_progress_fill, progressLayers.active)
        } else {
            views.setViewVisibility(R.id.widget_progress_container, View.INVISIBLE)
        }
        views.setContentDescription(R.id.widget_album_art, context.getString(R.string.widget_track_description, title, artist))
        views.setOnClickPendingIntent(R.id.widget_album_art, getOpenAppIntent())
        return views
    }

    private fun createCompactSquareRemoteViews(
        title: String,
        artist: String,
        albumArt: Bitmap?,
        duration: Long,
        currentPosition: Long,
        progressLayers: WidgetProgressLayers?,
        showArtwork: Boolean,
        schemes: WidgetColorSchemes,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_square)
        views.setViewVisibility(R.id.widget_square_album_art, if (showArtwork) View.VISIBLE else View.GONE)
        views.setImageViewBitmap(
            R.id.widget_square_album_art,
            getCachedWideCardArtwork(albumArt) ?: getWideCardDefaultIcon(schemes),
        )
        views.setTextViewText(R.id.widget_square_song_title, title)
        views.setTextViewText(R.id.widget_square_artist_name, artist)
        if (duration > 0 && progressLayers != null) {
            views.setViewVisibility(R.id.widget_progress_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_square_idle_section, View.GONE)
            views.setImageViewBitmap(R.id.widget_progress_track, progressLayers.track)
            views.setImageViewBitmap(R.id.widget_progress_fill, progressLayers.active)
            views.setTextViewText(R.id.widget_square_time, formatWidgetTimePair(context, currentPosition, duration))
        } else {
            views.setViewVisibility(R.id.widget_progress_container, View.GONE)
            views.setViewVisibility(R.id.widget_square_idle_section, View.VISIBLE)
        }
        views.setContentDescription(
            R.id.widget_square_album_art,
            context.getString(R.string.widget_track_description, title, artist),
        )
        views.setOnClickPendingIntent(R.id.widget_square_album_art, getOpenAppIntent())
        return views
    }

    private fun renderTransportWidgets(
        appWidgetManager: AppWidgetManager,
        expressiveWidgetIds: IntArray,
        turntableWidgetIds: IntArray,
        albumArt: Bitmap?,
        schemes: WidgetColorSchemes,
        state: WidgetState,
        controls: WidgetControls,
    ) {
        if (expressiveWidgetIds.isNotEmpty()) {
            val discArt = getCachedDiscArt(albumArt) ?: createDiscPlaceholder(schemes)
            expressiveWidgetIds.forEach { widgetId ->
                safeUpdateAppWidget(
                    appWidgetManager,
                    widgetId,
                    createExpressiveRemoteViewsForSize(appWidgetManager.getAppWidgetOptions(widgetId), discArt, controls, schemes, state),
                )
            }
        }
        if (turntableWidgetIds.isNotEmpty()) {
            val cardArt = getCachedCardArt(albumArt) ?: createCardPlaceholder(schemes)
            val avatar = getCachedAvatarArt(albumArt) ?: avatarDefaultIcon
            turntableWidgetIds.forEach { widgetId ->
                safeUpdateAppWidget(
                    appWidgetManager,
                    widgetId,
                    createTurntableRemoteViewsForSize(
                        appWidgetManager.getAppWidgetOptions(widgetId),
                        cardArt,
                        avatar,
                        controls,
                        schemes,
                        state,
                    ),
                )
            }
        }
    }

    private fun createExpressiveRemoteViewsForSize(
        options: Bundle,
        discArt: Bitmap,
        controls: WidgetControls,
        schemes: WidgetColorSchemes,
        state: WidgetState,
    ): RemoteViews =
        remoteViewsForSizes(options) { width, height ->
            createExpressiveRemoteViews(discArt, controls, schemes, state).apply {
                val (horizontal, vertical) = turntableWidgetPadding(width, height)
                val density = context.resources.displayMetrics.density
                val horizontalPx = (horizontal * density).roundToInt()
                val verticalPx = (vertical * density).roundToInt()
                setViewPadding(android.R.id.background, horizontalPx, verticalPx, horizontalPx, verticalPx)
            }
        }.create()

    private fun createExpressiveRemoteViews(
        discArt: Bitmap,
        controls: WidgetControls,
        schemes: WidgetColorSchemes,
        state: WidgetState,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_expressive)
        val playbackRequested = controls.playbackRequested
        val label = if (playbackRequested) R.string.pause else R.string.play
        val scheme = schemes.current(context)

        views.setImageViewBitmap(R.id.widget_expressive_artwork, discArt)
        views.setTextViewText(R.id.widget_expressive_title, state.title)
        views.setTextViewText(R.id.widget_expressive_artist, state.artist)
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (playbackRequested) R.drawable.ic_widget_equalizer else R.drawable.ic_widget_play,
        )
        if (state.duration > 0) {
            val layers = renderGlassProgressLayers(progressFraction(state.duration, state.currentPosition))
            views.setViewVisibility(R.id.widget_progress_container, View.VISIBLE)
            views.setImageViewBitmap(R.id.widget_progress_track, layers.track)
            views.setImageViewBitmap(R.id.widget_progress_fill, layers.active)
            val position = formatWidgetDuration(context, state.currentPosition)
            val total = formatWidgetDuration(context, state.duration)
            val time = SpannableStringBuilder(position)
            time.setSpan(StyleSpan(Typeface.BOLD), 0, time.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            time.setSpan(ForegroundColorSpan(scheme.onSurface.toArgb()), 0, time.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            time.append(" / $total")
            views.setTextViewText(R.id.widget_expressive_time, time)
        } else {
            views.setViewVisibility(R.id.widget_progress_container, View.INVISIBLE)
            views.setTextViewText(R.id.widget_expressive_time, "")
        }

        views.setWidgetTint(context, R.id.widget_surface_background, schemes, ::widgetSurfaceRole)
        views.setWidgetTextColor(context, R.id.widget_expressive_title, schemes) { it.onSurface }
        views.setWidgetTextColor(context, R.id.widget_expressive_artist, schemes) { it.onSurfaceVariant }
        views.setWidgetTextColor(context, R.id.widget_expressive_time, schemes) { it.onSurfaceVariant }
        views.setWidgetTint(context, R.id.widget_progress_track, schemes) { it.onSurface }
        views.setWidgetTint(context, R.id.widget_progress_fill, schemes) { it.onSurface }
        views.setWidgetTint(context, R.id.widget_play_pause, schemes) { if (playbackRequested) it.onSurfaceVariant else it.onSurface }
        views.setWidgetTint(context, R.id.widget_prev, schemes) { it.onSurfaceVariant }
        views.setWidgetTint(context, R.id.widget_next, schemes) { it.onSurfaceVariant }

        val playPauseIntent = getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PLAY_PAUSE, 20)
        views.setContentDescription(R.id.widget_play_pause_container, context.getString(label))
        views.setBoolean(R.id.widget_play_pause_container, "setEnabled", controls.canPlayPause)
        views.setOnClickPendingIntent(R.id.widget_play_pause_container, playPauseIntent)
        views.setBoolean(R.id.widget_expressive_artwork, "setEnabled", controls.canPlayPause)
        views.setOnClickPendingIntent(R.id.widget_expressive_artwork, playPauseIntent)
        views.setContentDescription(R.id.widget_prev_container, context.getString(R.string.previous))
        views.setBoolean(R.id.widget_prev_container, "setEnabled", controls.canPrevious)
        views.setOnClickPendingIntent(
            R.id.widget_prev_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_PREVIOUS, 21),
        )
        views.setContentDescription(R.id.widget_next_container, context.getString(R.string.next))
        views.setBoolean(R.id.widget_next_container, "setEnabled", controls.canNext)
        views.setOnClickPendingIntent(
            R.id.widget_next_container,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_NEXT, 22),
        )
        views.setInt(R.id.widget_prev, "setImageAlpha", if (controls.canPrevious) 255 else 97)
        views.setInt(R.id.widget_next, "setImageAlpha", if (controls.canNext) 255 else 97)
        views.setOnClickPendingIntent(android.R.id.background, getOpenAppIntent())
        return views
    }

    private fun createTurntableRemoteViewsForSize(
        options: Bundle,
        cardArt: Bitmap,
        avatar: Bitmap,
        controls: WidgetControls,
        schemes: WidgetColorSchemes,
        state: WidgetState,
    ): RemoteViews =
        remoteViewsForSizes(options) { width, height ->
            createTurntableRemoteViews(cardArt, avatar, controls, schemes, state).apply {
                val (horizontal, vertical) = turntableWidgetPadding(width, height)
                val density = context.resources.displayMetrics.density
                val horizontalPx = (horizontal * density).roundToInt()
                val verticalPx = (vertical * density).roundToInt()
                setViewPadding(android.R.id.background, horizontalPx, verticalPx, horizontalPx, verticalPx)
            }
        }.create()

    private fun createTurntableRemoteViews(
        cardArt: Bitmap,
        avatar: Bitmap,
        controls: WidgetControls,
        schemes: WidgetColorSchemes,
        state: WidgetState,
    ): RemoteViews {
        val isLiked = state.isLiked
        val views = RemoteViews(context.packageName, R.layout.widget_turntable)
        views.setImageViewBitmap(R.id.widget_turntable_album_art, cardArt)
        views.setImageViewBitmap(R.id.widget_turntable_avatar, avatar)
        views.setTextViewText(R.id.widget_turntable_title, state.title)
        views.setTextViewText(R.id.widget_turntable_artist, state.artist)
        views.setImageViewResource(
            R.id.widget_turntable_play_pause,
            if (controls.playbackRequested) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        views.setImageViewResource(
            R.id.widget_turntable_like_icon,
            if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
        )
        if (state.duration > 0) {
            val layers = renderGlassProgressLayers(progressFraction(state.duration, state.currentPosition))
            views.setViewVisibility(R.id.widget_turntable_progress_container, View.VISIBLE)
            views.setImageViewBitmap(R.id.widget_turntable_progress_track, layers.track)
            views.setImageViewBitmap(R.id.widget_turntable_progress_fill, layers.active)
            views.setInt(R.id.widget_turntable_progress_track, "setColorFilter", AndroidColor.WHITE)
            views.setInt(R.id.widget_turntable_progress_fill, "setColorFilter", AndroidColor.WHITE)
            views.setTextViewText(R.id.widget_turntable_time_current, formatWidgetDuration(context, state.currentPosition))
            views.setTextViewText(
                R.id.widget_turntable_time_remaining,
                context.getString(R.string.widget_time_remaining, formatWidgetDuration(context, state.duration - state.currentPosition)),
            )
        } else {
            views.setViewVisibility(R.id.widget_turntable_progress_container, View.INVISIBLE)
        }

        views.setContentDescription(
            R.id.widget_turntable_play_container,
            context.getString(if (controls.playbackRequested) R.string.pause else R.string.play),
        )
        views.setContentDescription(
            R.id.widget_turntable_like_button,
            context.getString(if (isLiked) R.string.unlike else R.string.action_like),
        )
        views.setBoolean(R.id.widget_turntable_play_container, "setEnabled", controls.canPlayPause)
        views.setBoolean(R.id.widget_turntable_prev_button, "setEnabled", controls.canPrevious)
        views.setBoolean(R.id.widget_turntable_next_button, "setEnabled", controls.canNext)
        views.setBoolean(R.id.widget_turntable_like_button, "setEnabled", controls.canLike)
        views.setInt(R.id.widget_turntable_play_pause, "setImageAlpha", if (controls.canPlayPause) 255 else 97)
        views.setInt(R.id.widget_turntable_prev_icon, "setImageAlpha", if (controls.canPrevious) 255 else 97)
        views.setInt(R.id.widget_turntable_next_icon, "setImageAlpha", if (controls.canNext) 255 else 97)
        views.setInt(R.id.widget_turntable_like_icon, "setImageAlpha", if (controls.canLike) 255 else 97)
        views.setOnClickPendingIntent(R.id.widget_turntable_album_art, getOpenAppIntent())
        views.setOnClickPendingIntent(
            R.id.widget_turntable_play_container,
            getMusicWidgetIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_PLAY_PAUSE, 6),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_prev_button,
            getMusicWidgetIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_PREVIOUS, 7),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_next_button,
            getMusicWidgetIntent(TurntableWidgetReceiver.ACTION_TURNTABLE_NEXT, 8),
        )
        views.setOnClickPendingIntent(
            R.id.widget_turntable_like_button,
            getMusicWidgetIntent(MusicWidgetReceiver.ACTION_LIKE, 9),
        )
        views.setOnClickPendingIntent(R.id.widget_turntable_share_button, getShareIntent(state))
        return views
    }

    private fun getShareIntent(state: WidgetState): PendingIntent {
        val songId = lastSongId?.takeIf { YOUTUBE_ID.matches(it) }
        val text = listOfNotNull("${state.title} - ${state.artist}", songId?.let { DiscordDefaults.YOUTUBE_WATCH_URL + it }).joinToString("\n")
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        return PendingIntent.getActivity(
            context,
            30,
            Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private suspend fun getCachedAlbumArt(artworkUri: String?): Bitmap? {
        if (artworkUri != null && artworkUri == cachedArtworkUri && cachedAlbumArt != null) return cachedAlbumArt
        val albumArt = artworkUri?.let { loadAlbumArt(it, 300) }
        cachedArtworkUri = artworkUri
        cachedAlbumArt = albumArt
        cachedRoundedArt = null
        cachedDiscArt = null
        cachedCardArt = null
        cachedAvatarArt = null
        cachedWideCardArt = null
        cachedArtworkSeed = null
        return albumArt
    }

    private fun getCachedRoundedArt(albumArt: Bitmap?): Bitmap? =
        cachedRoundedArt ?: albumArt?.let(::getRoundedCornerBitmap)?.also { cachedRoundedArt = it }

    private fun getCachedDiscArt(albumArt: Bitmap?): Bitmap? =
        cachedDiscArt ?: albumArt?.let(::getDiscArtworkBitmap)?.also { cachedDiscArt = it }

    private fun getCachedCardArt(albumArt: Bitmap?): Bitmap? =
        cachedCardArt ?: albumArt?.let(::getCardArtworkBitmap)?.also { cachedCardArt = it }

    private fun getCachedAvatarArt(albumArt: Bitmap?): Bitmap? =
        cachedAvatarArt ?: albumArt?.let(::getCircleArtworkBitmap)?.also { cachedAvatarArt = it }

    private fun createDiscPlaceholder(schemes: WidgetColorSchemes): Bitmap = getDiscArtworkBitmap(createSquarePlaceholder(schemes))

    private fun createCardPlaceholder(schemes: WidgetColorSchemes): Bitmap = getCardArtworkBitmap(createSquarePlaceholder(schemes))

    private fun createSquarePlaceholder(schemes: WidgetColorSchemes): Bitmap =
        createThemedPlaceholderBitmap(
            width = 360,
            height = 360,
            cornerRadius = 0f,
            backgroundColor = schemes.current(context).primaryContainer.toArgb(),
            iconColor = schemes.current(context).onPrimaryContainer.toArgb(),
        )

    private fun getCachedWideCardArtwork(albumArt: Bitmap?): Bitmap? =
        cachedWideCardArt ?: albumArt?.let(::getWideCardArtworkBitmap)?.also { cachedWideCardArt = it }

    private suspend fun loadAlbumArt(
        artworkUri: String,
        size: Int,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(artworkUri)
                        .size(size, size)
                        .allowHardware(false)
                        .crossfade(false)
                        .build()
                imageLoader.execute(request).image?.toBitmap()
            }.getOrNull()
        }

    private fun appIconBitmap(): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = createBitmap(240, 240)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, 240, 240)
        drawable.draw(canvas)
        return bitmap
    }

    private fun getWideCardDefaultIcon(schemes: WidgetColorSchemes): Bitmap =
        createThemedPlaceholderBitmap(
            width = 280,
            height = 160,
            cornerRadius = 38f,
            backgroundColor = schemes.current(context).primaryContainer.toArgb(),
            iconColor = schemes.current(context).onPrimaryContainer.toArgb(),
        )

    private fun createThemedPlaceholderBitmap(
        width: Int,
        height: Int,
        cornerRadius: Float,
        backgroundColor: Int,
        iconColor: Int,
    ): Bitmap {
        val output = createBitmap(width, height)
        val canvas = Canvas(output)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = backgroundColor
            }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), cornerRadius, cornerRadius, paint)
        AppCompatResources.getDrawable(context, R.drawable.ic_launcher_foreground)?.mutate()?.let { glyph ->
            glyph.setTint(iconColor)
            val iconSize = (minOf(width, height) * 0.9f).roundToInt()
            val left = (width - iconSize) / 2
            val top = (height - iconSize) / 2
            glyph.setBounds(left, top, left + iconSize, top + iconSize)
            glyph.draw(canvas)
        }
        return output
    }

    private fun getOpenAppIntent(): PendingIntent = openAppPendingIntent(context, 0)

    private fun getMusicWidgetIntent(
        action: String,
        requestCode: Int,
    ): PendingIntent = widgetActionPendingIntent(context, action, requestCode)
}

private const val GLASS_SURFACE_ALPHA = 170
private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")
