package com.locospanish.ai.realtime
import com.google.gson.*
import com.locospanish.ai.model.*
object PreviousGeminiProtocol {
  fun turnGuidance(s: Settings, verdict: String): String = "PREV"
  fun startCommand(s: Settings, scenario: String, reconnect: Boolean): String = "PREV"
  fun prompt(s: Settings, scenario: String, memory: String): String = "PREV"
  fun setup(s: Settings, scenario: String, memory: String): JsonObject = JsonObject()
}
