package com.gamut.core.player

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal object SoundCheckClip {
    const val SAMPLE_RATE = 44_100
    private const val BPM = 100.0
    private const val BEATS = 16
    private const val PEAK = 0.5

    private val beatSec = 60.0 / BPM
    val durationMs: Long = (BEATS * beatSec * 1000).roundToInt().toLong()
    val frames: Int = (durationMs * SAMPLE_RATE / 1000L).toInt()

    private val roots = doubleArrayOf(note(45), note(41), note(48), note(43))
    private val chords =
        arrayOf(
            intArrayOf(57, 60, 64),
            intArrayOf(53, 57, 60),
            intArrayOf(60, 64, 67),
            intArrayOf(55, 59, 62),
        )

    fun wav(): ByteArray {
        val l = DoubleArray(frames)
        val r = DoubleArray(frames)
        val barFrames = (4 * beatSec * SAMPLE_RATE).roundToInt()
        val beatFrames = (beatSec * SAMPLE_RATE).roundToInt()

        for (bar in 0 until 4) {
            val start = bar * barFrames
            pad(l, r, start, barFrames, chords[bar])
            bass(l, r, start, barFrames, roots[bar], beatFrames)
            for (beat in 0 until 4) {
                val at = start + beat * beatFrames
                if (beat % 2 == 0) kick(l, r, at)
                hat(l, r, at + beatFrames / 2, seed = bar * 4 + beat + 1L)
                for (step in 0 until 2) {
                    val n = chords[bar][(beat * 2 + step) % 3] + 12
                    pluck(l, r, at + step * beatFrames / 2, note(n))
                }
            }
        }

        var peak = 1e-9
        for (i in 0 until frames) peak = max(peak, max(abs(l[i]), abs(r[i])))
        val scale = PEAK / peak

        val out = ByteBuffer.allocate(44 + frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        header(out, frames * 4)
        for (i in 0 until frames) {
            out.putShort(pcm(l[i] * scale))
            out.putShort(pcm(r[i] * scale))
        }
        return out.array()
    }

    private fun pad(l: DoubleArray, r: DoubleArray, start: Int, len: Int, chord: IntArray) {
        val fade = (0.25 * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= frames) break
            val env = minOf(1.0, i / fade.toDouble(), (len - i) / fade.toDouble()) * 0.10
            val t = i.toDouble() / SAMPLE_RATE
            var sl = 0.0
            var sr = 0.0
            for (n in chord) {
                val f = note(n)
                sl += saw(f * CENTS_DOWN, t)
                sr += saw(f * CENTS_UP, t)
            }
            l[idx] += sl * env
            r[idx] += sr * env
        }
    }

    private fun bass(l: DoubleArray, r: DoubleArray, start: Int, len: Int, f: Double, beatFrames: Int) {
        val fade = (0.02 * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= frames) break
            val t = i.toDouble() / SAMPLE_RATE
            val sinceKick = (i % (beatFrames * 2)).toDouble() / SAMPLE_RATE
            val duck = 1.0 - 0.7 * exp(-sinceKick / 0.12)
            val env = minOf(1.0, i / fade.toDouble(), (len - i) / fade.toDouble()) * 0.28 * duck
            val s = sin(2 * PI * f * t) + 0.25 * sin(4 * PI * f * t)
            l[idx] += s * env
            r[idx] += s * env
        }
    }

    private fun kick(l: DoubleArray, r: DoubleArray, at: Int) {
        val len = (0.35 * SAMPLE_RATE).toInt()
        var phase = 0.0
        for (i in 0 until len) {
            val idx = at + i
            if (idx >= frames) break
            val t = i.toDouble() / SAMPLE_RATE
            val f = 45.0 + 65.0 * exp(-t / 0.04)
            phase += 2 * PI * f / SAMPLE_RATE
            val s = sin(phase) * exp(-t / 0.12) * 0.55 * minOf(1.0, i / 40.0)
            l[idx] += s
            r[idx] += s
        }
    }

    private fun pluck(l: DoubleArray, r: DoubleArray, at: Int, f: Double) {
        val len = (0.28 * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = at + i
            if (idx >= frames) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t / 0.09) * minOf(1.0, i / 60.0) * 0.16 * (1.0 - i.toDouble() / len)
            val s = (sin(2 * PI * f * t) + 0.35 * sin(4 * PI * f * t) + 0.12 * sin(6 * PI * f * t)) * env
            l[idx] += s * 0.8
            r[idx] += s * 0.3
        }
    }

    private fun hat(l: DoubleArray, r: DoubleArray, at: Int, seed: Long) {
        val len = (0.06 * SAMPLE_RATE).toInt()
        var x = seed * 0x9E3779B97F4A7C15uL.toLong() or 1L
        var prev = 0.0
        for (i in 0 until len) {
            val idx = at + i
            if (idx >= frames) break
            x = x xor (x shl 13)
            x = x xor (x ushr 7)
            x = x xor (x shl 17)
            val white = (x ushr 11) * (2.0 / 9007199254740992.0) - 1.0
            val bright = white - prev
            prev = white
            val env = exp(-i.toDouble() / SAMPLE_RATE / 0.015) * 0.07 * (1.0 - i.toDouble() / len)
            l[idx] += bright * env * 0.35
            r[idx] += bright * env
        }
    }

    private fun saw(f: Double, t: Double): Double {
        var s = 0.0
        for (h in 1..6) s += sin(2 * PI * f * h * t) / h
        return s
    }

    private fun note(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun pcm(x: Double): Short = (x.coerceIn(-1.0, 1.0) * 32767.0).roundToInt().toShort()

    private fun header(b: ByteBuffer, dataBytes: Int) {
        b.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(2)
        b.putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 4).putShort(4).putShort(16)
        b.put("data".toByteArray()).putInt(dataBytes)
    }

    private val CENTS_DOWN = 2.0.pow(-5.0 / 1200)
    private val CENTS_UP = 2.0.pow(5.0 / 1200)
}
