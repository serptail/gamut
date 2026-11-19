package com.gamut.core.player.audio

interface FloatAudioProcessor {
    fun configure(sampleRate: Int, channelCount: Int = AudioBlock.DEFAULT_CHANNELS)

    fun process(block: AudioBlock)

    fun flush()

    fun reset()
}
