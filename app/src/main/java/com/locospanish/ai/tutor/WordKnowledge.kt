package com.locospanish.ai.tutor
import com.locospanish.ai.model.*
object WordKnowledge {
    private val catalog by lazy { TopicLessons.plans.keys.flatMap { TopicLessons.vocabulary(it) }.asReversed().associateBy { AssessmentPolicy.key(it.es) } }
    /** Dowodem jest też odmieniona forma: „vivo en Alicante” potwierdza „vivir”. */
    private fun proven(e:LearningEvent)=AssessmentPolicy.contains(e.evidence,e.term) || TopicLessons.matches(e.evidence,LessonWord(e.term,""))
    fun lookup(term:String)=catalog[AssessmentPolicy.key(term)]
    fun confirmed(library: Library): List<String> = library.sessions.flatMap { it.learning }
        .filter { it.kind in setOf("known_word","word","repetition") && it.evidence.isNotBlank() && proven(it) }
        .distinctBy { AssessmentPolicy.key(it.term) }.map { it.term }
    fun reviewWords(library:Library):List<LessonWord> = library.sessions.flatMap { it.learning }.asReversed()
        .filter { it.kind in setOf("known_word","word","repetition") && it.evidence.isNotBlank() && proven(it) }
        .distinctBy { AssessmentPolicy.key(it.term) }.mapNotNull { event ->
            val entry=catalog[AssessmentPolicy.key(event.term)]
            val meaning=entry?.pl ?: event.explanation.trim().takeIf { it.isNotBlank() && it.length<=100 }
            meaning?.let { LessonWord(event.term,it) }
        }
    fun mastered(library: Library): List<String> {
        val events=library.sessions.flatMap { it.learning }.filter { it.kind in setOf("known_word","word","repetition") && it.evidence.isNotBlank() && proven(it) }.distinctBy { it.id }
        return events.groupBy { AssessmentPolicy.key(it.term) }.values.filter { group ->
            group.any { it.kind == "known_word" } || group.distinctBy { it.id }.size >= 2
        }.map { it.last().term }
    }
}
