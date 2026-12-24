package com.locospanish.ai.tutor

import com.locospanish.ai.model.*
import kotlinx.coroutines.flow.MutableStateFlow

data class BoardWord(val es: String, val pl: String, val done: Boolean)
data class Board(val question: String, val questionPl: String, val answer: String, val answerPl: String,
    /** Na A1 podpowiedź jest od razu widoczna, wyżej trzeba ją odsłonić. */
    val answerShown: Boolean, val words: List<BoardWord>, val spanishVoice: Boolean,
    /** Niepusty podczas odpytywania, np. „Odpytywanie 3 z 10”. */
    val review: String = "")

/** To, co widać w czasie rozmowy: pytanie, przykładowa odpowiedź i słówka. */
object LessonBoard {
    val state = MutableStateFlow<Board?>(null)
    /** Głośność tego, co właśnie słychać: głosu z głośnika albo mikrofonu. */
    @Volatile var level = 0f
    @Volatile var onListen: ((slow: Boolean) -> Unit)? = null
    @Volatile var onSkip: (() -> Unit)? = null
    fun clear() { state.value = null; onListen = null; onSkip = null; level = 0f }
}

/** Pilnuje kolejności pytań. Najwyżej dwie próby na jedno pytanie, potem zawsze idziemy dalej. */
class Lesson(val scenario: String, val level: Level, done: Set<String>) {
    val done = LinkedHashSet(done)
    private val steps = TopicLessons.steps(scenario)
    private val passed = HashSet<String>()
    private var attempts = 0
    private var streak = 0
    private var fails = 0
    val basic = TopicLessons.basic(level)
    var current: TopicLessons.Step? = if (basic) pick(null) else null
        private set
    /** Poprzednie pytanie, bo odpowiedź na nie potrafi dojść już po zmianie ekranu. */
    var previous: TopicLessons.Step? = null
        private set
    data class Outcome(val moved: Boolean, val note: String)

    private fun pick(after: TopicLessons.Step?): TopicLessons.Step? {
        val from = after?.let { steps.indexOf(it) + 1 } ?: 0
        val order = steps.drop(from) + steps.take(from)
        return order.firstOrNull { it.word.es !in done && it.word.es !in passed }
    }
    private fun move() { current?.let { passed.add(it.word.es); previous = it }; current = pick(current); attempts = 0 }
    fun skip() { if (basic) move() }

    /** [tried]: czy uczeń w ogóle próbował odpowiedzieć po hiszpańsku. */
    fun judge(verdict: String, tried: Boolean, said: String): Outcome {
        if (tried && verdict == "CORRECT") TopicLessons.demonstrated(said, scenario).forEach { done.add(it.es) }
        if (!tried) return Outcome(false, "Uczeń nie odpowiadał na pytanie, tylko mówi albo pyta po polsku. Odpowiedz na to, co powiedział. Nie każ powtarzać zdania z ekranu.")
        if (verdict == "CORRECT") {
            fails = 0; streak++
            if (basic) move()
            return Outcome(true, if (streak >= 3) { streak = 0; "Idzie mu łatwo: następną rzecz daj odrobinę trudniejszą." } else "")
        }
        streak = 0; attempts++; fails++
        if (attempts >= 2) {
            if (basic) move() else attempts = 0
            return Outcome(true, "To już druga nieudana próba. Odpuść to zdanie, nie każ go powtarzać i przejdź do następnego pytania." + if (fails >= 3) " Uprość język." else "")
        }
        return Outcome(false, "Daj najwyżej jedną dodatkową próbę. Jeśli odpowiedź jest zrozumiała, ale inna niż na ekranie, uznaj ją.")
    }
    fun words(): List<BoardWord> = TopicLessons.words(scenario, level).map { BoardWord(it.es, it.pl, it.es in done) }
    fun board(voice: Boolean): Board {
        val s = current
        return Board(s?.question.orEmpty(), s?.questionPl.orEmpty(), s?.answer.orEmpty(), s?.answerPl.orEmpty(), level == Level.A1, words(), voice)
    }
}
