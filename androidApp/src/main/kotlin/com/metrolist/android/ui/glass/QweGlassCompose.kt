package com.metrolist.android.ui.glass

import android.app.ActivityManager
import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.shared.ui.navigation.LocalNavOverlayCoordinates
import com.metrolist.shared.ui.navigation.LocalNavSharedTransitionScope

/**
 * A single dedicated source; do not wrap every row or sample the host containing glass views.
 *
 * The source is a separate ComposeView, so it is a separate layout tree. A SharedTransitionScope from outside
 * cannot measure nodes in it and crashes, so the content creates its own with NavSharedTransitionLayout.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun QweBackdropSource(
    onViewChanged: (View?) -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val parent = rememberCompositionContext()
    // ComposeView installs platform defaults. Carry the user's appearance density and touch
    // sizing across this view boundary instead of silently resetting pages to system density.
    val density = LocalDensity.current
    val viewConfiguration = LocalViewConfiguration.current
    val minimumInteractiveSize = LocalMinimumInteractiveComponentSize.current
    val latestDensity by rememberUpdatedState(density)
    val latestViewConfiguration by rememberUpdatedState(viewConfiguration)
    val latestMinimumInteractiveSize by rememberUpdatedState(minimumInteractiveSize)
    val latestContentModifier by rememberUpdatedState(contentModifier)
    val latestContent by rememberUpdatedState(content)
    val latestCallback by rememberUpdatedState(onViewChanged)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            val composeView =
                ComposeView(context).apply {
                    setParentCompositionContext(parent)
                    setContent {
                        CompositionLocalProvider(
                            LocalDensity provides latestDensity,
                            LocalViewConfiguration provides latestViewConfiguration,
                            LocalMinimumInteractiveComponentSize provides latestMinimumInteractiveSize,
                            LocalNavSharedTransitionScope provides null,
                            LocalNavOverlayCoordinates provides null,
                        ) {
                            Box(latestContentModifier) { latestContent() }
                        }
                    }
                }
            latestCallback(composeView)
            GuardedSourceHost(context, composeView)
        },
        onRelease = { host ->
            latestCallback(null)
            host.composeView.disposeComposition()
        },
    )
}

/**
 * Hosts the nested source ComposeView. Its layout runs while the outer window draws it, and Compose can throw
 * from there while a navigation transition is changing the page. That must cost one frame of the backdrop, not the app.
 */
private class GuardedSourceHost(
    context: Context,
    val composeView: ComposeView,
) : FrameLayout(context) {
    init {
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun dispatchDraw(canvas: Canvas) {
        try {
            super.dispatchDraw(canvas)
        } catch (error: NullPointerException) {
            Log.w("QweBackdropSource", "Skipped a frame of the backdrop source", error)
        }
    }
}

@Composable
internal fun rememberQweGlassAvailable(
    enabled: Boolean,
    lightMode: Boolean,
): Boolean {
    val context = LocalContext.current
    val lowRam = remember(context) { (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice }
    if (!enabled || !shouldAttemptQweGlass(Build.VERSION.SDK_INT, lowRam, lightMode, hasSource = true)) return false
    return remember {
        // The library's CPU fallback can load nativegauss even on newer Android.
        runCatching { System.loadLibrary("nativegauss") }.isSuccess
    }
}

/**
 * Draws QWEA0's real View-based glass on a separate source, behind Compose controls.
 * Callers must provide a normal surface fallback whenever this returns without a view.
 */
@Composable
internal fun QweGlassOverlay(
    source: View?,
    style: QweGlassStyle,
    radius: Dp,
    tint: Color,
    dynamic: Boolean,
    lightMode: Boolean,
    refractionAllowed: Boolean,
    modifier: Modifier = Modifier,
    blurStrength: Float = 65f,
    sourceRevision: Any? = null,
    onViewChanged: (View?) -> Unit = {},
) {
    if (!rememberQweGlassAvailable(enabled = source != null, lightMode = lightMode)) return
    source ?: return
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    val tintArgb = tint.toArgb()
    val latestCallback by rememberUpdatedState(onViewChanged)
    val viewRef = remember { arrayOfNulls<QweGlassView>(1) }
    LaunchedEffect(sourceRevision) { viewRef[0]?.invalidate() }
    AndroidView(
        // A static wallpaper still needs a new sample when its glass moves during scroll.
        modifier = modifier.onGloballyPositioned { if (!dynamic) viewRef[0]?.invalidate() },
        factory = { context ->
            QweGlassView(context).also { view ->
                viewRef[0] = view
                latestCallback(view)
            }
        },
        update = { view -> view.configure(source, style, radiusPx, tintArgb, dynamic, refractionAllowed, blurStrength) },
        onRelease = { view ->
            view.enableDynamicBackground = false
            view.backdropSource = null
            viewRef[0] = null
            latestCallback(null)
        },
    )
}
