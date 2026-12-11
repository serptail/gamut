package com.gamut.changelog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogPolicyTest {
    private fun release(id: String) = ChangelogRelease(id, "What\u2019s new", "", emptyList())

    private val newest = release("c")
    private val middle = release("b")
    private val oldest = release("a")
    private val all = listOf(newest, middle, oldest)

    @Test
    fun `a fresh install shows nothing and records the newest release`() {
        val d = ChangelogPolicy.decide(all, seenId = null, existingInstall = false)
        assertTrue(d.toShow.isEmpty())
        assertEquals("c", d.recordSilently)
    }

    @Test
    fun `updating from a build that had no changelog shows every release`() {
        val d = ChangelogPolicy.decide(all, seenId = null, existingInstall = true)
        assertEquals(all, d.toShow)
        assertNull(d.recordSilently)
    }

    @Test
    fun `an install that has already seen the newest release shows nothing`() {
        val d = ChangelogPolicy.decide(all, seenId = "c", existingInstall = true)
        assertTrue(d.toShow.isEmpty())
        assertNull(d.recordSilently)
    }

    @Test
    fun `someone one release behind sees only the newer one`() {
        val d = ChangelogPolicy.decide(all, seenId = "b", existingInstall = true)
        assertEquals(listOf(newest), d.toShow)
    }

    @Test
    fun `someone who skipped a release sees both, newest first`() {
        val d = ChangelogPolicy.decide(all, seenId = "a", existingInstall = true)
        assertEquals(listOf(newest, middle), d.toShow)
    }

    @Test
    fun `an unknown recorded id shows only the newest release`() {
        val d = ChangelogPolicy.decide(all, seenId = "gone", existingInstall = true)
        assertEquals(listOf(newest), d.toShow)
    }

    @Test
    fun `a recorded id wins over the install check`() {
        val d = ChangelogPolicy.decide(all, seenId = "c", existingInstall = false)
        assertTrue(d.toShow.isEmpty())
        assertNull(d.recordSilently)
    }

    @Test
    fun `no releases means nothing to do`() {
        val d = ChangelogPolicy.decide(emptyList(), seenId = null, existingInstall = true)
        assertTrue(d.toShow.isEmpty())
        assertNull(d.recordSilently)
    }

    @Test
    fun `the bundled changelog has unique ids and no empty sections`() {
        val ids = Changelog.releases.map { it.id }
        assertEquals(ids.distinct(), ids)
        Changelog.releases.forEach { r ->
            assertTrue(r.sections.isNotEmpty())
            r.sections.forEach { s ->
                assertTrue("${s.title} has no items", s.items.isNotEmpty())
                s.items.forEach { assertTrue(it.title.isNotBlank()) }
            }
        }
    }
}
