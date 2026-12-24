package com.locospanish.ai.voice

import kotlin.math.sqrt

/**
 * Gdy LOCO mówi przez głośnik, mikrofon słyszy go także. Bramka wysyła wtedy ciszę, żeby Gemini nie brało
 * własnego głosu za ucznia, ale przepuszcza ucznia, gdy mówi wyraźnie głośniej niż echo przez 0,3 s.
 */
class EchoGate(private val onBarge: () -> Unit = {}) {
    private var residual = 0.0
    private var seen = 0
    private var open = false
    private val held = ArrayList<ByteArray>()

    fun filter(chunk: ByteArray, playing: Boolean, headset: Boolean): List<ByteArray> {
        if (!playing) { reset(); return listOf(chunk) }
        if (open) return listOf(chunk)
        val level = rms(chunk)
        seen++
        val loud = level > maxOf(if (headset) 700.0 else 1800.0, residual * 3.0)
        if (seen > WARMUP && loud) {
            held.add(chunk)
            if (held.size >= NEEDED) {
                open = true; onBarge()
                return held.toList().also { held.clear() }
            }
            return emptyList()
        }
        val late = held.map { ByteArray(it.size) }
        held.clear()
        residual = if (residual == 0.0) level else residual * .8 + level * .2
        return late + ByteArray(chunk.size)
    }
    private fun reset() { residual = 0.0; seen = 0; open = false; held.clear() }

    companion object {
        const val WARMUP = 4
        const val NEEDED = 3
        fun rms(chunk: ByteArray): Double {
            val n = chunk.size / 2
            if (n == 0) return 0.0
            var sum = 0.0
            for (i in 0 until n) { val v = ((chunk[2 * i].toInt() and 0xff) or (chunk[2 * i + 1].toInt() shl 8)).toDouble(); sum += v * v }
            return sqrt(sum / n)
        }
    }
}
