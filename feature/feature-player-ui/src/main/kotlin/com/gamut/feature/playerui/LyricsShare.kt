package com.gamut.feature.playerui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gamut.core.designsystem.ShareLyric

internal object LyricsShare {
    class Request(
        val lines: List<ShareLyric>,
        val index: Int,
    )

    var request by mutableStateOf<Request?>(null)
        private set

    fun open(
        lines: List<FlowLine>,
        index: Int,
    ) {
        val pressed = lines.getOrNull(index)?.takeUnless { it.isGap } ?: return
        val sung = lines.filterNot { it.isGap }
        request =
            Request(
                lines = sung.map { ShareLyric(it.text, it.original?.text) },
                index = sung.indexOfFirst { it === pressed },
            )
    }

    fun close() {
        request = null
    }
}
