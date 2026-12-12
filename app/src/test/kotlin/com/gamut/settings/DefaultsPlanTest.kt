package com.gamut.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultsPlanTest {
    private class MapStore(
        initial: Map<String, Any> = emptyMap(),
    ) : DefaultsStore {
        val data = initial.toMutableMap()
        var writes = 0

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
            writes++
        }
    }

    private val entry = ExistingUserValue(since = 1, file = "f", key = "k", value = false)

    @Test
    fun `an existing install that never set the key is pinned to the old value`() {
        val store = MapStore()
        val next = DefaultsPlan.run(existingInstall = true, appliedVersion = 0, currentVersion = 1, entries = listOf(entry), store = store)
        assertEquals(false, store.data["f/k"])
        assertEquals(1, next)
    }

    @Test
    fun `an existing install that chose its own value keeps it`() {
        val store = MapStore(mapOf("f/k" to true))
        DefaultsPlan.run(existingInstall = true, appliedVersion = 0, currentVersion = 1, entries = listOf(entry), store = store)
        assertEquals(true, store.data["f/k"])
        assertEquals(0, store.writes)
    }

    @Test
    fun `a fresh install gets nothing written but is marked up to date`() {
        val store = MapStore()
        val next = DefaultsPlan.run(existingInstall = false, appliedVersion = 0, currentVersion = 1, entries = listOf(entry), store = store)
        assertFalse(store.contains("f", "k"))
        assertEquals(1, next)
    }

    @Test
    fun `nothing runs twice`() {
        val store = MapStore()
        val next = DefaultsPlan.run(existingInstall = true, appliedVersion = 1, currentVersion = 1, entries = listOf(entry), store = store)
        assertEquals(0, store.writes)
        assertEquals(1, next)
    }

    @Test
    fun `only entries newer than the applied version are written`() {
        val old = ExistingUserValue(since = 1, file = "f", key = "old", value = 1)
        val new = ExistingUserValue(since = 2, file = "f", key = "new", value = 2)
        val store = MapStore()
        val next = DefaultsPlan.run(existingInstall = true, appliedVersion = 1, currentVersion = 2, entries = listOf(old, new), store = store)
        assertNull(store.data["f/old"])
        assertEquals(2, store.data["f/new"])
        assertEquals(2, next)
    }

    @Test
    fun `skipping a version still applies every missed entry`() {
        val a = ExistingUserValue(since = 1, file = "f", key = "a", value = "x")
        val b = ExistingUserValue(since = 2, file = "f", key = "b", value = "y")
        val store = MapStore()
        DefaultsPlan.run(existingInstall = true, appliedVersion = 0, currentVersion = 2, entries = listOf(a, b), store = store)
        assertEquals("x", store.data["f/a"])
        assertEquals("y", store.data["f/b"])
    }

    @Test
    fun `an empty list changes nothing for anyone`() {
        val store = MapStore(mapOf("f/k" to 5))
        DefaultsPlan.run(existingInstall = true, appliedVersion = 0, currentVersion = 1, entries = emptyList(), store = store)
        assertEquals(mapOf<String, Any>("f/k" to 5), store.data)
    }
}
