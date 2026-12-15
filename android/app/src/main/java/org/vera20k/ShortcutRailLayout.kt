package org.vera20k

import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/** Shared native SKEYS view sizing and grip event wiring. */
internal object ShortcutRailLayout {
    const val WIDTH_DP = TouchHudSettings.LIVE_RAIL_WIDTH_DP
    const val GRIP_HEIGHT_DP = 22
    const val TILE_HEIGHT_DP = 25
    const val TILE_VERTICAL_MARGIN_DP = 2
    const val VISIBLE_TILES = 10
    const val DEFAULT_HEIGHT_DP = GRIP_HEIGHT_DP + VISIBLE_TILES * (TILE_HEIGHT_DP + 2 * TILE_VERTICAL_MARGIN_DP)

    fun scaledDpPx(baseDp: Int, density: Float, scale: Int): Int =
        (baseDp * density * TouchHudSettings.clampRailScale(scale) / 100f).roundToInt().coerceAtLeast(1)

    fun tileHeightPx(density: Float, zoom: Int, scale: Int = 100): Int =
        TouchHudSettings.railTileHeight(scaledDpPx(TILE_HEIGHT_DP, density, scale), zoom)

    fun railWidthPx(density: Float, scale: Int = 100): Int = scaledDpPx(WIDTH_DP, density, scale)

    fun railHeightPx(density: Float, availableHeightPx: Int, scale: Int = 100): Int =
        minOf(scaledDpPx(DEFAULT_HEIGHT_DP, density, scale), availableHeightPx.coerceAtLeast(1))

    fun createPanel(
        context: Context,
        grip: View,
        scroller: ScrollView,
        density: Float,
        backgroundColor: Int,
        borderColor: Int,
        scale: Int = 100,
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        isClickable = true
        background = GradientDrawable().apply {
            setColor(backgroundColor)
            setStroke(density.toInt().coerceAtLeast(1), borderColor)
            cornerRadius = 10 * density
        }
        addView(grip, LinearLayout.LayoutParams(-1, scaledDpPx(GRIP_HEIGHT_DP, density, scale)))
        addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    /** Wires the production drag interaction so touch tests exercise the real rail grip. */
    fun bindDrag(
        grip: View,
        host: View,
        bounds: () -> Rect,
        onDragging: (Boolean) -> Unit,
        onDragFinished: () -> Unit,
    ) {
        var startRawX = 0f
        var startRawY = 0f
        var startLeft = 0
        var startTop = 0
        grip.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val params = host.layoutParams as? FrameLayout.LayoutParams ?: return@setOnTouchListener true
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startLeft = params.leftMargin
                    startTop = params.topMargin
                    onDragging(true)
                    host.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val params = host.layoutParams as? FrameLayout.LayoutParams ?: return@setOnTouchListener true
                    val limits = bounds()
                    params.leftMargin = (startLeft + event.rawX - startRawX).toInt().coerceIn(limits.left, limits.right)
                    params.topMargin = (startTop + event.rawY - startRawY).toInt().coerceIn(limits.top, limits.bottom)
                    params.gravity = Gravity.TOP or Gravity.START
                    host.layoutParams = params
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    onDragging(false)
                    host.parent?.requestDisallowInterceptTouchEvent(false)
                    onDragFinished()
                    true
                }
                else -> true
            }
        }
    }

    fun bindCollapseToggle(toggle: View, isCollapsed: () -> Boolean, onChanged: (Boolean) -> Unit) {
        toggle.setOnClickListener { onChanged(!isCollapsed()) }
    }

    fun applyTileZoom(tile: TextView, zoom: Int, scale: Int = 100) {
        val factor = TouchHudSettings.clampRailZoom(zoom) / 100f
        val footprint = TouchHudSettings.clampRailScale(scale) / 100f
        tile.textSize = 10f * factor * footprint
        val density = tile.resources.displayMetrics.density
        val params = tile.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(-1, tileHeightPx(density, zoom, scale))
        params.height = tileHeightPx(density, zoom, scale)
        tile.layoutParams = params
    }
}
