package org.vera20k

import android.content.SharedPreferences
import android.view.KeyEvent
import kotlin.math.roundToInt

/** Persisted Android control layout and bindings to VERA's existing game inputs. */
internal object TouchHudSettings {
    const val PREFS = "iron_harbor_controls"
    const val HUD_ENABLED = "hud_enabled"
    const val HUD_VISIBLE = "hud_visible"
    const val HUD_POSITIONS = "hud_positions"
    const val HUD_SIZES = "hud_sizes"
    const val HUD_BUTTON_OPACITIES = "hud_button_opacities"
    const val HUD_BUTTON_LABELS = "hud_button_labels"
    const val HUD_SCALE = "hud_scale"
    const val HUD_OPACITY = "hud_opacity"
    const val HUD_LAYOUT = "hud_layout"
    const val HUD_CONTROL_SETS = "hud_control_sets"
    const val HUD_ACTIVE_SET = "hud_active_set"
    const val HUD_DOCK = "hud_dock"
    const val HUD_TOGGLE = "HUD_TOGGLE"
    const val HUD_TEXT = "HUD_TEXT"
    const val HUD_KB = "HUD_KB"
    const val HUD_SKEYS = "HUD_SKEYS"
    const val HUD_EDIT = "HUD_EDIT"
    const val HUD_HIDDEN = "hud_hidden"
    const val SET_ONE = "SET1"
    const val SET_TWO = "SET2"
    const val CONTROL_MODE = "control_mode"
    const val MODE_TOUCH = "touch"
    const val MODE_MIXED = "mixed"
    const val MODE_EXTERNAL = "external"
    const val DEFAULT_RAIL_ENABLED = false
    const val RAIL_ENABLED = "shortcut_rail_enabled"
    const val RAIL_VISIBLE = "shortcut_rail_visible"
    // RAIL_VISIBLE stores the configured shortcut ID list as a StringSet-like
    // encoding. Keep the drawer's show/hide state under its own Boolean key.
    const val RAIL_SHOWN = "shortcut_rail_shown"
    const val RAIL_POSITION = "shortcut_rail_position"
    const val RAIL_WIDTH_DP = "shortcut_rail_width_dp"
    const val RAIL_HEIGHT_DP = "shortcut_rail_height_dp"
    const val RAIL_ORDER = "shortcut_rail_order"
    const val RAIL_COLLAPSED = "shortcut_rail_collapsed"
    const val RAIL_PANEL = "shortcut_rail_panel"
    const val RAIL_HEADER = "shortcut_rail_header"
    const val RAIL_TILE = "shortcut_rail_tile"
    const val RAIL_KEY_COLOR = "shortcut_rail_key_color"
    const val RAIL_TEXT_COLOR = "shortcut_rail_text_color"
    const val RAIL_BORDER = "shortcut_rail_border"
    const val RAIL_OPACITY = "shortcut_rail_opacity"
    const val RAIL_ZOOM = "shortcut_rail_zoom"
    const val RAIL_SCALE = "shortcut_rail_scale"

    fun parseControlMode(value: String?): String = when (value?.trim()?.lowercase()) {
        MODE_TOUCH -> MODE_TOUCH
        MODE_EXTERNAL -> MODE_EXTERNAL
        else -> MODE_MIXED
    }

    const val LAYOUT_FREE = 0
    const val LAYOUT_TWO_THUMB = 1
    const val LAYOUT_YURI = 2

    data class Button(
        val id: String,
        val label: String,
        val defaultKeyCode: Int,
        val groupNumber: Int? = null,
        val shortcutLabel: String? = null,
    )

    // Android KeyEvent values match winit's physical keys. Direct YR commands
    // use their PC keys; click modifiers remain held until the battlefield
    // click/drag and are released on a second tap or lifecycle loss.
    private val commandButtons = listOf(
        Button("STOP", "STOP", 47),
        Button("GUARD", "GUARD", 35),
        Button("DEPLOY", "DEPLOY", 32),
        Button("SCATTER", "SCATTER", 52),
    ) + listOf(
        "FIRE" to "Force fire", "MOVE" to "Force move", "ADD" to "Add selection",
        "ATTACK" to "Attack move",
        "MORE" to "More commands", "BOX" to "Box selection", "ROUTE" to "Waypoint route",
        "HOME" to "Home base", "TYPE" to "Select matching units", "NEXT" to "Next unit",
        "PREV" to "Previous unit", "EVENT" to "Last event", "FOLLOW" to "Follow selection",
        "BRIEF" to "Mission briefing", "PSI" to "Yuri: Psi Wave", "MINER" to "Slave Miner deploy / pack",
        "REVEAL" to "Psychic Reveal", "DOMINATOR" to "Psychic Dominator",
        "MUTATOR" to "Genetic Mutator", "BUILD" to "Build / confirm placement",
        "PATROL" to "Patrol between two points",
    ).map { (id, label) ->
        val keyCode = when (id) {
            "FIRE" -> KeyEvent.KEYCODE_CTRL_LEFT
            "MOVE" -> KeyEvent.KEYCODE_ALT_LEFT
            "ADD" -> KeyEvent.KEYCODE_SHIFT_LEFT
            "ATTACK" -> KeyEvent.KEYCODE_CTRL_LEFT
            // Planning Mode is held while the player places successive route points.
            "ROUTE", "PATROL" -> KeyEvent.KEYCODE_Z
            "TYPE" -> 48 // T: select matching unit type
            "MINER" -> KeyEvent.KEYCODE_D // D: deploy/pack the selected unit.
            "NEXT" -> 41 // M: next unit
            "PREV" -> 42 // N: previous selection
            "EVENT" -> 62 // Space: last radar event
            "FOLLOW" -> 50 // V: VERA reserves F for Formation Line.
            "HOME" -> 36 // H: center on home/base
            else -> 0 // No direct single-key equivalent for this HUD action.
        }
        Button(id, label, keyCode)
    }

    private val groupButtons = (1..10).map { number ->
        val digit = if (number == 10) 0 else number
        Button("C$number", "C$number", 7 + digit, number, "Ctrl+$digit")
    }

    val setSelectorButtons = listOf(
        Button(SET_ONE, "SET 1", 0),
        Button(SET_TWO, "SET 2", 0),
    )
    /** Utility controls remain visible when the command HUD is hidden. */
    val utilityButtons = listOf(
        Button(HUD_EDIT, "EDIT", 0),
        Button(HUD_TOGGLE, "HIDE", 0),
        Button(HUD_TEXT, "TXT", 0),
        Button(HUD_KB, "KB", 0),
        Button(HUD_SKEYS, "SKEYS", 0),
    )
    // The set selectors participate in visibility/restore alongside actions,
    // but remain outside key remapping and engine command bindings.
    val buttons: List<Button> = commandButtons.take(4) + groupButtons + commandButtons.drop(4) + setSelectorButtons
    val layoutButtons: List<Button> = buttons + utilityButtons
    data class Shortcut(val id: String, val token: String, val enabled: Boolean = true)
    private val railKeyActions = listOf(
        Button("KEY_Q", "Q", KeyEvent.KEYCODE_Q),
        Button("KEY_W", "W", KeyEvent.KEYCODE_W),
        Button("KEY_E", "E", KeyEvent.KEYCODE_E),
        Button("KEY_R", "R", KeyEvent.KEYCODE_R),
    )
    private val shortcutActionCatalog = (buttons + railKeyActions)
        .filterNot { it.id == SET_ONE || it.id == SET_TWO }
    private val railPreferredOrder = groupButtons.map { it.id } + railKeyActions.map { it.id } +
        listOf("TYPE", "FIRE", "STOP", "GUARD", "DEPLOY", "HOME")
    private val orderedRailActions = railPreferredOrder.mapNotNull { id ->
        shortcutActionCatalog.firstOrNull { it.id == id }
    } + shortcutActionCatalog.filterNot { action -> railPreferredOrder.contains(action.id) }
    val shortcutCatalog: List<Shortcut> = orderedRailActions
        .map { button -> Shortcut(button.id, when (button.id) {
            "FIRE" -> "FATTACK"
            "MOVE" -> "FMOVE"
            "ATTACK" -> "AMOVE"
            "TYPE" -> "T"
            "HOME" -> "BASE"
            "KEY_Q" -> "Q"
            "KEY_W" -> "W"
            "KEY_E" -> "E"
            "KEY_R" -> "R"
            else -> button.groupNumber?.let { "C$it" } ?: button.id
        }) }
        .toMutableList()
        .apply {
            val stopIndex = indexOfFirst { it.id == "STOP" }.takeIf { it >= 0 } ?: size
            add(stopIndex, Shortcut("HOLD", "HOLD"))
        }
    val defaultRailVisible: Set<String> = shortcutCatalog.mapTo(linkedSetOf()) { it.id }
    val defaultRailOrder: List<String> = shortcutCatalog.map { it.id }
    fun shortcutAction(id: String): Button? = when (id) {
        // HOLD means keep the selected units in place: VERA's existing Stop
        // command is the supported engine action for that behavior.
        "HOLD" -> Button("HOLD", "HOLD", KeyEvent.KEYCODE_UNKNOWN)
        else -> buttons.firstOrNull { it.id == id } ?: railKeyActions.firstOrNull { it.id == id }
    }
    fun parseRailIds(encoded: String?, fallback: Set<String> = emptySet()): Set<String> {
        if (encoded == null) return fallback.toSet()
        val valid = shortcutCatalog.mapTo(hashSetOf()) { it.id }
        return encoded.split(',').map(String::trim).filter { it in valid }.toCollection(linkedSetOf())
    }

    /** Read legacy installs safely if an older build wrote a Boolean to this string key. */
    fun railVisibleIds(preferences: SharedPreferences): Set<String> = parseRailIds(
        runCatching { preferences.getString(RAIL_VISIBLE, null) }.getOrNull(),
        defaultRailVisible,
    )
    fun encodeRailIds(ids: Set<String>): String = shortcutCatalog.asSequence()
        .map { it.id }.filter { it in ids }.joinToString(",")
    fun parseRailOrder(encoded: String?): List<String> {
        val valid = shortcutCatalog.mapTo(hashSetOf()) { it.id }
        val parsed = encoded.orEmpty().split(',').map(String::trim).filter { it in valid }.distinct()
        return parsed + shortcutCatalog.map { it.id }.filterNot { it in parsed }
    }
    fun encodeRailOrder(ids: List<String>): String = parseRailOrder(ids.joinToString(",")).joinToString(",")
    fun clampRailOpacity(value: Int): Int = value.coerceIn(25, 100)
    fun clampRailZoom(value: Int): Int = value.coerceIn(75, 250)
    fun clampRailScale(value: Int): Int = value.coerceIn(MIN_RAIL_SCALE, MAX_RAIL_SCALE)
    fun toggleRailCollapsed(collapsed: Boolean): Boolean = !collapsed
    fun shouldShowRail(
        enabled: Boolean,
        foreground: Boolean,
        matchVisible: Boolean,
        railVisible: Boolean = true,
    ): Boolean = enabled && railVisible && foreground && matchVisible

    fun shouldShowHudOverlay(
        hudEnabled: Boolean,
        railEnabled: Boolean,
        railShown: Boolean,
        foreground: Boolean,
        matchVisible: Boolean,
    ): Boolean = foreground && matchVisible &&
        (hudEnabled || shouldShowRail(railEnabled, foreground, matchVisible, railShown))

    fun shortcutCanDispatch(
        action: Button?,
        shortcutEnabled: Boolean,
        hasDirectCommand: Boolean,
        hasCustomKey: Boolean = false,
        configuredKeyCode: Int? = action?.defaultKeyCode,
    ): Boolean {
        if (!shortcutEnabled || action == null) return false
        if (action.groupNumber != null) return true
        if (hasCustomKey) {
            return configuredKeyCode != KeyEvent.KEYCODE_UNKNOWN ||
                usesHeldModifierAction(action.id, configuredKeyCode)
        }
        return hasDirectCommand || action.defaultKeyCode != KeyEvent.KEYCODE_UNKNOWN ||
            usesHeldModifierAction(action.id, null)
    }
    fun shouldShowRailButton(enabled: Boolean, controlsVisible: Boolean): Boolean =
        enabled && controlsVisible
    fun toggleRailVisible(visible: Boolean): Boolean = !visible

    fun clampRailPosition(x: Float, y: Float): Pair<Float, Float> =
        x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)

    // Keep serialized v7 defaults unchanged; the live rail uses its fixed compact width.
    const val DEFAULT_RAIL_WIDTH_DP = 96
    const val LIVE_RAIL_WIDTH_DP = 78
    const val MIN_RAIL_SCALE = 70
    const val MAX_RAIL_SCALE = 100
    const val MIN_RAIL_WIDTH_DP = 88
    const val MAX_RAIL_WIDTH_DP = 160
    const val MIN_RAIL_HEIGHT_DP = 180
    const val MAX_RAIL_HEIGHT_DP = 680

    fun clampRailWidthDp(value: Int, availableWidthDp: Int): Int {
        val max = availableWidthDp.coerceIn(1, MAX_RAIL_WIDTH_DP)
        return value.coerceIn(minOf(MIN_RAIL_WIDTH_DP, max), max)
    }

    fun clampRailHeightDp(value: Int, availableHeightDp: Int): Int {
        val max = availableHeightDp.coerceIn(1, MAX_RAIL_HEIGHT_DP)
        return value.coerceIn(minOf(MIN_RAIL_HEIGHT_DP, max), max)
    }

    fun scaleRailDimensionDp(current: Int, scaleFactor: Float, min: Int, max: Int): Int =
        (current * scaleFactor).roundToInt().coerceIn(min.coerceAtMost(max), max.coerceAtLeast(min))

    fun clampRailDragPosition(
        x: Float,
        y: Float,
        minX: Int,
        minY: Int,
        maxX: Int,
        maxY: Int,
    ): Pair<Int, Int> =
        x.roundToInt().coerceIn(minX, maxX.coerceAtLeast(minX)) to
            y.roundToInt().coerceIn(minY, maxY.coerceAtLeast(minY))

    fun parseRailPosition(value: String?): Pair<Float, Float> {
        val parts = value?.split(',') ?: return 0.03f to 0.5f
        if (parts.size != 2) return 0.03f to 0.5f
        val x = parts[0].toFloatOrNull() ?: return 0.03f to 0.5f
        val y = parts[1].toFloatOrNull() ?: return 0.03f to 0.5f
        return clampRailPosition(x, y)
    }

    fun encodeRailPosition(x: Float, y: Float): String {
        val (boundedX, boundedY) = clampRailPosition(x, y)
        return "$boundedX,$boundedY"
    }
    fun railTileHeight(basePx: Int, zoom: Int): Int =
        (basePx.toLong() * clampRailZoom(zoom) / 100).coerceAtLeast(1).toInt()
    data class RailBounds(val left: Int, val top: Int, val width: Int, val height: Int)
    fun railBounds(screenWidth: Int, screenHeight: Int, density: Float): RailBounds {
        val width = (LIVE_RAIL_WIDTH_DP * density).toInt().coerceAtLeast(1)
        val height = screenHeight.coerceAtLeast(1)
        return RailBounds((10 * density).toInt(), (screenHeight - height) / 2, width, height)
    }
    fun railHitIndex(
        x: Float,
        y: Float,
        bounds: RailBounds,
        scrollY: Int,
        tileHeight: Int,
        count: Int,
        headerHeight: Int = 0,
        tileMargin: Int = 0,
    ): Int? {
        if (x < bounds.left || x >= bounds.left + bounds.width ||
            y < bounds.top || y >= bounds.top + bounds.height || tileHeight <= 0 || headerHeight < 0 || tileMargin < 0
        ) return null
        val contentY = (y - bounds.top - headerHeight + scrollY - tileMargin).toInt()
        val stride = tileHeight + 2 * tileMargin
        if (contentY < 0 || stride <= 0) return null
        val index = contentY / stride
        val offsetInRow = contentY % stride
        return index.takeIf { it in 0 until count && offsetInRow < tileHeight }
    }
    val defaultVisible: Set<String> = commandButtons.take(4).mapTo(linkedSetOf()) { it.id } +
        groupButtons.take(5).map { it.id } + listOf("TYPE") + setSelectorButtons.map { it.id }
    val remappableActions: List<Button> = commandButtons

    /** PC modifiers held while making the corresponding battlefield input. */
    fun modifierKeys(id: String): List<Int> = when (id) {
        "FIRE" -> listOf(KeyEvent.KEYCODE_CTRL_LEFT)
        "MOVE" -> listOf(KeyEvent.KEYCODE_ALT_LEFT)
        "ADD" -> listOf(KeyEvent.KEYCODE_SHIFT_LEFT)
        "ATTACK" -> listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_SHIFT_LEFT)
        else -> emptyList()
    }

    fun usesHeldModifierAction(id: String, customKeyCode: Int?): Boolean =
        modifierKeys(id).isNotEmpty() &&
            (customKeyCode == null || customKeyCode == KeyEvent.KEYCODE_UNKNOWN)

    fun parseVisible(encoded: String?, isStored: Boolean): Set<String> {
        if (!isStored) return defaultVisible
        if (encoded.isNullOrBlank()) return emptySet()
        val valid = buttons.mapTo(hashSetOf()) { it.id }
        return encoded.split(',').map(String::trim).filter { it in valid }.toCollection(linkedSetOf())
    }

    fun encodeVisible(ids: Set<String>): String {
        val selected = ids.toSet()
        return buttons.asSequence().map { it.id }.filter { it in selected }.joinToString(",")
    }

    fun clampScale(value: Int): Int = value.coerceIn(70, 150)
    fun clampOpacity(value: Int): Int = value.coerceIn(30, 100)
    fun clampButtonSize(value: Int): Int = value.coerceIn(70, 150)

    fun buttonPixels(basePixels: Int, globalScale: Int, buttonScale: Int): Int =
        (basePixels.toLong() * clampScale(globalScale) * clampButtonSize(buttonScale) / 10_000L)
            .coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()

    fun buttonAlpha(opacity: Int): Float = clampOpacity(opacity) / 100f

    fun buttonOpacity(id: String, opacities: Map<String, Int>, fallback: Int): Int =
        clampOpacity(opacities[id] ?: fallback)

    fun visibleForSet(visible: Set<String>, controlSets: Map<String, Int>, activeSet: Int): Set<String> =
        buttons.asSequence()
            .filter { it.id in visible }
            .filter {
                it.groupNumber != null || it.id == SET_ONE || it.id == SET_TWO ||
                    activeSet == 0 || (controlSets[it.id] ?: 0) == 0 || controlSets[it.id] == activeSet
            }
            .mapTo(linkedSetOf()) { it.id }

    fun defaultPosition(id: String, layout: Int = LAYOUT_FREE, dock: Int = 0): Pair<Float, Float> {
        if (id == HUD_EDIT) return when (dock.coerceIn(0, 2)) {
            0 -> 0.03f to 0.05f
            1 -> 0.03f to 0.05f
            else -> 0.90f to 0.05f
        }
        if (id == HUD_TOGGLE) return when (dock.coerceIn(0, 2)) {
            0 -> 0.03f to 0.90f
            1 -> 0.03f to 0.50f
            else -> 0.90f to 0.90f
        }
        if (id == HUD_TEXT) return when (dock.coerceIn(0, 2)) {
            0 -> 0.03f to 0.78f
            1 -> 0.03f to 0.61f
            else -> 0.90f to 0.78f
        }
        if (id == HUD_KB) return 0.04f to 0.72f
        if (id == HUD_SKEYS) return 0.04f to 0.62f
        if (id == SET_ONE) return 0.48f to 0.06f
        if (id == SET_TWO) return 0.64f to 0.06f
        val button = buttons.firstOrNull { it.id == id } ?: return 0.85f to 0.85f
        val actionIndex = commandButtons.indexOfFirst { it.id == id }
        if (dock == 1) {
            if (button.groupNumber != null) return 0.03f to (0.06f + (button.groupNumber - 1) * 0.085f).coerceAtMost(0.88f)
            val slot = actionIndex.coerceAtLeast(0)
            return (0.15f + (slot % 2) * 0.12f) to (0.06f + (slot / 2) * 0.085f).coerceAtMost(0.88f)
        }
        if (dock == 2) {
            if (button.groupNumber != null) return 0.92f to (0.06f + (button.groupNumber - 1) * 0.085f).coerceAtMost(0.88f)
            val slot = actionIndex.coerceAtLeast(0)
            return (0.48f + (slot % 4) * 0.12f) to (0.82f - (slot / 4) * 0.12f).coerceAtLeast(0.06f)
        }
        if (layout == LAYOUT_TWO_THUMB) {
            if (button.groupNumber != null) return 0.03f to (0.10f + ((button.groupNumber - 1) % 5) * 0.15f)
            if (actionIndex >= 4) {
                val slot = actionIndex - 4
                return (0.55f + (slot % 4) * 0.12f) to (0.09f + (slot / 4) * 0.14f).coerceAtMost(0.79f)
            }
            return when (id) {
                "STOP" -> 0.05f to 0.73f
                "GUARD" -> 0.17f to 0.73f
                "DEPLOY" -> 0.29f to 0.73f
                "SCATTER" -> 0.41f to 0.73f
                else -> 0.86f to 0.82f
            }
        }
        if (layout == LAYOUT_YURI) {
            if (button.groupNumber != null) return 0.91f to (0.08f + ((button.groupNumber - 1) % 5) * 0.15f)
            if (actionIndex >= 4) {
                val slot = actionIndex - 4
                return (0.52f + (slot % 4) * 0.12f) to (0.08f + (slot / 4) * 0.14f).coerceAtMost(0.78f)
            }
            return when (id) {
                "STOP" -> 0.03f to 0.78f
                "GUARD" -> 0.14f to 0.78f
                "DEPLOY" -> 0.25f to 0.78f
                "SCATTER" -> 0.36f to 0.78f
                else -> 0.78f to 0.84f
            }
        }
        val index = button.groupNumber?.minus(1) ?: actionIndex.coerceAtLeast(0)
        val row = if (button.groupNumber == null) 0 else 1 + index / 5
        val column = if (button.groupNumber == null) index % 8 else index % 5
        val actionRow = if (button.groupNumber == null) index / 8 else row
        return (0.04f + column * 0.12f).coerceIn(0f, 1f) to
            (if (button.groupNumber == null) 0.82f - actionRow * 0.14f else 0.10f + actionRow * 0.15f).coerceIn(0f, 1f)
    }

    fun parsePositions(encoded: String?): Map<String, Pair<Float, Float>> {
        val valid = layoutButtons.mapTo(hashSetOf()) { it.id }
        val result = linkedMapOf<String, Pair<Float, Float>>()
        encoded.orEmpty().split(';').forEach { entry ->
            val pair = entry.split(':', limit = 2)
            if (pair.size != 2 || pair[0] !in valid) return@forEach
            val values = pair[1].split(',')
            if (values.size < 2) return@forEach
            val x = values[0].toFloatOrNull() ?: return@forEach
            val y = values[1].toFloatOrNull() ?: return@forEach
            if (!x.isFinite() || !y.isFinite()) return@forEach
            result[pair[0]] = x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
        }
        return result
    }

    fun encodePositions(positions: Map<String, Pair<Float, Float>>): String = layoutButtons.asSequence()
        .map { it.id }
        .mapNotNull { id -> positions[id]?.let { id to it } }
        .joinToString(";") { (id, point) -> "$id:${point.first.coerceIn(0f, 1f)},${point.second.coerceIn(0f, 1f)}" }

    fun parseSizes(encoded: String?): Map<String, Int> {
        val valid = layoutButtons.mapTo(hashSetOf()) { it.id }
        return encoded.orEmpty().split(';').mapNotNull { entry ->
            val pair = entry.split(':', limit = 2)
            if (pair.size != 2 || pair[0] !in valid) return@mapNotNull null
            val size = pair[1].toIntOrNull() ?: return@mapNotNull null
            pair[0] to clampButtonSize(size)
        }.toMap()
    }

    fun encodeSizes(sizes: Map<String, Int>): String = layoutButtons.asSequence()
        .mapNotNull { button -> sizes[button.id]?.let { button.id to clampButtonSize(it) } }
        .joinToString(";") { (id, size) -> "$id:$size" }

    fun parseButtonOpacities(encoded: String?): Map<String, Int> {
        val valid = layoutButtons.mapTo(hashSetOf()) { it.id }
        return encoded.orEmpty().split(';').mapNotNull { entry ->
            val pair = entry.split(':', limit = 2)
            if (pair.size != 2 || pair[0] !in valid) return@mapNotNull null
            val opacity = pair[1].toIntOrNull() ?: return@mapNotNull null
            pair[0] to clampOpacity(opacity)
        }.toMap()
    }

    fun encodeButtonOpacities(opacities: Map<String, Int>): String = layoutButtons.asSequence()
        .mapNotNull { button -> opacities[button.id]?.let { button.id to clampOpacity(it) } }
        .joinToString(";") { (id, opacity) -> "$id:$opacity" }

    fun sanitizeButtonLabel(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.any { it.isISOControl() || it == ':' || it == ';' }) return null
        val label = trimmed.replace(Regex("\\s+"), " ")
        return label.takeIf { it.isNotEmpty() && it.length <= 8 }
    }

    fun parseButtonLabels(encoded: String?): Map<String, String> {
        val valid = layoutButtons.mapTo(hashSetOf()) { it.id }
        return encoded.orEmpty().split(';').mapNotNull { entry ->
            val pair = entry.split(':', limit = 2)
            if (pair.size != 2 || pair[0] !in valid) return@mapNotNull null
            sanitizeButtonLabel(pair[1])?.let { pair[0] to it }
        }.toMap()
    }

    fun encodeButtonLabels(labels: Map<String, String>): String = layoutButtons.asSequence()
        .mapNotNull { button -> labels[button.id]?.let(::sanitizeButtonLabel)?.let { button.id to it } }
        .joinToString(";") { (id, label) -> "$id:$label" }

    /** Stable, dependency-free backup format. Each value is validated on restore. */
    fun encodeLayoutBackup(
        visible: Set<String>,
        positions: Map<String, Pair<Float, Float>>,
        sizes: Map<String, Int>,
        scale: Int,
        opacity: Int,
        layout: Int,
        keyBindings: Map<String, Int> = emptyMap(),
        controlSets: Map<String, Int> = emptyMap(),
        dock: Int = 0,
        activeSet: Int = 1,
        hidden: Boolean = false,
        buttonOpacities: Map<String, Int> = emptyMap(),
        buttonLabels: Map<String, String> = emptyMap(),
        railEnabled: Boolean = DEFAULT_RAIL_ENABLED,
        railVisible: Set<String> = defaultRailVisible,
        railOrder: List<String> = defaultRailOrder,
        railCollapsed: Boolean = false,
        railColors: Map<String, Int> = emptyMap(),
        railOpacity: Int = 95,
        railZoom: Int = 100,
        railScale: Int = 100,
        railWidthDp: Int = DEFAULT_RAIL_WIDTH_DP,
        railHeightDp: Int = 0,
    ): String = listOf(
        "format=iron-harbor-hud",
        "version=7",
        "visible=${encodeVisible(visible)}",
        "positions=${encodePositions(positions)}",
        "sizes=${encodeSizes(sizes)}",
        "keybindings=${encodeKeyBindings(keyBindings)}",
        "controlsets=${encodeControlSets(controlSets)}",
        "dock=${dock.coerceIn(0, 2)}",
        "activeSet=${activeSet.coerceIn(1, 2)}",
        "hidden=$hidden",
        "buttonOpacities=${encodeButtonOpacities(buttonOpacities)}",
        "buttonLabels=${encodeButtonLabels(buttonLabels)}",
        "railEnabled=$railEnabled",
        "railVisible=${encodeRailIds(railVisible)}",
        "railOrder=${encodeRailOrder(railOrder)}",
        "railCollapsed=$railCollapsed",
        "railPanel=${railColors[RAIL_PANEL] ?: 0xFF10191D.toInt()}",
        "railHeader=${railColors[RAIL_HEADER] ?: 0xFF26383A.toInt()}",
        "railTile=${railColors[RAIL_TILE] ?: 0xFF293B38.toInt()}",
        "railKeyColor=${railColors[RAIL_KEY_COLOR] ?: 0xFFDFBD76.toInt()}",
        "railTextColor=${railColors[RAIL_TEXT_COLOR] ?: 0xFFEDF2EC.toInt()}",
        "railBorder=${railColors[RAIL_BORDER] ?: 0xFF7C9C7C.toInt()}",
        "railOpacity=${clampRailOpacity(railOpacity)}",
        "railZoom=${clampRailZoom(railZoom)}",
        "railScale=${clampRailScale(railScale)}",
        "railWidthDp=${clampRailWidthDp(railWidthDp, MAX_RAIL_WIDTH_DP)}",
        "railHeightDp=${railHeightDp.coerceIn(0, MAX_RAIL_HEIGHT_DP)}",
        "scale=${clampScale(scale)}",
        "opacity=${clampOpacity(opacity)}",
        "layout=${layout.coerceIn(LAYOUT_FREE, LAYOUT_YURI)}",
        "",
    ).joinToString("\n")

    data class LayoutBackup(
        val visible: Set<String>,
        val positions: Map<String, Pair<Float, Float>>,
        val sizes: Map<String, Int>,
        val scale: Int,
        val opacity: Int,
        val layout: Int,
        val keyBindings: Map<String, Int>,
        val controlSets: Map<String, Int>,
        val dock: Int,
        val activeSet: Int,
        val hidden: Boolean,
        val buttonOpacities: Map<String, Int>,
        val buttonLabels: Map<String, String>,
        val railEnabled: Boolean,
        val railVisible: Set<String>,
        val railOrder: List<String>,
        val railCollapsed: Boolean,
        val railColors: Map<String, Int>,
        val railOpacity: Int,
        val railZoom: Int,
        val railScale: Int,
        val railWidthDp: Int,
        val railHeightDp: Int,
    )

    fun decodeLayoutBackup(source: String): LayoutBackup? {
        val fields = source.lineSequence().mapNotNull { line ->
            val separator = line.indexOf('=')
            if (separator <= 0) null else line.substring(0, separator) to line.substring(separator + 1)
        }.toMap()
        val version = fields["version"]?.toIntOrNull()
        if (fields["format"] != "iron-harbor-hud" || version == null || version !in 1..7) return null
        val visible = parseVisible(fields["visible"], true)
        val scale = fields["scale"]?.toIntOrNull() ?: return null
        val opacity = fields["opacity"]?.toIntOrNull() ?: return null
        val layout = fields["layout"]?.toIntOrNull() ?: return null
        val dock = if (version >= 3) fields["dock"]?.toIntOrNull() ?: return null else 0
        val activeSet = fields["activeSet"]?.toIntOrNull() ?: 1
        val hidden = when (fields["hidden"]?.lowercase()) {
            null, "false" -> false
            "true" -> true
            else -> return null
        }
        if (scale !in 70..150 || opacity !in 30..100 || layout !in LAYOUT_FREE..LAYOUT_YURI || dock !in 0..2 || activeSet !in 1..2) return null
        fun backupBoolean(key: String, fallback: Boolean): Boolean? = when (fields[key]?.lowercase()) {
            null -> fallback
            "true" -> true
            "false" -> false
            else -> null
        }
        val railEnabled = backupBoolean("railEnabled", DEFAULT_RAIL_ENABLED) ?: return null
        val railCollapsed = backupBoolean("railCollapsed", false) ?: return null
        val railOpacity = fields["railOpacity"]?.toIntOrNull() ?: 95
        val railZoom = fields["railZoom"]?.toIntOrNull() ?: 100
        val railScale = fields["railScale"]?.toIntOrNull() ?: 100
        if (railOpacity !in 25..100 || railZoom !in 75..250) return null
        if (railScale !in MIN_RAIL_SCALE..MAX_RAIL_SCALE) return null
        val railWidthDp = if (version >= 7) fields["railWidthDp"]?.toIntOrNull() ?: return null else DEFAULT_RAIL_WIDTH_DP
        val railHeightDp = if (version >= 7) fields["railHeightDp"]?.toIntOrNull() ?: return null else 0
        if (railWidthDp !in MIN_RAIL_WIDTH_DP..MAX_RAIL_WIDTH_DP || railHeightDp !in 0..MAX_RAIL_HEIGHT_DP) return null
        val railColors = if (version >= 6) mapOf(
            RAIL_PANEL to (fields["railPanel"]?.toIntOrNull() ?: return null),
            RAIL_HEADER to (fields["railHeader"]?.toIntOrNull() ?: return null),
            RAIL_TILE to (fields["railTile"]?.toIntOrNull() ?: return null),
            RAIL_KEY_COLOR to (fields["railKeyColor"]?.toIntOrNull() ?: return null),
            RAIL_TEXT_COLOR to (fields["railTextColor"]?.toIntOrNull() ?: return null),
            RAIL_BORDER to (fields["railBorder"]?.toIntOrNull() ?: return null),
        ) else emptyMap()
        return LayoutBackup(
            visible,
            parsePositions(fields["positions"]),
            parseSizes(fields["sizes"]),
            scale,
            opacity,
            layout,
            parseKeyBindings(fields["keybindings"]),
            if (version >= 2) parseControlSets(fields["controlsets"]) else emptyMap(),
            dock,
            activeSet,
            hidden,
            if (version >= 4) parseButtonOpacities(fields["buttonOpacities"]) else emptyMap(),
            if (version >= 5) parseButtonLabels(fields["buttonLabels"]) else emptyMap(),
            if (version >= 6) railEnabled else false,
            if (version >= 6) parseRailIds(fields["railVisible"]) else defaultRailVisible,
            if (version >= 6) parseRailOrder(fields["railOrder"]) else defaultRailOrder,
            if (version >= 6) railCollapsed else false,
            railColors,
            if (version >= 6) clampRailOpacity(railOpacity) else 95,
            if (version >= 6) clampRailZoom(railZoom) else 100,
            clampRailScale(railScale),
            railWidthDp,
            railHeightDp,
        )
    }

    fun parseKeyBindings(encoded: String?): Map<String, Int> {
        val valid = remappableActions.mapTo(hashSetOf()) { it.id }
        return encoded.orEmpty().split(';').mapNotNull { entry ->
            val pair = entry.split(':', limit = 2)
            if (pair.size != 2 || pair[0] !in valid) return@mapNotNull null
            val keyCode = pair[1].toIntOrNull() ?: return@mapNotNull null
            if (keyCode !in 1..1024) return@mapNotNull null
            pair[0] to keyCode
        }.toMap()
    }

    fun encodeKeyBindings(keyBindings: Map<String, Int>): String = remappableActions.asSequence()
        .mapNotNull { action -> keyBindings[action.id]?.takeIf { it in 1..1024 }?.let { action.id to it } }
        .joinToString(";") { (id, keyCode) -> "$id:$keyCode" }

    fun parseControlSets(encoded: String?): Map<String, Int> {
        val valid = remappableActions.mapTo(hashSetOf()) { it.id }
        return encoded.orEmpty().split(';').mapNotNull { entry ->
            val pair = entry.split(':', limit = 2)
            if (pair.size != 2 || pair[0] !in valid) return@mapNotNull null
            val set = pair[1].toIntOrNull() ?: return@mapNotNull null
            if (set !in 0..2) return@mapNotNull null
            pair[0] to set
        }.toMap()
    }

    fun encodeControlSets(controlSets: Map<String, Int>): String = remappableActions.asSequence()
        .mapNotNull { action -> controlSets[action.id]?.takeIf { it in 0..2 }?.let { action.id to it } }
        .joinToString(";") { (id, set) -> "$id:$set" }
}
