package org.vera20k

import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/** A compact, optional view overlay; gameplay touch outside buttons still reaches GameActivity. */
internal class TouchHudOverlay(
    private val activity: VeraActivity,
    private val bridge: GameHudBridge,
) {
    private val density = activity.resources.displayMetrics.density
    private val baseButtonSize = (46 * density).toInt()
    private val preferences = activity.getSharedPreferences(TouchHudSettings.PREFS, 0)
    private val positions = loadPositions()
    private val buttonLabels = TouchHudSettings.parseButtonLabels(
        preferences.getString(TouchHudSettings.HUD_BUTTON_LABELS, null),
    ).toMutableMap()
    private val overlay = FrameLayout(activity).apply {
        clipChildren = false
        clipToPadding = false
        isClickable = false
        isFocusable = false
        setBackgroundColor(Color.TRANSPARENT)
    }
    val view: View get() = overlay
    private val buttons = LinkedHashMap<String, TextView>()
    private var railHost: FrameLayout? = null
    private var railPanel: LinearLayout? = null
    private var railToggle: TextView? = null
    private var railResizeHandle: TextView? = null
    private var railDragging = false
    private var railResizing = false
    private var transientRailWidthDp: Int? = null
    private var transientRailHeightDp: Int? = null
    private var railPinchStartSpan = 0f
    private var railPinchStartWidthDp = TouchHudSettings.DEFAULT_RAIL_WIDTH_DP
    private var railPinchStartHeightDp = TouchHudSettings.MIN_RAIL_HEIGHT_DP
    private val defaultLabels = HashMap<String, String>()
    private val heldKeyDownTimes = HashMap<Int, Long>()
    private val heldKeys = TouchHudKeyLatch { keyCode, pressed ->
        val now = SystemClock.uptimeMillis()
        if (pressed) {
            heldKeyDownTimes[keyCode] = now
            dispatchKey(keyCode, KeyEvent.ACTION_DOWN, now, now, 0)
        } else {
            val downTime = heldKeyDownTimes.remove(keyCode) ?: now
            dispatchKey(keyCode, KeyEvent.ACTION_UP, downTime, now, 0)
        }
    }
    private val modifierModesHeld = linkedSetOf<String>()
    private var routeModeHeld = false
    private var foreground = false
    private var matchVisible = false
    private var controlsVisible = preferences.getBoolean(TouchHudSettings.HUD_ENABLED, true) &&
        !preferences.getBoolean(TouchHudSettings.HUD_HIDDEN, false)
    private var editing = false

    fun attach() {
        overlay.visibility = View.GONE
        addButton("hud", "HUD", "Show or hide touch controls") { toggleControls() }
        val editButton = addButton("edit", "EDIT", "Move controls; hold to open layout editor") {
            if (!editing) {
                releaseHeldInputs()
                editing = true
                setVisibility()
            } else {
                editing = false
                setVisibility()
            }
        }
        editButton.setOnLongClickListener {
            if (!editing) {
                showLayoutEditor()
                true
            } else false
        }
        addButton("kb", "KB", "Open or hide Android soft keyboard") {
            activity.toggleManualKeyboard()
        }
        addButton("skeys", "SKEYS", "Show or hide the Shortcut Rail") {
            toggleShortcutRail()
        }
        TouchHudSettings.buttons.forEach { action ->
            val id = overlayId(action)
            val label = buttonLabel(id, action)
            val description = when {
                action.groupNumber != null -> "Control group ${action.groupNumber}, Ctrl+${if (action.groupNumber == 10) 0 else action.groupNumber}: tap assigns an empty group or recalls it; hold adds selected units, or clears when none are selected"
                action.id == TouchHudSettings.SET_ONE || action.id == TouchHudSettings.SET_TWO -> "Show control set ${if (action.id == TouchHudSettings.SET_ONE) 1 else 2}"
                TouchHudSettings.modifierKeys(action.id).isNotEmpty() -> "${action.label}: hold the matching PC modifier while tapping or dragging on the battlefield; tap again to release"
                action.id == "ROUTE" || action.id == "PATROL" -> "Hold Z while placing successive route points; tap again to finish"
                action.id == "BOX" -> "Select all combatants in VERA"
                action.id == "MORE" -> "Open VERA's in-game command menu"
                action.id == "BRIEF" -> "Open VERA's in-game menu"
                action.defaultKeyCode == KeyEvent.KEYCODE_UNKNOWN && IronHarborHudCommands.direct(action.id) == null -> "${action.label}: assign a game key in HUD settings"
                else -> action.label
            }
            val button = addButton(id, label, description) { activate(action) }
            if (action.groupNumber != null) {
                val group = action.groupNumber
                button.setOnLongClickListener {
                    if (editing) return@setOnLongClickListener false
                    if (!activity.sendHudControlGroup(group, held = true)) {
                        Toast.makeText(activity, "Control group input is unavailable.", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
            }
        }
        createShortcutRail()
        overlay.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            positionButtons()
            updateShortcutRail()
        }
        setVisibility()
        overlay.post { positionButtons() }
    }

    fun setForeground(resumed: Boolean) {
        foreground = resumed
        overlay.isEnabled = resumed
        if (!resumed) releaseHeldInputs()
        setVisibility()
    }

    fun setMatchVisible(visible: Boolean) {
        if (matchVisible == visible) return
        matchVisible = visible
        if (!visible) releaseHeldInputs()
        setVisibility()
    }

    fun ownsHardwarePress(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return false
        val x = event.rawX
        val y = event.rawY
        return buttons.values.any { button ->
            if (button.visibility != View.VISIBLE || button.width <= 0 || button.height <= 0) return@any false
            val location = IntArray(2)
            button.getLocationOnScreen(location)
            x >= location[0] && x < location[0] + button.width &&
                y >= location[1] && y < location[1] + button.height
        }
    }

    private fun addButton(id: String, label: String, description: String, click: () -> Unit): TextView {
        val button = TextView(activity).apply {
            text = settingsId(id)?.let(buttonLabels::get) ?: label
            contentDescription = description
            gravity = Gravity.CENTER
            textSize = if (id == "hud" || id == "edit") 12f else 13f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 10 * density
                setColor(0xCC14231F.toInt())
                setStroke((1.5f * density).toInt(), 0xCC79C47E.toInt())
            }
            elevation = 6 * density
            isClickable = true
            isFocusable = false
            isFocusableInTouchMode = false
            setOnClickListener { click() }
            setOnTouchListener { view, event -> dragButton(id, view, event) }
        }
        buttons[id] = button
        defaultLabels[id] = label
        val size = buttonPixels(id)
        overlay.addView(button, FrameLayout.LayoutParams(size, size))
        return button
    }

    private fun createShortcutRail() {
        val host = FrameLayout(activity).apply { clipChildren = false; elevation = 8 * density }
        val panel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background = GradientDrawable().apply {
                setColor(preferences.getInt(TouchHudSettings.RAIL_PANEL, 0xFF10191D.toInt()))
                setStroke((density).toInt().coerceAtLeast(1), preferences.getInt(TouchHudSettings.RAIL_BORDER, 0xFF7C9C7C.toInt()))
            }
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((6 * density).toInt(), 0, (4 * density).toInt(), 0)
            setBackgroundColor(preferences.getInt(TouchHudSettings.RAIL_HEADER, 0xFF26383A.toInt()))
            addView(TextView(activity).apply {
                text = "SKEYS"
                gravity = Gravity.CENTER_VERTICAL
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(preferences.getInt(TouchHudSettings.RAIL_TEXT_COLOR, 0xFFEDF2EC.toInt()))
                isClickable = true
                contentDescription = "Hold and drag to move SKEY Rails"
                setOnTouchListener { _, event -> dragShortcutRail(host, event) }
            }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(TextView(activity).apply {
                text = "\u2725"
                gravity = Gravity.CENTER
                textSize = 24f
                setTextColor(preferences.getInt(TouchHudSettings.RAIL_KEY_COLOR, 0xFFDFBD76.toInt()))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0x663F514D)
                    setStroke((density).toInt().coerceAtLeast(1), preferences.getInt(TouchHudSettings.RAIL_BORDER, 0xFF7C9C7C.toInt()))
                }
                minimumWidth = (44 * density).toInt()
                minimumHeight = (44 * density).toInt()
                isClickable = true
                contentDescription = "Hold and drag in any direction to move SKEY Rails"
                setOnTouchListener { _, event -> dragShortcutRail(host, event) }
            }, LinearLayout.LayoutParams((40 * density).toInt(), -1).apply {
                setMargins((3 * density).toInt(), 0, (3 * density).toInt(), 0)
            })
            addView(TextView(activity).apply {
                text = "⚙"
                gravity = Gravity.CENTER
                textSize = 16f
                setTextColor(preferences.getInt(TouchHudSettings.RAIL_KEY_COLOR, 0xFFDFBD76.toInt()))
                isClickable = true
                contentDescription = "Shortcut rail appearance settings"
                setOnClickListener { TouchHudLayoutEditor(activity).showShortcutRailSettings() }
            }, LinearLayout.LayoutParams((28 * density).toInt(), -1))
        }
        val scroller = ScrollView(activity).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = true
        }
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val visible = TouchHudSettings.railVisibleIds(preferences)
        TouchHudSettings.parseRailOrder(preferences.getString(TouchHudSettings.RAIL_ORDER, null))
            .filter { it in visible }
            .forEach { id ->
                val item = TouchHudSettings.shortcutCatalog.firstOrNull { it.id == id } ?: return@forEach
                val action = TouchHudSettings.shortcutAction(id)
                val hasCustomKey = action?.let { preferences.contains("key_${it.id}") } == true
                val configuredKeyCode = action?.let {
                    preferences.getInt("key_${it.id}", it.defaultKeyCode)
                }
                val actionEnabled = TouchHudSettings.shortcutCanDispatch(
                    action,
                    item.enabled,
                    action?.let { IronHarborHudCommands.direct(it.id) != null } == true,
                    hasCustomKey,
                    configuredKeyCode,
                )
                val zoom = TouchHudSettings.clampRailZoom(preferences.getInt(TouchHudSettings.RAIL_ZOOM, 100))
                val tile = TextView(activity).apply {
                    text = item.token
                    gravity = Gravity.CENTER
                    maxLines = 1
                    textSize = 10f * zoom / 100f
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                    setTextColor(preferences.getInt(TouchHudSettings.RAIL_KEY_COLOR, 0xFFDFBD76.toInt()))
                    background = GradientDrawable().apply {
                        setColor(preferences.getInt(TouchHudSettings.RAIL_TILE, 0xFF293B38.toInt()))
                        setStroke((density).toInt().coerceAtLeast(1), preferences.getInt(TouchHudSettings.RAIL_BORDER, 0xFF7C9C7C.toInt()))
                    }
                    isEnabled = actionEnabled
                    isClickable = actionEnabled
                    isFocusable = actionEnabled
                    alpha = if (actionEnabled) 1f else 0.48f
                    if (actionEnabled) {
                        contentDescription = action?.let { item.token + ": " + it.label } ?: item.token
                        setOnClickListener { activate(action!!) }
                        action?.groupNumber?.let { group ->
                            setOnLongClickListener {
                                if (editing) return@setOnLongClickListener false
                                if (!activity.sendHudControlGroup(group, held = true)) {
                                    Toast.makeText(activity, "Control group input is unavailable.", Toast.LENGTH_SHORT).show()
                                }
                                true
                            }
                        }
                    }
                }
                val tileHeight = TouchHudSettings.railTileHeight((27 * density).toInt(), zoom)
                list.addView(tile, LinearLayout.LayoutParams(-1, tileHeight).apply {
                    setMargins((5 * density).toInt(), (2 * density).toInt(), (5 * density).toInt(), (2 * density).toInt())
                })
            }
        scroller.addView(list)
        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding((4 * density).toInt(), (3 * density).toInt(), (40 * density).toInt(), (3 * density).toInt())
            setBackgroundColor(preferences.getInt(TouchHudSettings.RAIL_PANEL, 0xFF10191D.toInt()))
        }
        listOf("KEYS", "STYLE").forEach { label ->
            footer.addView(TextView(activity).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 8f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(preferences.getInt(TouchHudSettings.RAIL_TEXT_COLOR, 0xFFEDF2EC.toInt()))
                background = GradientDrawable().apply {
                    cornerRadius = 4 * density
                    setColor(preferences.getInt(TouchHudSettings.RAIL_TILE, 0xFF293B38.toInt()))
                    setStroke((density).toInt().coerceAtLeast(1), preferences.getInt(TouchHudSettings.RAIL_BORDER, 0xFF7C9C7C.toInt()))
                }
                isClickable = true
                contentDescription = if (label == "KEYS") "Shortcut visibility and ordering" else "Shortcut rail appearance settings"
                setOnClickListener { TouchHudLayoutEditor(activity).showShortcutRailSettings() }
            }, LinearLayout.LayoutParams(0, (25 * density).toInt(), 1f).apply {
                if (label == "KEYS") rightMargin = (3 * density).toInt() else leftMargin = (3 * density).toInt()
            })
        }
        panel.addView(header, LinearLayout.LayoutParams(-1, (48 * density).toInt()))
        panel.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        panel.addView(footer, LinearLayout.LayoutParams(-1, (33 * density).toInt()))
        host.addView(panel, FrameLayout.LayoutParams((TouchHudSettings.DEFAULT_RAIL_WIDTH_DP * density).toInt(), -1, Gravity.START))
        val toggle = TextView(activity).apply {
            text = "\u2039"
            gravity = Gravity.CENTER
            textSize = 20f
            setTextColor(preferences.getInt(TouchHudSettings.RAIL_KEY_COLOR, 0xFFDFBD76.toInt()))
            setBackgroundColor(preferences.getInt(TouchHudSettings.RAIL_PANEL, 0xFF10191D.toInt()))
            isClickable = true
            setOnClickListener {
                val collapsed = TouchHudSettings.toggleRailCollapsed(
                    preferences.getBoolean(TouchHudSettings.RAIL_COLLAPSED, false),
                )
                preferences.edit().putBoolean(TouchHudSettings.RAIL_COLLAPSED, collapsed).apply()
                updateShortcutRail()
            }
        }
        host.addView(toggle, FrameLayout.LayoutParams((22 * density).toInt(), (54 * density).toInt(), Gravity.END or Gravity.CENTER_VERTICAL))
        val resizeHandle = TextView(activity).apply {
            text = "\u2198"
            gravity = Gravity.CENTER
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(preferences.getInt(TouchHudSettings.RAIL_KEY_COLOR, 0xFFDFBD76.toInt()))
            background = GradientDrawable().apply {
                cornerRadius = 8 * density
                setColor(preferences.getInt(TouchHudSettings.RAIL_HEADER, 0xFF26383A.toInt()))
                setStroke((density).toInt().coerceAtLeast(1), preferences.getInt(TouchHudSettings.RAIL_BORDER, 0xFF7C9C7C.toInt()))
            }
            isClickable = true
            isFocusable = false
            contentDescription = "Pinch here to resize SKEY Rails"
            setOnTouchListener { _, event -> resizeShortcutRail(host, event) }
        }
        host.addView(
            resizeHandle,
            FrameLayout.LayoutParams((52 * density).toInt(), (52 * density).toInt(), Gravity.END or Gravity.BOTTOM).apply {
                rightMargin = (11 * density).toInt()
            },
        )
        railHost = host
        railPanel = panel
        railToggle = toggle
        railResizeHandle = resizeHandle
        overlay.addView(host)
        updateShortcutRail()
    }

    private fun updateShortcutRail() {
        val host = railHost ?: return
        val collapsed = preferences.getBoolean(TouchHudSettings.RAIL_COLLAPSED, false)
        val enabled = preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, TouchHudSettings.DEFAULT_RAIL_ENABLED)
        val railVisible = preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, true)
        host.alpha = TouchHudSettings.clampRailOpacity(preferences.getInt(TouchHudSettings.RAIL_OPACITY, 95)) / 100f
        host.visibility = if (TouchHudSettings.shouldShowRail(enabled, foreground, matchVisible, railVisible)) {
            View.VISIBLE
        } else {
            View.GONE
        }
        if (!enabled || collapsed) releaseHeldInputs()
        val safe = railSafeInsets()
        val safeLeft = safe.left
        val safeTop = safe.top
        val safeBottom = safe.bottom
        val safeRight = safe.right
        val availableHeight = (overlay.height - safeTop - safeBottom).coerceAtLeast(1)
        val availableWidthDp = (((overlay.width - safeLeft - safeRight) / density).toInt() - 22).coerceAtLeast(1)
        val panelWidthDp = TouchHudSettings.clampRailWidthDp(
            transientRailWidthDp ?: preferences.getInt(
                TouchHudSettings.RAIL_WIDTH_DP,
                TouchHudSettings.DEFAULT_RAIL_WIDTH_DP,
            ),
            availableWidthDp,
        )
        val width = if (collapsed) (22 * density).toInt() else ((panelWidthDp + 22) * density).toInt()
        val availableHeightDp = (availableHeight / density).toInt().coerceAtLeast(1)
        val defaultHeight = minOf((availableHeight * 0.60f).toInt(), (480 * density).toInt())
            .coerceAtLeast((TouchHudSettings.MIN_RAIL_HEIGHT_DP * density).toInt().coerceAtMost(availableHeight))
            .coerceAtMost(availableHeight)
        val storedHeightDp = transientRailHeightDp ?: preferences.getInt(TouchHudSettings.RAIL_HEIGHT_DP, 0)
        val height = if (storedHeightDp > 0) {
            (TouchHudSettings.clampRailHeightDp(storedHeightDp, availableHeightDp) * density).toInt()
        } else {
            defaultHeight
        }
        val params = (host.layoutParams as? FrameLayout.LayoutParams
            ?: FrameLayout.LayoutParams(width, height, Gravity.TOP or Gravity.START)).apply {
            this.width = width
            this.height = height
            gravity = Gravity.TOP or Gravity.START
            val rangeX = (overlay.width - safeLeft - safeRight - width).coerceAtLeast(0)
            val rangeY = (availableHeight - height).coerceAtLeast(0)
            if (!railDragging && !railResizing) {
                val (xFraction, yFraction) = TouchHudSettings.parseRailPosition(
                    preferences.getString(TouchHudSettings.RAIL_POSITION, null),
                )
                leftMargin = safeLeft + (rangeX * xFraction).toInt()
                topMargin = safeTop + (rangeY * yFraction).toInt()
            } else {
                leftMargin = leftMargin.coerceIn(safeLeft, safeLeft + rangeX)
                topMargin = topMargin.coerceIn(safeTop, safeTop + rangeY)
            }
            bottomMargin = 0
        }
        host.layoutParams = params
        railPanel?.let { panel ->
            val panelParams = panel.layoutParams as? FrameLayout.LayoutParams
                ?: FrameLayout.LayoutParams(width - (22 * density).toInt(), -1, Gravity.START)
            panelParams.width = if (collapsed) 0 else params.width - (22 * density).toInt()
            panelParams.height = -1
            panel.layoutParams = panelParams
        }
        railPanel?.visibility = if (collapsed) View.GONE else View.VISIBLE
        railToggle?.apply {
            text = if (collapsed) "\u203a" else "\u2039"
            (layoutParams as? FrameLayout.LayoutParams)?.let { params ->
                params.gravity = (if (collapsed) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
                layoutParams = params
            }
        }
        railResizeHandle?.visibility = if (collapsed) View.GONE else View.VISIBLE
    }

    private fun toggleControls() {
        controlsVisible = !controlsVisible
        if (!controlsVisible) {
            releaseHeldInputs()
            editing = false
        }
        preferences.edit().putBoolean(TouchHudSettings.HUD_HIDDEN, !controlsVisible).apply()
        setVisibility()
    }

    private fun toggleShortcutRail() {
        val visible = preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, true)
        preferences.edit().putBoolean(TouchHudSettings.RAIL_SHOWN, TouchHudSettings.toggleRailVisible(visible)).apply()
        updateShortcutRail()
    }

    private fun dragShortcutRail(host: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val params = host.layoutParams as? FrameLayout.LayoutParams ?: return true
                railDragging = true
                host.tag = RailDragOrigin(event.rawX, event.rawY, params.leftMargin, params.topMargin)
                overlay.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val origin = host.tag as? RailDragOrigin ?: return true
                val params = host.layoutParams as? FrameLayout.LayoutParams ?: return true
                val safe = railSafeInsets()
                val safeLeft = safe.left
                val safeTop = safe.top
                val safeRight = safe.right
                val safeBottom = safe.bottom
                val minX = safeLeft
                val minY = safeTop
                val maxX = (overlay.width - safeRight - host.width).coerceAtLeast(minX)
                val maxY = (overlay.height - safeBottom - host.height).coerceAtLeast(minY)
                val (left, top) = TouchHudSettings.clampRailDragPosition(
                    origin.left + event.rawX - origin.rawX,
                    origin.top + event.rawY - origin.rawY,
                    minX,
                    minY,
                    maxX,
                    maxY,
                )
                params.leftMargin = left
                params.topMargin = top
                params.gravity = Gravity.TOP or Gravity.START
                host.layoutParams = params
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                host.tag = null
                railDragging = false
                overlay.requestDisallowInterceptTouchEvent(false)
                persistRailPosition(host)
                updateShortcutRail()
                return true
            }
        }
        return true
    }

    private fun resizeShortcutRail(host: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                transientRailWidthDp = railPanel?.width?.let { (it / density).toInt() }
                    ?: TouchHudSettings.DEFAULT_RAIL_WIDTH_DP
                transientRailHeightDp = (host.height / density).toInt().coerceAtLeast(1)
                railPinchStartWidthDp = transientRailWidthDp ?: TouchHudSettings.DEFAULT_RAIL_WIDTH_DP
                railPinchStartHeightDp = transientRailHeightDp ?: TouchHudSettings.MIN_RAIL_HEIGHT_DP
                railPinchStartSpan = 0f
                railResizing = false
                overlay.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    railPinchStartSpan = pinchSpan(event)
                    railResizing = railPinchStartSpan > 0f
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2 && railPinchStartSpan > 0f) {
                    val factor = pinchSpan(event) / railPinchStartSpan
                    val safe = railSafeInsets()
                    val maxWidthDp = (((overlay.width - safe.left - safe.right) / density).toInt() - 22).coerceAtLeast(1)
                    val maxHeightDp = ((overlay.height - safe.top - safe.bottom) / density).toInt().coerceAtLeast(1)
                    transientRailWidthDp = TouchHudSettings.scaleRailDimensionDp(
                        railPinchStartWidthDp,
                        factor,
                        TouchHudSettings.MIN_RAIL_WIDTH_DP.coerceAtMost(maxWidthDp),
                        TouchHudSettings.clampRailWidthDp(Int.MAX_VALUE, maxWidthDp),
                    )
                    transientRailHeightDp = TouchHudSettings.scaleRailDimensionDp(
                        railPinchStartHeightDp,
                        factor,
                        TouchHudSettings.MIN_RAIL_HEIGHT_DP.coerceAtMost(maxHeightDp),
                        TouchHudSettings.clampRailHeightDp(Int.MAX_VALUE, maxHeightDp),
                    )
                    updateShortcutRail()
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val widthDp = transientRailWidthDp
                val heightDp = transientRailHeightDp
                if (railResizing && widthDp != null && heightDp != null) {
                    preferences.edit()
                        .putInt(TouchHudSettings.RAIL_WIDTH_DP, widthDp)
                        .putInt(TouchHudSettings.RAIL_HEIGHT_DP, heightDp)
                        .apply()
                    persistRailPosition(host)
                }
                transientRailWidthDp = null
                transientRailHeightDp = null
                railResizing = false
                overlay.requestDisallowInterceptTouchEvent(false)
                updateShortcutRail()
                return true
            }
        }
        return true
    }

    private fun pinchSpan(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private fun persistRailPosition(host: View) {
        val params = host.layoutParams as? FrameLayout.LayoutParams ?: return
        val safe = railSafeInsets()
        val safeLeft = safe.left
        val safeTop = safe.top
        val rangeX = (overlay.width - safeLeft - safe.right - host.width).coerceAtLeast(1)
        val rangeY = (overlay.height - safeTop - safe.bottom - host.height).coerceAtLeast(1)
        val (x, y) = TouchHudSettings.clampRailPosition(
            (params.leftMargin - safeLeft) / rangeX.toFloat(),
            (params.topMargin - safeTop) / rangeY.toFloat(),
        )
        preferences.edit().putString(
            TouchHudSettings.RAIL_POSITION,
            TouchHudSettings.encodeRailPosition(x, y),
        ).apply()
    }

    private fun railSafeInsets(): Rect {
        val insets = overlay.rootWindowInsets
        val safe = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && insets != null) {
            insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
        } else null
        val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) insets?.displayCutout else null
        return Rect(
            safe?.left ?: maxOf(insets?.systemWindowInsetLeft ?: 0, cutout?.safeInsetLeft ?: 0),
            safe?.top ?: maxOf(insets?.systemWindowInsetTop ?: 0, cutout?.safeInsetTop ?: 0),
            safe?.right ?: maxOf(insets?.systemWindowInsetRight ?: 0, cutout?.safeInsetRight ?: 0),
            safe?.bottom ?: maxOf(insets?.systemWindowInsetBottom ?: 0, cutout?.safeInsetBottom ?: 0),
        )
    }

    fun releaseHeldInputs() {
        heldKeys.releaseAll()
        routeModeHeld = false
        val releasedModifiers = modifierModesHeld.toList()
        modifierModesHeld.clear()
        releasedModifiers.forEach { id ->
            buttons[id]?.text = modifierButtonLabel(id, held = false)
        }
        buttons["ROUTE"]?.text = routeButtonLabel(false)
        buttons["PATROL"]?.text = routeButtonLabel(false)
    }

    private fun setVisibility() {
        val hudEnabled = preferences.getBoolean(TouchHudSettings.HUD_ENABLED, true)
        val railEnabled = preferences.getBoolean(TouchHudSettings.RAIL_ENABLED, TouchHudSettings.DEFAULT_RAIL_ENABLED)
        val railShown = preferences.getBoolean(TouchHudSettings.RAIL_SHOWN, true)
        overlay.visibility = if (TouchHudSettings.shouldShowHudOverlay(
            hudEnabled, railEnabled, railShown, foreground, matchVisible,
        )) View.VISIBLE else View.GONE
        val visible = TouchHudSettings.parseVisible(
            preferences.getString(TouchHudSettings.HUD_VISIBLE, null),
            preferences.contains(TouchHudSettings.HUD_VISIBLE),
        )
        val controlSets = TouchHudSettings.parseControlSets(
            preferences.getString(TouchHudSettings.HUD_CONTROL_SETS, null),
        )
        val activeSet = preferences.getInt(TouchHudSettings.HUD_ACTIVE_SET, 1).coerceIn(1, 2)
        val active = TouchHudSettings.visibleForSet(visible, controlSets, activeSet)
        val buttonOpacities = TouchHudSettings.parseButtonOpacities(
            preferences.getString(TouchHudSettings.HUD_BUTTON_OPACITIES, null),
        )
        val savedLabels = TouchHudSettings.parseButtonLabels(
            preferences.getString(TouchHudSettings.HUD_BUTTON_LABELS, null),
        )
        buttons.forEach { (id, button) ->
            button.text = settingsId(id)?.let(savedLabels::get) ?: defaultLabels[id].orEmpty()
            button.visibility = when {
                id == "hud" || id == "edit" -> if (hudEnabled) View.VISIBLE else View.GONE
                id == "kb" -> if (hudEnabled && controlsVisible && preferences.getBoolean("hud_kb_visible", true)) View.VISIBLE else View.GONE
                id == "skeys" -> if (hudEnabled && TouchHudSettings.shouldShowRailButton(railEnabled, controlsVisible)) View.VISIBLE else View.GONE
                hudEnabled && controlsVisible && isEnabled(id, active) -> View.VISIBLE
                else -> View.GONE
            }
            button.alpha = TouchHudSettings.buttonAlpha(
                settingsId(id)?.let {
                    TouchHudSettings.buttonOpacity(
                        it,
                        buttonOpacities,
                        preferences.getInt(TouchHudSettings.HUD_OPACITY, 88),
                    )
                } ?: preferences.getInt(TouchHudSettings.HUD_OPACITY, 88),
            ) * if (editing && id != "edit") 0.62f else 1f
            val size = buttonPixels(id)
            button.layoutParams = (button.layoutParams ?: FrameLayout.LayoutParams(size, size)).apply {
                width = size
                height = size
            }
        }
        updateShortcutRail()
        buttons["edit"]?.apply {
            text = if (editing) "DONE" else buttonLabels[TouchHudSettings.HUD_EDIT] ?: "EDIT"
            contentDescription = if (editing) "Finish moving touch controls" else "Move controls; hold to open layout editor"
        }
        buttons["ROUTE"]?.text = routeButtonLabel(routeModeHeld)
        buttons["PATROL"]?.text = routeButtonLabel(routeModeHeld)
        modifierModesHeld.forEach { id -> buttons[id]?.text = modifierButtonLabel(id, held = true) }
        positionButtons()
    }

    fun openLayoutEditor() {
        showLayoutEditor()
    }

    fun reloadSettings() {
        controlsVisible = preferences.getBoolean(TouchHudSettings.HUD_ENABLED, true) &&
            !preferences.getBoolean(TouchHudSettings.HUD_HIDDEN, false)
        positions.clear()
        positions.putAll(loadPositions())
        buttonLabels.clear()
        buttonLabels.putAll(
            TouchHudSettings.parseButtonLabels(
                preferences.getString(TouchHudSettings.HUD_BUTTON_LABELS, null),
            ),
        )
        releaseHeldInputs()
        railHost?.let(overlay::removeView)
        railHost = null
        railPanel = null
        railToggle = null
        createShortcutRail()
        setVisibility()
    }

    private fun showLayoutEditor() {
        releaseHeldInputs()
        val visible = TouchHudSettings.parseVisible(
            preferences.getString(TouchHudSettings.HUD_VISIBLE, null),
            preferences.contains(TouchHudSettings.HUD_VISIBLE),
        ).toMutableSet()
        val positions = TouchHudSettings.parsePositions(
            preferences.getString(TouchHudSettings.HUD_POSITIONS, null),
        ).toMutableMap()
        val sizes = TouchHudSettings.parseSizes(
            preferences.getString(TouchHudSettings.HUD_SIZES, null),
        ).toMutableMap()
        val buttonOpacities = TouchHudSettings.parseButtonOpacities(
            preferences.getString(TouchHudSettings.HUD_BUTTON_OPACITIES, null),
        ).toMutableMap()
        val labels = buttonLabels.toMutableMap()
        val controlSets = TouchHudSettings.parseControlSets(
            preferences.getString(TouchHudSettings.HUD_CONTROL_SETS, null),
        )
        val layout = preferences.getInt(TouchHudSettings.HUD_LAYOUT, TouchHudSettings.LAYOUT_FREE)
            .coerceIn(TouchHudSettings.LAYOUT_FREE, TouchHudSettings.LAYOUT_YURI)
        val dock = preferences.getInt(TouchHudSettings.HUD_DOCK, 0).coerceIn(0, 2)
        val scale = TouchHudSettings.clampScale(preferences.getInt(TouchHudSettings.HUD_SCALE, 100))
        val opacity = TouchHudSettings.clampOpacity(preferences.getInt(TouchHudSettings.HUD_OPACITY, 88))
        TouchHudLayoutEditor(activity).show(
            visible, positions, sizes, controlSets, layout, dock, scale, opacity, buttonOpacities, labels,
        ) {
            preferences.edit()
                .putString(TouchHudSettings.HUD_VISIBLE, TouchHudSettings.encodeVisible(visible))
                .putString(TouchHudSettings.HUD_POSITIONS, TouchHudSettings.encodePositions(positions))
                .putString(TouchHudSettings.HUD_SIZES, TouchHudSettings.encodeSizes(sizes))
                .putString(TouchHudSettings.HUD_BUTTON_OPACITIES, TouchHudSettings.encodeButtonOpacities(buttonOpacities))
                .putString(TouchHudSettings.HUD_BUTTON_LABELS, TouchHudSettings.encodeButtonLabels(labels))
                .putInt(TouchHudSettings.HUD_SCALE, scale)
                .putInt(TouchHudSettings.HUD_OPACITY, opacity)
                .putInt(TouchHudSettings.HUD_LAYOUT, layout)
                .putInt(TouchHudSettings.HUD_DOCK, dock)
                .putBoolean(TouchHudSettings.HUD_ENABLED, true)
                .putBoolean(TouchHudSettings.HUD_HIDDEN, false)
                .apply()
            // Reload through the shared schema after saving; do not keep stale
            // compact-only coordinates in the live overlay after import/edit.
            this.positions.clear()
            this.positions.putAll(TouchHudLayout.fromSettingsPositions(
                TouchHudSettings.parsePositions(preferences.getString(TouchHudSettings.HUD_POSITIONS, null)),
            ))
            buttonLabels.clear()
            buttonLabels.putAll(TouchHudSettings.parseButtonLabels(
                preferences.getString(TouchHudSettings.HUD_BUTTON_LABELS, null),
            ))
            controlsVisible = true
            editing = false
            setVisibility()
        }
    }

    private fun dragButton(id: String, view: View, event: MotionEvent): Boolean {
        if (!editing) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.tag = DragOrigin(event.rawX, event.rawY, view.x, view.y)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val origin = view.tag as? DragOrigin ?: return true
                view.x = (origin.viewX + event.rawX - origin.rawX)
                    .coerceIn(0f, (overlay.width - view.width).coerceAtLeast(0).toFloat())
                view.y = (origin.viewY + event.rawY - origin.rawY)
                    .coerceIn(0f, (overlay.height - view.height).coerceAtLeast(0).toFloat())
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val origin = view.tag as? DragOrigin
                view.tag = null
                if (event.actionMasked == MotionEvent.ACTION_UP && origin != null &&
                    abs(event.rawX - origin.rawX) < touchSlop &&
                    abs(event.rawY - origin.rawY) < touchSlop && id == "edit"
                ) {
                    releaseHeldInputs()
                    editing = false
                    setVisibility()
                }
                savePosition(id, view)
                return true
            }
        }
        return true
    }

    private fun savePosition(id: String, view: View) {
        val maxX = (overlay.width - view.width).coerceAtLeast(1)
        val maxY = (overlay.height - view.height).coerceAtLeast(1)
        positions[id] = TouchHudPoint(view.x / maxX, view.y / maxY).bounded()
        val portable = TouchHudSettings.parsePositions(
            preferences.getString(TouchHudSettings.HUD_POSITIONS, null),
        ).toMutableMap().apply {
            putAll(TouchHudLayout.toSettingsPositions(positions))
        }
        preferences.edit()
            .putString(TouchHudSettings.HUD_POSITIONS, TouchHudSettings.encodePositions(portable))
            .apply()
    }

    private fun positionButtons() {
        if (overlay.width <= 0 || overlay.height <= 0) return
        val layout = preferences.getInt(TouchHudSettings.HUD_LAYOUT, TouchHudSettings.LAYOUT_FREE)
            .coerceIn(TouchHudSettings.LAYOUT_FREE, TouchHudSettings.LAYOUT_YURI)
        val dock = preferences.getInt(TouchHudSettings.HUD_DOCK, 0).coerceIn(0, 2)
        val configured = TouchHudLayout.fromSettingsPositions(
            TouchHudSettings.parsePositions(preferences.getString(TouchHudSettings.HUD_POSITIONS, null)),
        )
        for ((id, button) in buttons) {
            if (editing && button.tag is DragOrigin) continue
            val maxX = (overlay.width - button.width).coerceAtLeast(0)
            val maxY = (overlay.height - button.height).coerceAtLeast(0)
            val settingsId = settingsId(id)
            val default = when {
                id == "kb" -> 0.04f to 0.72f
                else -> settingsId?.let { TouchHudSettings.defaultPosition(it, layout, dock) }
                    ?: (0.04f to 0.82f)
            }
            val point = positions[id]?.let { it.x to it.y } ?: configured[id]?.let { it.x to it.y } ?: default
            button.x = (point.first * maxX).coerceIn(0f, maxX.toFloat())
            button.y = (point.second * maxY).coerceIn(0f, maxY.toFloat())
        }
    }

    private fun loadPositions(): MutableMap<String, TouchHudPoint> {
        if (preferences.contains(TouchHudSettings.HUD_POSITIONS)) {
            return TouchHudLayout.fromSettingsPositions(
                TouchHudSettings.parsePositions(preferences.getString(TouchHudSettings.HUD_POSITIONS, null)),
            ).toMutableMap()
        }

        // Earlier Android builds stored only the compact HUD positions in a
        // separate preference file. Preserve those coordinates and publish
        // them into the same versioned settings used by launcher import/export.
        val legacy = activity.getSharedPreferences(LEGACY_PREFERENCES, 0)
            .getString(LEGACY_POSITIONS, null)
        val migrated = TouchHudLayout.toSettingsPositions(TouchHudLayout.parse(legacy))
        if (migrated.isNotEmpty()) {
            preferences.edit()
                .putString(TouchHudSettings.HUD_POSITIONS, TouchHudSettings.encodePositions(migrated))
                .apply()
        }
        return TouchHudLayout.fromSettingsPositions(migrated).toMutableMap()
    }

    private fun isEnabled(id: String, active: Set<String>): Boolean {
        val settingsId = settingsId(id) ?: return false
        if (settingsId !in active) return false
        val action = TouchHudSettings.buttons.firstOrNull { it.id == settingsId } ?: return false
        if (action.groupNumber != null || action.id in TouchHudSettings.setSelectorButtons.map { it.id }) {
            return true
        }
        val hasCustomKey = preferences.contains("key_${action.id}")
        val keyCode = preferences.getInt("key_${action.id}", action.defaultKeyCode)
        return if (hasCustomKey) keyCode != KeyEvent.KEYCODE_UNKNOWN
        else keyCode != KeyEvent.KEYCODE_UNKNOWN || IronHarborHudCommands.direct(action.id) != null
    }

    private fun settingsId(id: String): String? = when (id) {
        "hud" -> TouchHudSettings.HUD_TOGGLE
        "edit" -> TouchHudSettings.HUD_EDIT
        "kb" -> TouchHudSettings.HUD_KB
        "skeys" -> TouchHudSettings.HUD_SKEYS
        "type" -> "TYPE"
        else -> when {
            id.startsWith("group-") -> id.removePrefix("group-").toIntOrNull()
                ?.takeIf { it in 1..10 }?.let { "C$it" }
            id == "set1" -> TouchHudSettings.SET_ONE
            id == "set2" -> TouchHudSettings.SET_TWO
            else -> id.takeIf { candidate -> TouchHudSettings.layoutButtons.any { it.id == candidate } }
        }
    }

    private fun overlayId(action: TouchHudSettings.Button): String = when {
        action.groupNumber != null -> "group-${action.groupNumber}"
        action.id == "TYPE" -> "type"
        action.id == TouchHudSettings.SET_ONE -> "set1"
        action.id == TouchHudSettings.SET_TWO -> "set2"
        else -> action.id
    }

    private fun buttonLabel(id: String, action: TouchHudSettings.Button): String = when {
        id == "type" -> "T"
        id == "skeys" -> "SKEYS"
        id == "ATTACK" -> "ATK"
        id == "BOX" -> "ALL"
        action.groupNumber != null -> "C${action.groupNumber}"
        action.label.length <= 7 -> action.label.uppercase(java.util.Locale.ROOT)
        else -> action.id
    }

    private fun buttonPixels(id: String): Int {
        val settingsId = settingsId(id)
        val perButtonScale = settingsId?.let { id ->
            TouchHudSettings.parseSizes(preferences.getString(TouchHudSettings.HUD_SIZES, null))[id]
        } ?: 100
        val globalScale = preferences.getInt(TouchHudSettings.HUD_SCALE, 100)
        return TouchHudSettings.buttonPixels(baseButtonSize, globalScale, perButtonScale)
    }

    private fun activate(action: TouchHudSettings.Button) {
        if (editing) return
        when (action.id) {
            TouchHudSettings.SET_ONE -> {
                releaseHeldInputs()
                preferences.edit().putInt(TouchHudSettings.HUD_ACTIVE_SET, 1).apply()
                setVisibility()
            }
            TouchHudSettings.SET_TWO -> {
                releaseHeldInputs()
                preferences.edit().putInt(TouchHudSettings.HUD_ACTIVE_SET, 2).apply()
                setVisibility()
            }
            "ROUTE", "PATROL" -> {
                val keyCode = preferences.getInt("key_${action.id}", action.defaultKeyCode)
                routeModeHeld = heldKeys.toggle("ROUTE", keyCode)
                buttons["ROUTE"]?.text = routeButtonLabel(routeModeHeld)
                buttons["PATROL"]?.text = routeButtonLabel(routeModeHeld)
            }
            else -> {
                val keyCode = preferences.getInt("key_${action.id}", action.defaultKeyCode)
                val directCommand = if (!preferences.contains("key_${action.id}")) {
                    IronHarborHudCommands.direct(action.id)
                } else null
                if (directCommand != null) {
                    bridge.command(directCommand)
                } else if (action.groupNumber != null) {
                    if (!activity.sendHudControlGroup(action.groupNumber, held = false)) {
                        Toast.makeText(activity, "Control group input is unavailable.", Toast.LENGTH_SHORT).show()
                    }
                } else if (TouchHudSettings.usesHeldModifierAction(
                    action.id,
                    if (preferences.contains("key_${action.id}")) keyCode else null,
                )) {
                    val held = heldKeys.toggle(action.id, TouchHudSettings.modifierKeys(action.id))
                    if (held) modifierModesHeld.add(action.id) else modifierModesHeld.remove(action.id)
                    buttons[action.id]?.text = modifierButtonLabel(action.id, held)
                } else if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
                    Toast.makeText(activity, "Assign a game key to ${action.label} in HUD settings first.", Toast.LENGTH_SHORT).show()
                } else {
                    sendKeyStroke(keyCode)
                }
            }
        }
    }

    private fun routeButtonLabel(held: Boolean): String {
        val label = buttonLabels["ROUTE"] ?: defaultLabels["ROUTE"] ?: "ROUTE"
        return if (held) "$label ON" else label
    }

    private fun modifierButtonLabel(id: String, held: Boolean): String {
        val label = buttonLabels[id] ?: defaultLabels[id] ?: id
        return if (held) "$label ON" else label
    }

    /** GameActivity forwards these key edges to the same native input queue as hardware keys. */
    private fun sendKeyStroke(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        dispatchKey(keyCode, KeyEvent.ACTION_DOWN, now, now, 0)
        dispatchKey(keyCode, KeyEvent.ACTION_UP, now, now + 1, 0)
    }

    private fun dispatchKey(keyCode: Int, action: Int, downTime: Long, eventTime: Long, metaState: Int) {
        val event = KeyEvent(
            downTime,
            eventTime,
            action,
            keyCode,
            0,
            metaState,
            KeyCharacterMap.VIRTUAL_KEYBOARD,
            0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE,
        )
        activity.dispatchKeyEvent(event)
    }

    private data class DragOrigin(val rawX: Float, val rawY: Float, val viewX: Float, val viewY: Float)
    private data class RailDragOrigin(val rawX: Float, val rawY: Float, val left: Int, val top: Int)

    private val touchSlop = (8 * density)

    private companion object {
        const val LEGACY_PREFERENCES = "touch_hud"
        const val LEGACY_POSITIONS = "button_positions_v1"
    }
}
