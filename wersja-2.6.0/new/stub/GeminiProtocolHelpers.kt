@file:JvmName("GeminiProtocolKt")
package com.locospanish.ai.realtime
import com.google.gson.*
import com.locospanish.ai.model.*
fun JsonObject.str(key: String): String = get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
fun JsonObject.flag(key: String): Boolean = get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false

class GeminiTranscript { private var n = 0
  fun apply(state: VoiceState, content: JsonObject): VoiceState { var r = state
    for ((k, role) in listOf("inputTranscription" to "user", "outputTranscription" to "assistant")) { val t = content.getAsJsonObject(k)?.str("text").orEmpty(); if (t.isNotEmpty()) r = r.copy(transcript = r.transcript + Transcript("$role${n++}", role, t)) }
    return r } }
