package com.locospanish.ai.tutor
data class LessonWord(val es: String, val pl: String)
data class TopicPlan(val words: List<LessonWord>, val stages: String, val advanced: String)
