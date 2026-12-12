package com.gamut.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDefaultsTest {
    private class MapStore(
        initial: Map<String, Any> = emptyMap(),
    ) : DefaultsStore {
        val data = initial.toMutableMap()

        override fun contains(
            file: String,
            key: String,
        ) = "$file/$key" in data

        override fun put(
            file: String,
            key: String,
            value: Any,
        ) {
            data["$file/$key"] = value
        }
    }

    private fun run(
        store: MapStore,
        existing: Boolean,
    ) = DefaultsPlan.run(
        existingInstall = existing,
        appliedVersion = 0,
        currentVersion = SettingsDefaults.VERSION,
        entries = SettingsDefaults.existingUsers,
        store = store,
    )

    @Test
    fun `an update from 1_0_0 that never touched these keeps what 1_0_0 gave it`() {
        val store = MapStore()
        run(store, existing = true)
        assertEquals("AUTO", store.data["playback_settings/quality"])
        assertEquals(0, store.data["playback_settings/crossfade_ms"])
        assertEquals(0, store.data["playback_settings/fade_ms"])
        assertEquals("BEST", store.data["storage_settings/downloadQuality"])
    }

    @Test
    fun `a value the person chose is never replaced`() {
        val chosen =
            mapOf<String, Any>(
                "playback_settings/quality" to "LOW",
                "playback_settings/crossfade_ms" to 5_000,
                "playback_settings/fade_ms" to 600,
                "storage_settings/downloadQuality" to "STANDARD",
            )
        val store = MapStore(chosen)
        run(store, existing = true)
        assertEquals(chosen, store.data)
    }

    @Test
    fun `a fresh install gets nothing written`() {
        val store = MapStore()
        run(store, existing = false)
        assertTrue(store.data.isEmpty())
    }

    @Test
    fun `every entry is valid`() {
        val entries = SettingsDefaults.existingUsers
        assertTrue(entries.all { it.since in 1..SettingsDefaults.VERSION })
        assertTrue(entries.all { it.value is Boolean || it.value is Int || it.value is Long || it.value is Float || it.value is String })
        assertEquals(entries.size, entries.map { it.file to it.key }.toSet().size)
        assertFalse(entries.any { it.file.isBlank() || it.key.isBlank() })
    }
}
