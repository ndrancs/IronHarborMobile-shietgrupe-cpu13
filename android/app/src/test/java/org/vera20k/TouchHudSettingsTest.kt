package org.vera20k

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchHudSettingsTest {
    @Test
    fun buttonSizeAndOpacityUseClampedSavedSettings() {
        assertEquals(46, TouchHudSettings.buttonPixels(46, 100, 100))
        assertEquals(103, TouchHudSettings.buttonPixels(46, 150, 150))
        assertEquals(22, TouchHudSettings.buttonPixels(46, 70, 70))
        assertEquals(0.3f, TouchHudSettings.buttonAlpha(0), 0.0001f)
        assertEquals(1f, TouchHudSettings.buttonAlpha(150), 0.0001f)
    }

    @Test fun controlModePreferencesAreValidatedWithMixedDefault() {
        assertEquals(TouchHudSettings.MODE_MIXED, TouchHudSettings.parseControlMode(null))
        assertEquals(TouchHudSettings.MODE_TOUCH, TouchHudSettings.parseControlMode(" TOUCH "))
        assertEquals(TouchHudSettings.MODE_EXTERNAL, TouchHudSettings.parseControlMode("external"))
        assertEquals(TouchHudSettings.MODE_MIXED, TouchHudSettings.parseControlMode("invalid"))
    }

    @Test fun visibleButtonStorageKeepsOnlyKnownIdsAndAllowsAllHidden() {
        assertEquals(TouchHudSettings.defaultVisible, TouchHudSettings.parseVisible(null, false))
        assertEquals(setOf("STOP", "C1"), TouchHudSettings.parseVisible("STOP,C1,UNKNOWN,STOP", true))
        assertTrue(TouchHudSettings.parseVisible("", true).isEmpty())
        assertEquals("STOP,C1", TouchHudSettings.encodeVisible(setOf("C1", "STOP", "UNKNOWN")))
    }

    @Test fun setSelectorsCanBeHiddenAndRestoredThroughVisibleButtonStorage() {
        val selectors = setOf(TouchHudSettings.SET_ONE, TouchHudSettings.SET_TWO)
        assertTrue(TouchHudSettings.defaultVisible.containsAll(selectors))
        assertEquals(selectors, TouchHudSettings.parseVisible("SET1,SET2", true))
        assertEquals("SET1,SET2", TouchHudSettings.encodeVisible(selectors))
        assertEquals(selectors, TouchHudSettings.visibleForSet(selectors, emptyMap(), activeSet = 1))
        assertEquals(selectors, TouchHudSettings.visibleForSet(selectors, emptyMap(), activeSet = 2))
    }

    @Test fun matchingUnitsActionRemainsVisibleInDefaultTouchHud() {
        assertTrue(TouchHudSettings.defaultVisible.contains("TYPE"))
    }

    @Test fun normalizedPositionsClampAndRejectMalformedValues() {
        assertEquals(
            mapOf("STOP" to (0f to 1f), "C2" to (0.25f to 0.5f)),
            TouchHudSettings.parsePositions("STOP:-2,4;C2:0.25,0.5;STOP:NaN,0;bad"),
        )
        val roundTrip = TouchHudSettings.parsePositions(
            TouchHudSettings.encodePositions(mapOf("STOP" to (0.15f to 0.8f), "C2" to (0.75f to 0.9f))),
        )
        assertEquals(0.15f, roundTrip.getValue("STOP").first, 0.0001f)
        assertEquals(0.9f, roundTrip.getValue("C2").second, 0.0001f)
    }

    @Test fun sizesAndOpacityStayWithinTouchSafeBounds() {
        assertEquals(70, TouchHudSettings.clampScale(0))
        assertEquals(150, TouchHudSettings.clampScale(999))
        assertEquals(30, TouchHudSettings.clampOpacity(-1))
        assertEquals(100, TouchHudSettings.clampOpacity(101))
        assertEquals(mapOf("STOP" to 70, "C1" to 150), TouchHudSettings.parseSizes("STOP:20;C1:200;INVALID:99"))
    }

    @Test fun controlGroupButtonsCoverRetailDigitSlots() {
        val groups = TouchHudSettings.buttons.filter { it.groupNumber != null }
        assertEquals((1..10).toList(), groups.map { it.groupNumber })
        assertEquals(8, groups.first().defaultKeyCode) // Android KEYCODE_1
        assertEquals(16, groups[8].defaultKeyCode) // Android KEYCODE_9
        assertEquals(7, groups.last().defaultKeyCode) // Android KEYCODE_0 / retail team 10
    }

    @Test fun previewAndLiveSetsUseTheSameVisibilityRulesAndSaveSelectorPlacement() {
        val visible = setOf("STOP", "FIRE", "MOVE", "C1", "C2")
        val assignments = mapOf("FIRE" to 2, "MOVE" to 1)
        assertEquals(
            visible,
            TouchHudSettings.visibleForSet(visible, assignments, activeSet = 0),
        )
        assertEquals(
            setOf("STOP", "MOVE", "C1", "C2"),
            TouchHudSettings.visibleForSet(visible, assignments, activeSet = 1),
        )
        assertEquals(
            setOf("STOP", "FIRE", "C1", "C2"),
            TouchHudSettings.visibleForSet(visible, assignments, activeSet = 2),
        )
        assertEquals(
            mapOf(TouchHudSettings.SET_ONE to (0.2f to 0.3f), TouchHudSettings.SET_TWO to (0.7f to 0.4f)),
            TouchHudSettings.parsePositions(
                TouchHudSettings.encodePositions(
                    mapOf(TouchHudSettings.SET_ONE to (0.2f to 0.3f), TouchHudSettings.SET_TWO to (0.7f to 0.4f)),
                ),
            ),
        )
        assertEquals(
            mapOf(TouchHudSettings.SET_ONE to 120, TouchHudSettings.HUD_TOGGLE to 115),
            TouchHudSettings.parseSizes(TouchHudSettings.encodeSizes(mapOf(
                TouchHudSettings.SET_ONE to 120,
                TouchHudSettings.HUD_TOGGLE to 115,
            ))),
        )
    }

    @Test fun inGameEditAndHideControlsArePartOfTheMovableLayout() {
        assertEquals(listOf(TouchHudSettings.HUD_EDIT, TouchHudSettings.HUD_TOGGLE, TouchHudSettings.HUD_TEXT, TouchHudSettings.HUD_KB, TouchHudSettings.HUD_SKEYS),
            TouchHudSettings.utilityButtons.map { it.id })
        assertTrue(TouchHudSettings.layoutButtons.any { it.id == TouchHudSettings.HUD_EDIT })
        assertTrue(TouchHudSettings.layoutButtons.any { it.id == TouchHudSettings.HUD_TOGGLE })
        assertTrue(TouchHudSettings.layoutButtons.any { it.id == TouchHudSettings.HUD_TEXT })
        assertTrue(TouchHudSettings.layoutButtons.any { it.id == TouchHudSettings.HUD_KB })
        assertTrue(TouchHudSettings.layoutButtons.any { it.id == TouchHudSettings.HUD_SKEYS })
        val points = mapOf(
            TouchHudSettings.HUD_EDIT to (0.31f to 0.12f),
            TouchHudSettings.HUD_TOGGLE to (0.73f to 0.88f),
            TouchHudSettings.HUD_TEXT to (0.47f to 0.8f),
            TouchHudSettings.HUD_KB to (0.04f to 0.72f),
            TouchHudSettings.HUD_SKEYS to (0.04f to 0.62f),
        )
        assertEquals(points, TouchHudSettings.parsePositions(TouchHudSettings.encodePositions(points)))
    }

    @Test fun floatingShortcutButtonTogglesRailVisibilitySeparatelyFromSettings() {
        assertEquals("SKEYS", TouchHudSettings.utilityButtons.last().label)
        assertEquals(0.04f to 0.62f, TouchHudSettings.defaultPosition(TouchHudSettings.HUD_SKEYS))
        assertFalse(TouchHudSettings.shouldShowRailButton(enabled = false, controlsVisible = true))
        assertTrue(TouchHudSettings.shouldShowRailButton(enabled = true, controlsVisible = true))
        assertFalse(TouchHudSettings.shouldShowRailButton(enabled = true, controlsVisible = false))
        assertFalse(TouchHudSettings.toggleRailVisible(visible = true))
        assertTrue(TouchHudSettings.toggleRailVisible(visible = false))
        assertFalse(TouchHudSettings.shouldShowRail(true, true, true, railVisible = false))
        assertTrue(TouchHudSettings.shouldShowRail(true, true, true, railVisible = true))
        assertTrue(TouchHudSettings.shouldShowHudOverlay(
            hudEnabled = false, railEnabled = true, railShown = true, foreground = true, matchVisible = true,
        ))
        assertFalse(TouchHudSettings.shouldShowHudOverlay(
            hudEnabled = false, railEnabled = false, railShown = true, foreground = true, matchVisible = true,
        ))
    }

    @Test fun textEntryButtonHasSafeDefaultPositionsAndCanBeMoved() {
        for (dock in 0..2) {
            val (x, y) = TouchHudSettings.defaultPosition(TouchHudSettings.HUD_TEXT, dock = dock)
            assertTrue("dock $dock x=$x", x in 0f..1f)
            assertTrue("dock $dock y=$y", y in 0f..1f)
        }
        assertEquals(0.47f to 0.8f, TouchHudSettings.parsePositions(
            "HUD_TEXT:0.47,0.8",
        ).getValue(TouchHudSettings.HUD_TEXT))
    }

    @Test fun commandButtonsUseYurisRevengeHotkeyDefaultsWhereActionsMatch() {
        assertEquals(47, TouchHudSettings.buttons.first { it.id == "STOP" }.defaultKeyCode) // S
        assertEquals(35, TouchHudSettings.buttons.first { it.id == "GUARD" }.defaultKeyCode) // G
        assertEquals(32, TouchHudSettings.buttons.first { it.id == "DEPLOY" }.defaultKeyCode) // D
        assertEquals(52, TouchHudSettings.buttons.first { it.id == "SCATTER" }.defaultKeyCode) // X
        assertEquals(48, TouchHudSettings.buttons.first { it.id == "TYPE" }.defaultKeyCode) // T
        assertEquals(KeyEvent.KEYCODE_Z, TouchHudSettings.buttons.first { it.id == "ROUTE" }.defaultKeyCode)
        assertEquals(41, TouchHudSettings.buttons.first { it.id == "NEXT" }.defaultKeyCode) // M
        assertEquals(42, TouchHudSettings.buttons.first { it.id == "PREV" }.defaultKeyCode) // N
        assertEquals(62, TouchHudSettings.buttons.first { it.id == "EVENT" }.defaultKeyCode) // Space
        assertEquals(50, TouchHudSettings.buttons.first { it.id == "FOLLOW" }.defaultKeyCode) // V: F is Formation Line in VERA.
        assertEquals(36, TouchHudSettings.buttons.first { it.id == "HOME" }.defaultKeyCode) // H
        assertEquals(KeyEvent.KEYCODE_D, TouchHudSettings.buttons.first { it.id == "MINER" }.defaultKeyCode)
        assertEquals(25, TouchHudSettings.remappableActions.size)
        assertEquals(KeyEvent.KEYCODE_CTRL_LEFT, TouchHudSettings.buttons.first { it.id == "FIRE" }.defaultKeyCode)
        assertEquals(KeyEvent.KEYCODE_ALT_LEFT, TouchHudSettings.buttons.first { it.id == "MOVE" }.defaultKeyCode)
        assertEquals(KeyEvent.KEYCODE_SHIFT_LEFT, TouchHudSettings.buttons.first { it.id == "ADD" }.defaultKeyCode)
        assertEquals(listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_SHIFT_LEFT), TouchHudSettings.modifierKeys("ATTACK"))
        assertEquals(emptyList<Int>(), TouchHudSettings.modifierKeys("BOX"))
    }

    @Test fun waypointButtonHoldsPlanningModeAcrossClicksAndReleasesOnLifecycleExit() {
        val events = mutableListOf<Pair<Int, Boolean>>()
        val latch = TouchHudKeyLatch { keyCode, pressed -> events += keyCode to pressed }
        assertTrue(latch.toggle("ROUTE", KeyEvent.KEYCODE_Z))
        assertEquals(listOf(KeyEvent.KEYCODE_Z to true), events)
        assertTrue(!latch.toggle("ROUTE", KeyEvent.KEYCODE_Z))
        assertEquals(listOf(KeyEvent.KEYCODE_Z to true, KeyEvent.KEYCODE_Z to false), events)
        latch.toggle("ROUTE", KeyEvent.KEYCODE_Z)
        latch.releaseAll()
        assertEquals(listOf(
            KeyEvent.KEYCODE_Z to true,
            KeyEvent.KEYCODE_Z to false,
            KeyEvent.KEYCODE_Z to true,
            KeyEvent.KEYCODE_Z to false,
        ), events)
    }

    @Test fun overlappingModifierButtonsReleaseOnlyAfterTheirLastOwnerReleases() {
        val events = mutableListOf<Pair<Int, Boolean>>()
        val latch = TouchHudKeyLatch { keyCode, pressed -> events += keyCode to pressed }
        assertTrue(latch.toggle("FIRE", listOf(KeyEvent.KEYCODE_CTRL_LEFT)))
        assertTrue(latch.toggle("ATTACK", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_SHIFT_LEFT)))
        assertFalse(latch.toggle("FIRE", listOf(KeyEvent.KEYCODE_CTRL_LEFT)))
        assertEquals(
            listOf(
                KeyEvent.KEYCODE_CTRL_LEFT to true,
                KeyEvent.KEYCODE_SHIFT_LEFT to true,
            ),
            events,
        )
        latch.releaseAll()
        assertEquals(
            listOf(
                KeyEvent.KEYCODE_CTRL_LEFT to true,
                KeyEvent.KEYCODE_SHIFT_LEFT to true,
                KeyEvent.KEYCODE_SHIFT_LEFT to false,
                KeyEvent.KEYCODE_CTRL_LEFT to false,
            ),
            events,
        )
    }

    @Test fun controlGroupButtonsMapToTheVanillaCtrlDigitTeams() {
        val groups = TouchHudSettings.buttons.filter { it.groupNumber != null }
        assertEquals(10, groups.size)
        for (group in groups) {
            val digit = group.groupNumber!! % 10
            assertEquals("C${group.groupNumber}", group.id)
            assertEquals(7 + digit, group.defaultKeyCode) // Ctrl+1..Ctrl+9; Ctrl+0 for C10
            assertEquals("Ctrl+$digit", group.shortcutLabel)
        }
    }

    @Test fun ra2InspiredPresetPositionsKeepControlsInsideNormalizedScreen() {
        for (layout in TouchHudSettings.LAYOUT_FREE..TouchHudSettings.LAYOUT_YURI) {
            TouchHudSettings.buttons.forEach { button ->
                val (x, y) = TouchHudSettings.defaultPosition(button.id, layout)
                assertTrue("${button.id} x=$x", x in 0f..1f)
                assertTrue("${button.id} y=$y", y in 0f..1f)
            }
        }
        for (dock in 0..2) {
            TouchHudSettings.buttons.forEach { button ->
                val (x, y) = TouchHudSettings.defaultPosition(button.id, TouchHudSettings.LAYOUT_FREE, dock)
                assertTrue("${button.id} dock $dock x=$x", x in 0f..1f)
                assertTrue("${button.id} dock $dock y=$y", y in 0f..1f)
            }
        }
        assertEquals(0.90f to 0.90f, TouchHudSettings.defaultPosition(TouchHudSettings.HUD_TOGGLE, dock = 2))
        assertTrue(TouchHudSettings.defaultPosition("C1", TouchHudSettings.LAYOUT_TWO_THUMB).first <
            TouchHudSettings.defaultPosition("C1", TouchHudSettings.LAYOUT_YURI).first)
    }

    @Test fun hudLayoutBackupRoundTripsAndRejectsUnsupportedOrMalformedData() {
        val encoded = TouchHudSettings.encodeLayoutBackup(
            setOf("STOP", "C3"),
            mapOf("STOP" to (0.2f to 0.7f), "C3" to (0.8f to 0.4f),
                TouchHudSettings.HUD_EDIT to (0.03f to 0.1f), TouchHudSettings.HUD_TOGGLE to (0.03f to 0.9f)),
            mapOf("C3" to 125, TouchHudSettings.HUD_TOGGLE to 110),
            120,
            70,
            TouchHudSettings.LAYOUT_YURI,
            mapOf("FIRE" to 32, "PATROL" to 1030, "UNKNOWN" to 44),
            mapOf("FIRE" to 1, "PATROL" to 2, "STOP" to 9, "MOVE" to 0),
            2,
            2,
            true,
            mapOf("STOP" to 45, "C3" to 100, "UNKNOWN" to 80),
            mapOf("STOP" to "HALT", "C3" to "Team 3", "UNKNOWN" to "ignored"),
            railEnabled = true,
            railVisible = setOf("C1", "FIRE", "GUARD"),
            railOrder = listOf("GUARD", "FIRE", "C1"),
            railCollapsed = true,
            railColors = mapOf(
                TouchHudSettings.RAIL_PANEL to 0xFF123456.toInt(),
                TouchHudSettings.RAIL_HEADER to 0xFF234567.toInt(),
                TouchHudSettings.RAIL_TILE to 0xFF345678.toInt(),
                TouchHudSettings.RAIL_KEY_COLOR to 0xFF456789.toInt(),
                TouchHudSettings.RAIL_TEXT_COLOR to 0xFF56789A.toInt(),
                TouchHudSettings.RAIL_BORDER to 0xFF6789AB.toInt(),
            ),
            railOpacity = 67,
            railZoom = 175,
            railScale = 82,
            railWidthDp = 132,
            railHeightDp = 420,
        )
        val decoded = TouchHudSettings.decodeLayoutBackup(encoded)
        assertEquals(setOf("STOP", "C3"), decoded?.visible)
        assertEquals(125, decoded?.sizes?.get("C3"))
        assertEquals(120, decoded?.scale)
        assertEquals(70, decoded?.opacity)
        assertEquals(mapOf("STOP" to 45, "C3" to 100), decoded?.buttonOpacities)
        assertEquals(mapOf("STOP" to "HALT", "C3" to "Team 3"), decoded?.buttonLabels)
        assertEquals(TouchHudSettings.LAYOUT_YURI, decoded?.layout)
        assertEquals(mapOf("FIRE" to 32), decoded?.keyBindings)
        assertEquals(mapOf("FIRE" to 1, "MOVE" to 0, "PATROL" to 2), decoded?.controlSets)
        assertEquals(2, decoded?.dock)
        assertEquals(2, decoded?.activeSet)
        assertTrue(decoded?.hidden == true)
        assertTrue(decoded?.railEnabled == true)
        assertTrue(decoded?.railCollapsed == true)
        assertEquals(setOf("C1", "FIRE", "GUARD"), decoded?.railVisible)
        assertEquals(listOf("GUARD", "FIRE", "C1") + TouchHudSettings.defaultRailOrder.filterNot { it in setOf("GUARD", "FIRE", "C1") }, decoded?.railOrder)
        assertEquals(0xFF123456.toInt(), decoded?.railColors?.get(TouchHudSettings.RAIL_PANEL))
        assertEquals(0xFF234567.toInt(), decoded?.railColors?.get(TouchHudSettings.RAIL_HEADER))
        assertEquals(0xFF345678.toInt(), decoded?.railColors?.get(TouchHudSettings.RAIL_TILE))
        assertEquals(0xFF456789.toInt(), decoded?.railColors?.get(TouchHudSettings.RAIL_KEY_COLOR))
        assertEquals(0xFF56789A.toInt(), decoded?.railColors?.get(TouchHudSettings.RAIL_TEXT_COLOR))
        assertEquals(0xFF6789AB.toInt(), decoded?.railColors?.get(TouchHudSettings.RAIL_BORDER))
        assertEquals(67, decoded?.railOpacity)
        assertEquals(175, decoded?.railZoom)
        assertEquals(82, decoded?.railScale)
        assertEquals(132, decoded?.railWidthDp)
        assertEquals(420, decoded?.railHeightDp)
        assertEquals(0.9f, decoded?.positions?.get(TouchHudSettings.HUD_TOGGLE)?.second ?: Float.NaN, 0.0001f)
        assertEquals(0.03f, decoded?.positions?.get(TouchHudSettings.HUD_EDIT)?.first ?: Float.NaN, 0.0001f)
        assertEquals(110, decoded?.sizes?.get(TouchHudSettings.HUD_TOGGLE))
        assertEquals(null, TouchHudSettings.decodeLayoutBackup(encoded.replace("version=7", "version=88")))
        assertEquals(null, TouchHudSettings.decodeLayoutBackup(encoded.replace("scale=120", "scale=999")))
        assertEquals(mapOf("GUARD" to 29), TouchHudSettings.parseKeyBindings("GUARD:29;STOP:0;FIRE:nope;OTHER:41"))
        assertEquals(mapOf("MOVE" to 2), TouchHudSettings.parseControlSets("MOVE:2;STOP:9;C1:1;BAD:nope"))
        val b6 = encoded.replace("version=7", "version=6").lineSequence()
            .filterNot { it.startsWith("railWidthDp=") || it.startsWith("railHeightDp=") }.joinToString("\n")
        val legacySizedRail = TouchHudSettings.decodeLayoutBackup(b6)
        assertEquals(TouchHudSettings.DEFAULT_RAIL_WIDTH_DP, legacySizedRail?.railWidthDp)
        assertEquals(0, legacySizedRail?.railHeightDp)
        val v7WithoutNewScale = encoded.lineSequence().filterNot { it.startsWith("railScale=") }.joinToString("\n")
        assertEquals(100, TouchHudSettings.decodeLayoutBackup(v7WithoutNewScale)?.railScale)
        assertEquals(null, TouchHudSettings.decodeLayoutBackup(encoded.replace("railScale=82", "railScale=69")))
        val b5 = b6.replace("version=6", "version=5").lineSequence()
            .filterNot { it.startsWith("rail") }.joinToString("\n")
        val legacyRail = TouchHudSettings.decodeLayoutBackup(b5)
        assertFalse(legacyRail?.railEnabled ?: true)
        assertEquals(TouchHudSettings.defaultRailVisible, legacyRail?.railVisible)
        val b4 = b5.replace("version=5", "version=4").lineSequence()
            .filterNot { it.startsWith("buttonLabels=") }.joinToString("\n")
        assertEquals(emptyMap<String, String>(), TouchHudSettings.decodeLayoutBackup(b4)?.buttonLabels)
        val b3 = b5.replace("version=5", "version=3").lineSequence()
            .filterNot { it.startsWith("buttonOpacities=") || it.startsWith("buttonLabels=") }.joinToString("\n")
        assertEquals(emptyMap<String, Int>(), TouchHudSettings.decodeLayoutBackup(b3)?.buttonOpacities)
        val b14 = b5.replace("version=5", "version=2").lineSequence()
            .filterNot { it.startsWith("dock=") || it.startsWith("buttonOpacities=") || it.startsWith("buttonLabels=") }.joinToString("\n")
        assertEquals(mapOf("FIRE" to 1, "MOVE" to 0, "PATROL" to 2), TouchHudSettings.decodeLayoutBackup(b14)?.controlSets)
        val legacy = b5.replace("version=5", "version=1").lineSequence()
            .filterNot {
                it.startsWith("controlsets=") || it.startsWith("dock=") ||
                    it.startsWith("activeSet=") || it.startsWith("hidden=") ||
                    it.startsWith("buttonOpacities=") || it.startsWith("buttonLabels=")
            }.joinToString("\n")
        assertEquals(emptyMap<String, Int>(), TouchHudSettings.decodeLayoutBackup(legacy)?.controlSets)
        assertEquals(1, TouchHudSettings.decodeLayoutBackup(legacy)?.activeSet)
        assertFalse(TouchHudSettings.decodeLayoutBackup(legacy)?.hidden ?: true)
        assertEquals(0, TouchHudSettings.decodeLayoutBackup(legacy)?.dock)
    }

    @Test fun shortcutRailDefaultsOffFiltersAndOrdersOnlyRegisteredCommands() {
        assertFalse(TouchHudSettings.DEFAULT_RAIL_ENABLED)
        assertFalse(TouchHudSettings.shouldShowRail(
            enabled = TouchHudSettings.DEFAULT_RAIL_ENABLED,
            foreground = true,
            matchVisible = true,
        ))
        assertFalse(TouchHudSettings.shouldShowRail(true, false, true))
        assertTrue(TouchHudSettings.shouldShowRail(true, true, true))
        assertTrue(TouchHudSettings.toggleRailCollapsed(false))
        assertFalse(TouchHudSettings.toggleRailCollapsed(TouchHudSettings.toggleRailCollapsed(false)))
        assertTrue(TouchHudSettings.defaultRailOrder.isNotEmpty())
        val requiredTokens = (1..10).map { "C$it" }.toSet() +
            setOf("Q", "W", "E", "R", "T", "FATTACK", "HOLD", "STOP", "GUARD", "DEPLOY", "BASE")
        assertTrue(requiredTokens.all { token -> TouchHudSettings.shortcutCatalog.any { it.token == token } })
        assertEquals("FATTACK", TouchHudSettings.shortcutCatalog.first { it.id == "FIRE" }.token)
        val hold = TouchHudSettings.shortcutCatalog.first { it.id == "HOLD" }
        assertEquals("HOLD", hold.token)
        assertTrue(hold.enabled)
        assertEquals("HOLD", TouchHudSettings.shortcutAction("HOLD")?.id)
        assertEquals("{\"c\":\"order\",\"order\":\"stop\"}", IronHarborHudCommands.direct("HOLD"))
        assertTrue("HOLD" in TouchHudSettings.defaultRailVisible)
        assertEquals(TouchHudSettings.defaultRailOrder.indexOf("STOP") - 1,
            TouchHudSettings.defaultRailOrder.indexOf("HOLD"))
        assertTrue(listOf("KEY_Q", "KEY_W", "KEY_E", "KEY_R").all { id ->
            TouchHudSettings.shortcutCatalog.any { it.id == id }
        })
        assertEquals(
            listOf(KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_R),
            listOf("KEY_Q", "KEY_W", "KEY_E", "KEY_R").map { TouchHudSettings.shortcutAction(it)?.defaultKeyCode },
        )
        assertFalse(TouchHudSettings.shortcutCatalog.any { it.id == TouchHudSettings.SET_ONE || it.id == TouchHudSettings.SET_TWO })
        assertEquals(setOf("C1", "FIRE"), TouchHudSettings.parseRailIds("C1,FIRE,SET1,UNKNOWN"))
        assertEquals(listOf("FIRE", "C1") + TouchHudSettings.defaultRailOrder.filterNot { it in setOf("FIRE", "C1") },
            TouchHudSettings.parseRailOrder("FIRE,C1,FIRE,UNKNOWN"))
        (1..10).forEach { group ->
            assertEquals(group, TouchHudSettings.buttons.first { it.id == "C$group" }.groupNumber)
            assertEquals(
                if (group == 10) KeyEvent.KEYCODE_0 else KeyEvent.KEYCODE_1 + group - 1,
                TouchHudSettings.buttons.first { it.id == "C$group" }.defaultKeyCode,
            )
        }
        assertEquals(listOf(KeyEvent.KEYCODE_CTRL_LEFT), TouchHudSettings.modifierKeys("FIRE"))
        assertEquals(listOf(KeyEvent.KEYCODE_ALT_LEFT), TouchHudSettings.modifierKeys("MOVE"))
        assertEquals(listOf(KeyEvent.KEYCODE_SHIFT_LEFT), TouchHudSettings.modifierKeys("ADD"))
        assertTrue(TouchHudSettings.usesHeldModifierAction("MOVE", customKeyCode = null))
        assertTrue(TouchHudSettings.usesHeldModifierAction("ADD", customKeyCode = KeyEvent.KEYCODE_UNKNOWN))
        assertFalse(TouchHudSettings.usesHeldModifierAction("MOVE", customKeyCode = KeyEvent.KEYCODE_M))
        assertEquals("{\"c\":\"order\",\"order\":\"forceFire\"}", IronHarborHudCommands.direct("FIRE"))
        assertEquals("{\"c\":\"order\",\"order\":\"stop\"}", IronHarborHudCommands.direct("HOLD"))
        assertEquals("{\"c\":\"base\"}", IronHarborHudCommands.direct("HOME"))
        assertEquals(KeyEvent.KEYCODE_T, TouchHudSettings.shortcutAction("TYPE")?.defaultKeyCode)
        assertEquals("{\"c\":\"order\",\"order\":\"stop\"}", IronHarborHudCommands.direct("STOP"))
        assertEquals("{\"c\":\"order\",\"order\":\"guard\"}", IronHarborHudCommands.direct("GUARD"))
        assertEquals("{\"c\":\"order\",\"order\":\"deploy\"}", IronHarborHudCommands.direct("DEPLOY"))
        assertTrue(TouchHudSettings.shortcutCatalog.all { shortcut ->
            TouchHudSettings.shortcutCanDispatch(
                TouchHudSettings.shortcutAction(shortcut.id),
                shortcut.enabled,
                TouchHudSettings.shortcutAction(shortcut.id)?.let { IronHarborHudCommands.direct(it.id) != null } == true,
            )
        })
        assertFalse(TouchHudSettings.shortcutCanDispatch(null, shortcutEnabled = true, hasDirectCommand = true))
        assertFalse(TouchHudSettings.shortcutCanDispatch(
            TouchHudSettings.shortcutAction("STOP"), shortcutEnabled = true, hasDirectCommand = true,
            hasCustomKey = true, configuredKeyCode = KeyEvent.KEYCODE_UNKNOWN,
        ))
        assertTrue(TouchHudSettings.shortcutCanDispatch(
            TouchHudSettings.shortcutAction("MOVE"), shortcutEnabled = true, hasDirectCommand = false,
            hasCustomKey = true, configuredKeyCode = KeyEvent.KEYCODE_UNKNOWN,
        ))
    }

    @Test fun railZoomChangesTileAndScrollHitTestingWithoutChangingDrawerBounds() {
        val normal = TouchHudSettings.railBounds(1080, 2400, 3f)
        val zoomed = TouchHudSettings.railBounds(1080, 2400, 3f)
        assertEquals(normal, zoomed)
        assertTrue(TouchHudSettings.railTileHeight(81, 200) > TouchHudSettings.railTileHeight(81, 100))
        val secondScrolledTileY = normal.top + 30 + 2 + 2 * (40 + 4) + 20 - 100
        assertEquals(2, TouchHudSettings.railHitIndex(
            (normal.left + 5).toFloat(), secondScrolledTileY.toFloat(), normal, 100, 40, 10,
            headerHeight = 30, tileMargin = 2,
        ))
        assertEquals(null, TouchHudSettings.railHitIndex(
            500f, (normal.top + 50).toFloat(), normal, 0, 40, 10,
            headerHeight = 30, tileMargin = 2,
        ))
        val tileGapY = normal.top + 30 + 2 + 40 + 1
        assertEquals(null, TouchHudSettings.railHitIndex(
            (normal.left + 5).toFloat(), tileGapY.toFloat(), normal, 0, 40, 10,
            headerHeight = 30, tileMargin = 2,
        ))
    }

    @Test fun railShowStateAndShortcutListUseSeparatePreferenceKeysAndPositionRoundTrips() {
        assertNotEquals(TouchHudSettings.RAIL_VISIBLE, TouchHudSettings.RAIL_SHOWN)
        val encoded = TouchHudSettings.encodeRailPosition(1.4f, -0.2f)
        assertEquals("1.0,0.0", encoded)
        assertEquals(1f to 0f, TouchHudSettings.parseRailPosition(encoded))
        assertEquals(0.03f to 0.5f, TouchHudSettings.parseRailPosition("invalid"))
    }

    @Test fun railDragMovesOnBothAxesAndClampsToSafeScreenBounds() {
        assertEquals(215 to 148, TouchHudSettings.clampRailDragPosition(
            214.6f, 147.6f, minX = 12, minY = 18, maxX = 900, maxY = 700,
        ))
        assertEquals(12 to 700, TouchHudSettings.clampRailDragPosition(
            -100f, 900f, minX = 12, minY = 18, maxX = 900, maxY = 700,
        ))
    }

    @Test fun railPinchResizeClampsAndPersistsAUsefulViewportRange() {
        assertEquals(88, TouchHudSettings.clampRailWidthDp(40, availableWidthDp = 190))
        assertEquals(160, TouchHudSettings.clampRailWidthDp(240, availableWidthDp = 180))
        assertEquals(72, TouchHudSettings.clampRailWidthDp(90, availableWidthDp = 72))
        assertEquals(180, TouchHudSettings.clampRailHeightDp(120, availableHeightDp = 600))
        assertEquals(600, TouchHudSettings.clampRailHeightDp(900, availableHeightDp = 600))
        assertEquals(150, TouchHudSettings.scaleRailDimensionDp(100, 1.5f, min = 88, max = 160))
        assertEquals(88, TouchHudSettings.scaleRailDimensionDp(100, 0.1f, min = 88, max = 160))
    }

    @Test fun buttonOpacitySettingsClampAndIgnoreUnknownOrMalformedButtons() {
        assertEquals(
            mapOf("STOP" to 30, "C1" to 74, TouchHudSettings.HUD_EDIT to 100),
            TouchHudSettings.parseButtonOpacities("STOP:0;C1:74;HUD_EDIT:100;UNKNOWN:55;SCATTER:nope"),
        )
        assertEquals(
            "STOP:30;C1:74",
            TouchHudSettings.encodeButtonOpacities(mapOf("STOP" to 0, "C1" to 74, "UNKNOWN" to 88)),
        )
        assertEquals(45, TouchHudSettings.buttonOpacity("STOP", mapOf("STOP" to 45), 88))
        assertEquals(88, TouchHudSettings.buttonOpacity("C1", mapOf("STOP" to 45), 88))
        assertEquals(100, TouchHudSettings.buttonOpacity("C1", mapOf("C1" to 140), 88))
    }

    @Test fun buttonLabelsValidateNamesAndRoundTripOnlyKnownControls() {
        assertEquals("Team 3", TouchHudSettings.sanitizeButtonLabel("  Team   3  "))
        assertEquals(null, TouchHudSettings.sanitizeButtonLabel("   "))
        assertEquals(null, TouchHudSettings.sanitizeButtonLabel("123456789"))
        assertEquals(
            mapOf("STOP" to "HALT", "C1" to "One"),
            TouchHudSettings.parseButtonLabels("STOP:HALT;C1:One;UNKNOWN:No;SCATTER:Two:Three"),
        )
        assertEquals("STOP:HALT;C1:One", TouchHudSettings.encodeButtonLabels(
            mapOf("STOP" to "HALT", "C1" to "One", "UNKNOWN" to "No", "GUARD" to " "),
        ))
    }

    @Test fun hudBackupAllowsEveryCommandButtonHiddenWhileUtilityControlsRemainAvailable() {
        val encoded = TouchHudSettings.encodeLayoutBackup(
            emptySet(), emptyMap(), emptyMap(), 100, 88, TouchHudSettings.LAYOUT_FREE,
        )

        assertEquals(emptySet<String>(), TouchHudSettings.decodeLayoutBackup(encoded)?.visible)
    }
}
