package com.locospanish.ai.tutor

object LessonTurnPolicy {
    fun singleWord(text: String) = Regex("^(?:(?:el|la|los|las|un|una|unos|unas) )?[\\p{L}]+$", RegexOption.IGNORE_CASE).matches(text.trim())
    fun question(word: LessonWord?) = word?.let { "Jak powiesz po hiszpańsku „${it.pl.trim().take(100)}”?" }.orEmpty()
}
