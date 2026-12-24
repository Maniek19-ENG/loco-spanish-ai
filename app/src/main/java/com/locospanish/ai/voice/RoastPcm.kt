package com.locospanish.ai.voice

/** Zamienia próbki syntezatora na mono 24 kHz, w którym gra rozmowa. */
object RoastPcm {
    fun mono24k(bytes: ByteArray, rate: Int, channels: Int): ByteArray {
        require(rate in 8000..96000 && channels in 1..2 && bytes.size % (channels * 2) == 0)
        val frames = bytes.size / (channels * 2)
        if(frames == 0) return byteArrayOf()
        val output = ByteArray((frames.toLong() * 24000 / rate).toInt() * 2)
        fun sample(frame: Int): Int = (0 until channels).sumOf { channel ->
            val offset = (frame.coerceIn(0, frames - 1) * channels + channel) * 2
            ((bytes[offset].toInt() and 255) or (bytes[offset + 1].toInt() shl 8)).toShort().toInt()
        } / channels
        for(i in 0 until output.size / 2) {
            val position = i.toDouble() * rate / 24000
            val frame = position.toInt()
            val part = position - frame
            val value = (sample(frame) * (1 - part) + sample(frame + 1) * part).toInt().coerceIn(-32768, 32767)
            output[i * 2] = value.toByte(); output[i * 2 + 1] = (value shr 8).toByte()
        }
        return output
    }
}
