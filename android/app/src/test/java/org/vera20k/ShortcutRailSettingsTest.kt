package org.vera20k

import android.content.Context
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.app.Activity
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShortcutRailSettingsTest {
    @Test
    fun nativeRailUsesCompactFixedDrawerAndShowsTenNormalZoomTiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val fixture = createRail(context, density, zoom = 100)

        assertEquals(78, ShortcutRailLayout.WIDTH_DP)
        assertEquals((78 * density).toInt(), fixture.panel.measuredWidth)
        assertEquals((ShortcutRailLayout.DEFAULT_HEIGHT_DP * density).toInt(), fixture.panel.measuredHeight)
        assertEquals(2, fixture.panel.childCount)
        assertSame(fixture.grip, fixture.panel.getChildAt(0))
        assertSame(fixture.scroller, fixture.panel.getChildAt(1))
        assertEquals((22 * density).toInt(), fixture.grip.measuredHeight)
        assertTrue(fixture.scroller.canScrollVertically(1))

        val stride = (25 * density).toInt() + (4 * density).toInt()
        assertEquals(10, fixture.scroller.measuredHeight / stride)
        fixture.scroller.scrollTo(0, fixture.scroller.getChildAt(0).height)
        assertTrue("shortcut list must scroll inside the fixed drawer", fixture.scroller.scrollY > 0)
    }

    @Test
    fun shortcutZoomChangesOnlyNativeTilesAndLeavesDrawerFootprintFixed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val fixture = createRail(context, density, zoom = 100, scale = 85)
        val width = fixture.panel.measuredWidth
        val height = fixture.panel.measuredHeight
        val firstTile = fixture.tiles.first()
        val normalTileHeight = firstTile.measuredHeight
        val normalTextSize = firstTile.textSize

        fixture.tiles.forEach { ShortcutRailLayout.applyTileZoom(it, 160, scale = 85) }
        measureRail(fixture.root, width, height)

        assertEquals(width, fixture.panel.measuredWidth)
        assertEquals(height, fixture.panel.measuredHeight)
        assertNotEquals(normalTileHeight, firstTile.measuredHeight)
        assertTrue(firstTile.textSize > normalTextSize)
        assertTrue(fixture.scroller.canScrollVertically(1))
    }

    @Test
    fun railSizeControllerPersistsTouchSelectedScaleAndReloadsNativeOverlay() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences(TouchHudSettings.PREFS, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var applied = -1
        val controller = TouchHudLayoutEditor(activity).createRailScaleController(preferences) { applied = it }
        val seek = controller.findViewWithTag<android.widget.SeekBar>("ironharbor_rail_scale_seekbar")
        assertEquals(100, preferences.getInt(TouchHudSettings.RAIL_SCALE, 100))
        controller.measure(
            View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(80, View.MeasureSpec.AT_MOST),
        )
        controller.layout(0, 0, 300, controller.measuredHeight)
        seek.layout(0, 0, 300, 48)
        dispatch(seek, MotionEvent.ACTION_DOWN, 290f, 24f)
        dispatch(seek, MotionEvent.ACTION_MOVE, 0f, 24f)
        dispatch(seek, MotionEvent.ACTION_UP, 0f, 24f)
        assertEquals(70, preferences.getInt(TouchHudSettings.RAIL_SCALE, -1))
        assertEquals(70, applied)
        preferences.edit().clear().commit()
        activity.finish()
    }

    @Test
    fun userRailScaleShrinksRealPanelAndTileZoomStillCannotChangeItsFootprint() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val normal = createRail(context, density, zoom = 100, scale = 100)
        val small = createRail(context, density, zoom = 100, scale = 70)
        assertEquals((78 * density).toInt(), normal.panel.measuredWidth)
        assertEquals(70, TouchHudSettings.clampRailScale(70))
        assertTrue(small.panel.measuredWidth < normal.panel.measuredWidth)
        assertTrue(small.panel.measuredHeight < normal.panel.measuredHeight)
        val width = small.panel.measuredWidth
        val height = small.panel.measuredHeight
        small.tiles.forEach { ShortcutRailLayout.applyTileZoom(it, 200, scale = 70) }
        measureRail(small.root, width, height)
        assertEquals(width, small.panel.measuredWidth)
        assertEquals(height, small.panel.measuredHeight)
        assertTrue(small.scroller.canScrollVertically(1))
    }

    @Test
    fun actualGripTouchMovesRailWithinBoundsAndCollapseToggleRespondsToTap() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val fixture = createRail(context, density, zoom = 100)
        val hostParams = fixture.host.layoutParams as FrameLayout.LayoutParams
        hostParams.leftMargin = 5
        hostParams.topMargin = 7
        fixture.host.layoutParams = hostParams
        var dragging = false
        var finished = 0
        ShortcutRailLayout.bindDrag(
            fixture.grip,
            fixture.host,
            bounds = { Rect(0, 0, 60, 70) },
            onDragging = { dragging = it },
            onDragFinished = { finished++ },
        )

        dispatch(fixture.grip, MotionEvent.ACTION_DOWN, 10f, 10f)
        assertTrue(dragging)
        dispatch(fixture.grip, MotionEvent.ACTION_MOVE, 40f, 45f)
        val moved = fixture.host.layoutParams as FrameLayout.LayoutParams
        assertEquals(35, moved.leftMargin)
        assertEquals(42, moved.topMargin)
        dispatch(fixture.grip, MotionEvent.ACTION_MOVE, 100f, 120f)
        val bounded = fixture.host.layoutParams as FrameLayout.LayoutParams
        assertEquals(60, bounded.leftMargin)
        assertEquals(70, bounded.topMargin)
        dispatch(fixture.grip, MotionEvent.ACTION_UP, 100f, 120f)
        assertFalse(dragging)
        assertEquals(1, finished)

        val toggle = TextView(context)
        var collapsed = false
        ShortcutRailLayout.bindCollapseToggle(toggle, { collapsed }) { collapsed = it }
        assertTrue(toggle.performClick())
        assertTrue(collapsed)
        assertTrue(toggle.performClick())
        assertFalse(collapsed)
    }

    @Test
    fun visibleRailSwitchDefaultsOffAndEnablesDrawerWithoutFloatingHud() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences(TouchHudSettings.PREFS, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        var reloads = 0

        val toggle = IronHarborSettingsDialog.createRailEnabledCheckBox(context, preferences) { reloads++ }

        assertEquals("Enable IronHarbor Skey Rails", toggle.text.toString())
        assertEquals(toggle.text, toggle.contentDescription)
        assertTrue(toggle.minimumHeight >= (48 * context.resources.displayMetrics.density).toInt())
        assertFalse(toggle.isChecked)
        assertFalse(preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, false))

        toggle.isChecked = true
        assertTrue(preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, false))
        assertTrue(preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, false))
        assertTrue(TouchHudSettings.shouldShowHudOverlay(
            hudEnabled = false,
            railEnabled = preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, false),
            railShown = preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, false),
            foreground = true,
            matchVisible = true,
        ))
        assertEquals(1, reloads)
        preferences.edit().clear().commit()
    }

    private fun createRail(context: Context, density: Float, zoom: Int, scale: Int = 100): RailFixture {
        val grip = TextView(context).apply { text = "SKEYS"; isClickable = true }
        val scroller = ScrollView(context)
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val tiles = (1..20).map { index ->
            TextView(context).apply {
                text = "C$index"
                textSize = 10f
                layoutParams = LinearLayout.LayoutParams(-1, ShortcutRailLayout.tileHeightPx(density, zoom, scale)).apply {
                    setMargins(
                        ShortcutRailLayout.scaledDpPx(5, density, scale),
                        ShortcutRailLayout.scaledDpPx(2, density, scale),
                        ShortcutRailLayout.scaledDpPx(5, density, scale),
                        ShortcutRailLayout.scaledDpPx(2, density, scale),
                    )
                }
                ShortcutRailLayout.applyTileZoom(this, zoom, scale)
                list.addView(this)
            }
        }
        scroller.addView(list)
        val panel = ShortcutRailLayout.createPanel(context, grip, scroller, density, 0xFF102030.toInt(), 0xFFABCDEF.toInt(), scale)
        val host = FrameLayout(context).apply {
            addView(panel, FrameLayout.LayoutParams(ShortcutRailLayout.railWidthPx(density, scale), -1, Gravity.START))
        }
        val width = ShortcutRailLayout.railWidthPx(density, scale)
        val height = ShortcutRailLayout.railHeightPx(density, (1000 * density).toInt(), scale)
        val root = FrameLayout(context).apply {
            addView(host, FrameLayout.LayoutParams(width, height))
        }
        measureRail(root, width, height)
        return RailFixture(root, host, panel, grip, scroller, tiles)
    }

    private fun measureRail(root: View, width: Int, height: Int) {
        root.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        root.layout(0, 0, width, height)
    }

    private fun dispatch(view: View, action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(1L, 2L, action, x, y, 0)
        try {
            assertTrue("grip should consume action $action", view.dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
    }

    private data class RailFixture(
        val root: FrameLayout,
        val host: FrameLayout,
        val panel: LinearLayout,
        val grip: TextView,
        val scroller: ScrollView,
        val tiles: List<TextView>,
    )
}
