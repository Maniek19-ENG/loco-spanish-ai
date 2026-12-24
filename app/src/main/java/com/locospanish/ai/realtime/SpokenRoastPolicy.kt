package com.locospanish.ai.realtime

import com.locospanish.ai.model.*
import com.locospanish.ai.personality.*
import com.locospanish.ai.tutor.TopicLessons

/**
 * Podpowiada Gemini mechanizm żartu i ton. Aplikacja nie dorzuca już własnych wypowiedzi po turze:
 * wchodziły uczniowi w słowo dokładnie wtedy, gdy zaczynał odpowiadać.
 */
object SpokenRoastPolicy {
    private val stop = Regex("(przestan|skoncz|dosc|bez|nie chce)( \\S+){0,3} (obraz|wyzw|wyzyw|roast|docin|dogryz|szyder|przeklen|przeklin|wulgar)|nie (obrazaj|wyzywaj|przeklinaj|dogryzaj)|badz (milszy|mily)|mow lagodniej")
    private val resume = Regex("(wracaj|wroc|dawaj|mozesz|wlacz)( \\S+){0,3} (roast|docin|dogryz|szyder|wyzyw|przeklin)")
    private val scenes = Docinki.scenes.mapValues { Worek(it.value) }
    private val errors = Worek(Docinki.errors)
    private val correct = Worek(Docinki.correct)
    private val errorMoves = Worek(Docinki.errorMoves)
    private val correctMoves = Worek(Docinki.correctMoves)
    @Volatile var muted = false
        private set

    fun enabled(s: Settings): Boolean = !s.previousVersionMode && s.personality.roastMode && s.personality.roast > 0
    fun gentle(text: String): Boolean = stop.containsMatchIn(TopicLessons.fold(text))
    fun newSession() { muted = false }
    fun move(verdict: String): String = when (verdict) {
        "ERROR" -> errorMoves.next()
        else -> correctMoves.next()
    }

    /** Przykład tonu na tę turę: raz ze sceny, raz z puli ogólnej. */
    fun sample(verdict: String, scenario: String, profanity: Profanity): String {
        turn++
        val pool = if (turn % 2 == 0) (if (verdict == "ERROR") errors else correct) else scenes[scenario] ?: errors
        return Docinki.render(pool.next(), profanity)
    }
    private var turn = 0

    /** Prośba ucznia o przerwę od docinek działa do końca rozmowy albo do odwołania. */
    fun hear(user: String) {
        if (gentle(user)) muted = true else if (resume.containsMatchIn(TopicLessons.fold(user))) muted = false
    }
}
