package com.locospanish.ai.tutor

import com.google.gson.JsonObject

/** Ostatnie słowo przy ocenie ma aplikacja: sprawdza werdykt modelu z tym, co naprawdę zapisano z mowy ucznia. */
object Grading {
    data class Result(val verdict: String, val tried: Boolean, val correction: String = "", val late: Boolean = false)
    private val stuck = Regex("^(nie (wiem|umiem|rozumiem|pamietam|slysze)|no (se|entiendo|lo se)|pomoz|powtorz|wolniej|podpowiedz)\\b")
    fun stuck(text: String) = stuck.containsMatchIn(TopicLessons.fold(text).trim())

    fun lesson(said: String, args: JsonObject, modelTried: Boolean, step: TopicLessons.Step?, previous: TopicLessons.Step?, words: List<LessonWord> = emptyList()): Result {
        if (stuck(said) || AssessmentPolicy.isLearningQuestion(said)) return Result("CORRECT", false)
        if (step != null && answers(step, said)) return Result("CORRECT", true)
        val checked = AssessmentPolicy.evaluate(said, args)
        if (checked.verdict != "CORRECT" && previous != null && answers(previous, said)) return Result("CORRECT", false, late = true)
        // Słówko z tej lekcji, powiedziane bez błędu, jest zrozumiałą odpowiedzią, nawet gdy pytanie było o coś innego.
        if (checked.verdict == "ERROR" && words.any { WordAttemptPolicy.directAnswer(it, said) } && AssessmentPolicy.evaluate(said, JsonObject().apply { addProperty("verdict", "CORRECT") }).verdict == "CORRECT") return Result("CORRECT", true)
        return Result(checked.verdict, modelTried, checked.correction)
    }
    fun review(said: String, args: JsonObject, word: LessonWord): Result {
        if (stuck(said)) return Result("UNCERTAIN", true, word.es)
        if (AssessmentPolicy.isLearningQuestion(said) || WordAttemptPolicy.needsHelp(said)) return Result("CORRECT", false)
        val checked = WordAttemptPolicy.evaluate(word, said, AssessmentPolicy.evaluate(said, args))
        if (WordAttemptPolicy.canAdvance(word, said, checked) || TopicLessons.matches(said, word) && checked.verdict != "ERROR") return Result("CORRECT", true)
        return Result(if (checked.verdict == "CORRECT") "ERROR" else checked.verdict, true, word.es)
    }
    private fun answers(step: TopicLessons.Step, said: String): Boolean =
        WordAttemptPolicy.directAnswer(step.word, said) || AssessmentPolicy.speech(said) == AssessmentPolicy.speech(step.answer)
}
