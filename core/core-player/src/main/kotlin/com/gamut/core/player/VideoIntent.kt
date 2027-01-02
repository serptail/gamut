package com.gamut.core.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object VideoIntent {
    private val _isrcs = MutableStateFlow<Set<String>>(emptySet())
    val isrcs: StateFlow<Set<String>> = _isrcs.asStateFlow()

    fun watch(isrcs: Collection<String>) {
        _isrcs.value = isrcs.toSet()
    }

    fun clear() {
        _isrcs.value = emptySet()
    }
}
