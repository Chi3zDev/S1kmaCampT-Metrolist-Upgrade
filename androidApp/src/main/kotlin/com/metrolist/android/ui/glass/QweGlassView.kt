package com.metrolist.android.ui.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.util.Log
import android.view.MotionEvent
import android.view.View
import com.example.liquidglass.GlassMaterial
import com.example.liquidglass.LiquidGlassView

/**
 * Visual-only QWEA0 surface. The source must be a separate View, not the Compose host containing
 * this surface: sampling an ancestor Compose host can recurse or capture the wrong content.
 * The caller owns the source and must remove this view in lightweight mode.
 */
internal class QweGlassView(
    context: Context,
) : LiquidGlassView(context) {
    private var dynamicRequested = false
    private var aggregatedVisible = true

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        enablePressEffect = false
        enableChromaticAberration = false
        enableChromaticDispersion = false
        enableSensorHighlight = false
        // Compose already draws the card edge. A second QWE rim sits a few pixels inside it and reads as a doubled border.
        edgeHighlightOpacity = 0f
        enableAdaptiveTint = false
    }

    /** Radius is in pixels. The caller may explicitly disable the refractive shader path. */
    fun configure(
        source: View,
        style: QweGlassStyle,
        radiusPx: Float,
        tintArgb: Int,
        dynamic: Boolean,
        refractionAllowed: Boolean = true,
        blurStrength: Float = 65f,
    ) {
        if (source === this || isAncestor(source, this) || isAncestor(this, source)) {
            // Do not fall back to the parent: that can recursively capture the glass itself.
            dynamicRequested = false
            enableDynamicBackground = false
            visibility = View.INVISIBLE
            backdropSource = null
            return
        }
        visibility = View.VISIBLE
        backdropSource = source
        material = if (style == QweGlassStyle.CLEAR) GlassMaterial.CLEAR else GlassMaterial.REGULAR
        useShaderPipeline = refractionAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val requestedBlur = qweBlurAmount(style, blurStrength)
        // QWE adds a base radius even when blurAmount is zero.
        enableBackdropBlur = requestedBlur > 0f
        blurAmount = requestedBlur
        cornerRadius = radiusPx.coerceAtLeast(0f)
        glassTint = tintArgb
        dynamicRequested = dynamic
        updateDynamicState()
        invalidate()
    }

    /**
     * Draws the same QWEA0 glass over a picture instead of a live View, for pictures and videos that are made offscreen.
     * The custom capture uses the library's CPU pipeline, which can be drawn into an ordinary bitmap.
     */
    fun configureOffscreen(
        backdrop: Bitmap,
        style: QweGlassStyle,
        radiusPx: Float,
        tintArgb: Int,
        blurStrength: Float,
    ) {
        dynamicRequested = false
        enableDynamicBackground = false
        material = if (style == QweGlassStyle.CLEAR) GlassMaterial.CLEAR else GlassMaterial.REGULAR
        useShaderPipeline = false
        val requestedBlur = qweBlurAmount(style, blurStrength)
        enableBackdropBlur = requestedBlur > 0f
        blurAmount = requestedBlur
        cornerRadius = radiusPx.coerceAtLeast(0f)
        glassTint = tintArgb
        setCustomBackdropCapture { backdrop }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = false

    override fun draw(canvas: Canvas) {
        try {
            super.draw(canvas)
        } catch (error: NullPointerException) {
            // Sampling a Compose source can fail while a page is still being laid out; skip this frame of glass.
            Log.w("QweGlassView", "Skipped a frame of glass", error)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val source = backdropSource
        if (source != null && (source === this || isAncestor(source, this) || isAncestor(this, source))) {
            dynamicRequested = false
            enableDynamicBackground = false
            visibility = View.INVISIBLE
            backdropSource = null
            return
        }
        updateDynamicState()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        aggregatedVisible = isVisible
        updateDynamicState()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateDynamicState()
    }

    override fun onDetachedFromWindow() {
        enableDynamicBackground = false
        super.onDetachedFromWindow()
    }

    private fun updateDynamicState() {
        enableDynamicBackground = dynamicRequested && aggregatedVisible && isAttachedToWindow && isShown && windowVisibility == View.VISIBLE
    }

    private fun isAncestor(
        ancestor: View,
        descendant: View,
    ): Boolean {
        var parent = descendant.parent
        while (parent is View) {
            if (parent === ancestor) return true
            parent = parent.parent
        }
        return false
    }
}

internal enum class QweGlassStyle { CLEAR, REGULAR, FROSTED }
