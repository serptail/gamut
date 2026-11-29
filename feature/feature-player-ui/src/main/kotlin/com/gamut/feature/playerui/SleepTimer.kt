package com.gamut.feature.playerui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gamut.core.designsystem.GamutSheet
import com.gamut.core.designsystem.SheetBadge
import com.gamut.core.designsystem.SheetChip
import com.gamut.core.designsystem.SheetHeader
import com.gamut.core.designsystem.SheetPill
import com.gamut.core.designsystem.TablerIcons
import com.gamut.core.designsystem.sheetContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object SleepTimer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private val _endsAt = MutableStateFlow<Long?>(null)
    val endsAt: StateFlow<Long?> = _endsAt.asStateFlow()

    fun start(
        minutes: Int,
        onFire: () -> Unit,
    ) {
        cancel()
        val end = SystemClock.elapsedRealtime() + minutes * 60_000L
        _endsAt.value = end
        job =
            scope.launch {
                delay((end - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                onFire()
                _endsAt.value = null
            }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _endsAt.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepTimerSheet(
    onPick: (minutes: Int) -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit,
) {
    val endsAt by SleepTimer.endsAt.collectAsState()
    val left = endsAt?.let { ((it - SystemClock.elapsedRealtime()) / 60_000L + 1).coerceAtLeast(1) }
    GamutSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.sheetContent(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeader(
                title = "Sleep timer",
                subtitle = left?.let { "Playback pauses in about $it min" } ?: "Pause playback after a while",
                card = left != null,
                leading = if (left != null) ({ SheetBadge(TablerIcons.Timer, size = 48.dp) }) else null,
            )
            SleepLengths.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { m ->
                        SheetChip(
                            label = "$m",
                            caption = "min",
                            selected = false,
                            onClick = { onPick(m) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (endsAt != null) {
                SheetPill(TablerIcons.Close, "Turn off timer", onTurnOff, Modifier.fillMaxWidth())
            }
        }
    }
}

private val SleepLengths = listOf(5, 10, 15, 30, 45, 60)
