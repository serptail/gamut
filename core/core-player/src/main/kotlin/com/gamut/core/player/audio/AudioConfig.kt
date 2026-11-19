package com.gamut.core.player.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BitPerfectMode(
    val label: String,
    val hint: String,
) {
    OFF("Off", "Normal output through Android's mixer"),
    USB_DIRECT("Direct USB", "Gamut's own USB Audio Class driver. Any Android version, DAC hardware volume"),
    DAP_EXCLUSIVE("Built-in DAC", "AAudio exclusive stream to a built-in DAC, for audio players"),
    USB_ANDROID("USB (Android)", "Android 14's bit-perfect mixer for a USB DAC"),
}

enum class OutputPcmMode(
    val label: String,
) {
    PCM_16("16-bit PCM"),
    FLOAT_32("32-bit float"),
}

object AudioConfig {
    private val _bitPerfectMode = MutableStateFlow(BitPerfectMode.OFF)
    val bitPerfectMode: StateFlow<BitPerfectMode> = _bitPerfectMode.asStateFlow()

    private val _convertForLimitedDac = MutableStateFlow(false)

    val convertForLimitedDac: StateFlow<Boolean> = _convertForLimitedDac.asStateFlow()

    private val _usbAllowFixedVolume = MutableStateFlow(false)

    val usbAllowFixedVolume: StateFlow<Boolean> = _usbAllowFixedVolume.asStateFlow()

    private val _dolbyAtmos = MutableStateFlow(true)

    val dolbyAtmos: StateFlow<Boolean> = _dolbyAtmos.asStateFlow()

    private val _outputPcmMode = MutableStateFlow(OutputPcmMode.FLOAT_32)
    val outputPcmMode: StateFlow<OutputPcmMode> = _outputPcmMode.asStateFlow()

    internal fun publish(
        bitPerfectMode: BitPerfectMode,
        convertForLimitedDac: Boolean,
        usbAllowFixedVolume: Boolean,
        dolbyAtmos: Boolean,
        outputPcmMode: OutputPcmMode,
    ) {
        _bitPerfectMode.value = bitPerfectMode
        _convertForLimitedDac.value = convertForLimitedDac
        _usbAllowFixedVolume.value = usbAllowFixedVolume
        _dolbyAtmos.value = dolbyAtmos
        _outputPcmMode.value = outputPcmMode
    }
}
