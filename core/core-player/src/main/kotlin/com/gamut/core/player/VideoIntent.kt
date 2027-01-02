package com.gamut.core.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object VideoIntent {
    private val _audioOnly = MutableStateFlow<Set<String>>(emptySet())
    val audioOnly: StateFlow<Set<String>> = _audioOnly.asStateFlow()

    fun setPicture(
        isrc: String,
        on: Boolean,
    ) = _audioOnly.update { if (on) it - isrc else it + isrc }
}
