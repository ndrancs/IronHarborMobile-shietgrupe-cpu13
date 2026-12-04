package org.vera20k

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherMusicSettingsTest {
    @Test
    fun modeFallbackAndSelectionAreStable() {
        assertEquals(LauncherMusicMode.ORIGINAL, LauncherMusicMode.fromStored(null))
        assertEquals(LauncherMusicMode.ORIGINAL, LauncherMusicMode.fromStored("unknown"))
        assertEquals(LauncherMusicMode.PACK, LauncherMusicMode.fromStored("pack"))
    }

    @Test
    fun sharedMusicConfigReadsOnlyMusicSectionAndRoundTripsSelection() {
        val parsed = LauncherMusicSettingsFile.parse("[Other]\nMode=Imported\n[Music]\nenable=yes\nMode=Pack\nSelectedPack=Mental Omega\n")
        assertEquals(LauncherMusicMode.PACK, parsed.mode)
        assertEquals("Mental Omega", parsed.selectedPack)
        assertEquals(parsed, LauncherMusicSettingsFile.parse(LauncherMusicSettingsFile.serialize(parsed.mode, parsed.selectedPack)))
        assertEquals(LauncherMusicMode.ORIGINAL, LauncherMusicSettingsFile.parse("[Music]\nenable=no\nMode=old-value\n").mode)
        assertEquals(LauncherMusicMode.COMBINED, LauncherMusicSettingsFile.parse("[Music]\nenable=yes\n").mode)
        assertEquals(LauncherMusicMode.IMPORTED, LauncherMusicSettingsFile.parse("[Music]\nenable=yes\nExclusiveMode=yes\n").mode)
        assertEquals(LauncherMusicMode.IMPORTED, LauncherMusicSettingsFile.parse("\uFEFF[Legacy]\nenable=yes\nExclusiveMode=yes\n").mode)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            LauncherMusicSettingsFile.serialize(LauncherMusicMode.PACK, "../bad;Mode=Original")
        }
    }

    @Test
    fun updatingMusicSelectionPreservesOtherSectionsAndUnknownMusicKeys() {
        val existing = "[General]\nKeep=this\n[Music]\nenable=no\nCustomFlag=keep\nMode=Old\n[Other]\nValue=also-keep\n"
        val updated = LauncherMusicSettingsFile.update(existing, LauncherMusicMode.PACK, "MO")
        assertTrue(updated.contains("[General]\nKeep=this"))
        assertTrue(updated.contains("CustomFlag=keep"))
        assertTrue(updated.contains("[Other]\nValue=also-keep"))
        assertEquals(LauncherMusicSelection(LauncherMusicMode.PACK, "MO"), LauncherMusicSettingsFile.parse(updated))
        assertEquals(1, Regex("(?im)^\\[Music]$").findAll(updated).count())
    }

    @Test
    fun supportedAudioAndPackCatalogIgnoreUnrelatedFiles() {
        assertTrue(LauncherMusicLibraryRules.isSupportedAudioName("Theme.FLAC"))
        assertTrue(LauncherMusicLibraryRules.isSupportedAudioName("track.aud"))
        assertFalse(LauncherMusicLibraryRules.isSupportedAudioName("notes.txt"))
        val files = listOf(
            SharedMusicFile("Packs/MO/Theme.opus", "Theme.opus", 10, null, null),
            SharedMusicFile("Packs/MO/Bonus/Theme.ogg", "Theme.ogg", 20, null, null),
            SharedMusicFile("Packs/Vanilla/Theme.wav", "Theme.wav", 30, null, null),
            SharedMusicFile("Theme.mp3", "Theme.mp3", 40, null, null),
        )
        assertEquals(listOf("MO", "Vanilla"), LauncherMusicLibraryRules.packNames(files))
        assertTrue(LauncherMusicLibraryRules.belongsToPack("Packs/MO/Theme.opus", "mo"))
        assertFalse(LauncherMusicLibraryRules.belongsToPack("Packs/Vanilla/Theme.wav", "MO"))
        assertFalse(LauncherMusicLibraryRules.belongsToPack("Theme.mp3", "MO"))
    }

    @Test
    fun byteIdenticalTracksAreDeduplicatedAndNameCollisionsDoNotOverwrite() {
        val hashes = mutableSetOf("abc123")
        assertFalse(LauncherMusicLibraryRules.recordDigest("ABC123", hashes))
        assertTrue(LauncherMusicLibraryRules.recordDigest("different", hashes))
        assertEquals("Theme (2).opus", LauncherMusicLibraryRules.uniqueFilename("Theme.opus", setOf("theme.opus")))
        assertEquals("Theme (3).ogg", LauncherMusicLibraryRules.uniquePackFilename(
            "Theme.ogg", "", "MO", setOf("packs/mo/theme.ogg", "packs/mo/theme (2).ogg"),
        ))
        assertEquals(listOf("Packs", "MO", "track.ogg"), LauncherMusicLibraryRules.destinationSegments("musics/Packs/MO/track.ogg"))
        assertEquals(null, LauncherMusicLibraryRules.destinationSegments("musics/../outside.ogg"))
    }
}
