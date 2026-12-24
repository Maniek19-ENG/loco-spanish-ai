package com.locospanish.ai.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

interface PatternVoice {
    /** Czy telefon ma hiszpański głos. */
    suspend fun ready(): Boolean
    suspend fun say(text: String, rate: Float): ByteArray?
    fun close()
}

/** Zdania-wzory czyta hiszpański głos telefonu, a nie polskojęzyczny głos rozmowy. */
class SpanishSpeech(private val context: Context) : PatternVoice {
    private class Item(val file: File) { val bytes = ByteArrayOutputStream(); var rate = 24000; var channels = 1; var format = 2; val done = CompletableDeferred<ByteArray?>() }
    private val items = ConcurrentHashMap<String, Item>()
    private val started = CompletableDeferred<Boolean>()
    private val engine = TextToSpeech(context.applicationContext) { started.complete(it == TextToSpeech.SUCCESS) }
    private var chosen: Boolean? = null

    init {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onBeginSynthesis(id: String?, rate: Int, format: Int, channels: Int) { items[id ?: return]?.let { it.rate = rate; it.format = format; it.channels = channels } }
            override fun onAudioAvailable(id: String?, audio: ByteArray?) { items[id ?: return]?.let { if (audio != null && it.bytes.size() + audio.size < 1_500_000) it.bytes.write(audio) } }
            override fun onDone(id: String?) { items[id ?: return]?.let { i ->
                i.done.complete(runCatching { check(i.format == 2 && i.bytes.size() > 0); RoastPcm.mono24k(i.bytes.toByteArray(), i.rate, i.channels) }.getOrNull())
            } }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { items[id ?: return]?.done?.complete(null) }
        })
    }

    override suspend fun ready(): Boolean {
        chosen?.let { return it }
        if (withTimeoutOrNull(4000) { started.await() } != true) return false
        val ok = withContext(Dispatchers.IO) { runCatching { pick() }.getOrDefault(false) }
        chosen = ok
        return ok
    }
    private fun pick(): Boolean {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty().filter {
            it.locale.language == "es" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }
        val best = voices.maxWithOrNull(compareBy<Voice>({ it.locale.country == "ES" }, { !it.isNetworkConnectionRequired }, { it.quality }))
        if (best != null) return engine.setVoice(best) == TextToSpeech.SUCCESS
        return engine.setLanguage(java.util.Locale.forLanguageTag("es-ES")) >= TextToSpeech.LANG_AVAILABLE
    }
    override suspend fun say(text: String, rate: Float): ByteArray? {
        if (!ready()) return null
        val id = UUID.randomUUID().toString()
        val item = Item(withContext(Dispatchers.IO) { File.createTempFile("loco-wzor-", ".wav", context.cacheDir) })
        items[id] = item
        return try {
            engine.setSpeechRate(rate.coerceIn(.6f, 1.1f))
            if (engine.synthesizeToFile(text.take(200), Bundle(), item.file, id) != TextToSpeech.SUCCESS) null
            else withTimeoutOrNull(5000) { item.done.await() }
        } finally { items.remove(id); item.file.delete() }
    }
    override fun close() { runCatching { engine.stop(); engine.shutdown() }; items.values.forEach { it.done.complete(null) } }
}
