package com.gamut.core.player.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoPagingTest {
    private val items = (1..250).toList()

    @Test
    fun pagesAreContiguousAndComplete() {
        val all = (0..2).flatMap { AutoPaging.page(items, it, 100) }
        assertEquals(items, all)
    }

    @Test
    fun unpagedRequestsAreCappedInsteadOfDumpingEverything() {
        assertEquals(AutoPaging.MAX_PAGE_SIZE, AutoPaging.page(items, 0, Int.MAX_VALUE).size)
    }

    @Test
    fun badArgumentsGiveNothingInsteadOfThrowing() {
        assertTrue(AutoPaging.page(items, -1, 10).isEmpty())
        assertTrue(AutoPaging.page(items, 0, 0).isEmpty())
        assertTrue(AutoPaging.page(items, 0, -5).isEmpty())
        assertTrue(AutoPaging.page(items, 99, 10).isEmpty())
        assertTrue(AutoPaging.page(emptyList<Int>(), 0, 10).isEmpty())
    }

    @Test
    fun hugePageNumbersDoNotOverflow() {
        assertTrue(AutoPaging.page(items, Int.MAX_VALUE, Int.MAX_VALUE).isEmpty())
    }
}
