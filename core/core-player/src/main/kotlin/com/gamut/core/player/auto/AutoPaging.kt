package com.gamut.core.player.auto

object AutoPaging {
    const val MAX_PAGE_SIZE = 100

    fun <T> page(
        items: List<T>,
        page: Int,
        pageSize: Int,
    ): List<T> {
        if (page < 0 || pageSize <= 0 || items.isEmpty()) return emptyList()
        val size = pageSize.coerceAtMost(MAX_PAGE_SIZE)
        val from = page.toLong() * size
        if (from >= items.size) return emptyList()
        val to = minOf(from + size, items.size.toLong())
        return items.subList(from.toInt(), to.toInt()).toList()
    }
}
