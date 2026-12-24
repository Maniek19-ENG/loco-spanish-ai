package com.locospanish.ai.voice
import android.content.Context
import com.locospanish.ai.model.*
import kotlinx.coroutines.CoroutineScope
interface LiveAudio {
  val routeLabel: String get() = "audio telefonu"
  fun start(onInput: (ByteArray) -> Unit, onError: () -> Unit, onPlaying: (Boolean) -> Unit)
  fun enqueue(bytes: ByteArray): Boolean
  fun interrupt(); fun mute(value: Boolean); fun close()
}
class PcmAudio(context: Context, scope: CoroutineScope, preference: AudioRoutePreference) : LiveAudio {
  override fun start(onInput: (ByteArray) -> Unit, onError: () -> Unit, onPlaying: (Boolean) -> Unit) {}
  override fun enqueue(bytes: ByteArray) = true
  override fun interrupt() {}; override fun mute(value: Boolean) {}; override fun close() {}
}
object RoastPcm { fun mono24k(bytes: ByteArray, rate: Int, channels: Int): ByteArray = bytes }
