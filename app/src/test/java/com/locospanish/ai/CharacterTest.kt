package com.locospanish.ai
import com.locospanish.ai.model.*
import com.locospanish.ai.personality.*
import com.locospanish.ai.realtime.*
import com.locospanish.ai.tutor.*
import org.junit.Assert.*
import org.junit.Test

class CharacterTest {
    private val max = Settings()
    private val swear = Regex("kurw|jeba|pierd|chuj|gówn|zajebi|wkurw|joder|coño|hostia", RegexOption.IGNORE_CASE)
    private fun with(p: Profanity, roast: Int = 100) = Settings(personality = Personality(Preset.ROAST, 100, 100, roast, 75, p, true))
    private val all = Docinki.scenes.values.flatten() + Docinki.errors + Docinki.correct

    @Test fun swearingStaysAtStrongAndVanishesOtherwise() {
        assertTrue(swear.containsMatchIn(GeminiProtocol.prompt(max, "bar", "")))
        for (p in listOf(Profanity.OFF, Profanity.LIGHT)) {
            val text = GeminiProtocol.prompt(with(p), "bar", "") + GeminiProtocol.startCommand(with(p), "bar", false, null) + GeminiProtocol.turnGuidance(with(p), "ERROR")
            assertFalse(text, swear.containsMatchIn(text)); assertTrue(text.contains("KIM JESTEŚ"))
        }
    }
    @Test fun everyJabReadsCleanlyInBothVersions() {
        assertEquals(all.size, all.toSet().size)
        for (j in all) for (p in Profanity.entries) {
            val r = Docinki.render(j, p)
            assertFalse(r, Regex("[\\[\\]]|  | [,.?!]|,,|,\\.|\\.\\.").containsMatchIn(r))
            if (p != Profanity.STRONG) assertFalse(r, swear.containsMatchIn(r))
        }
        assertTrue(all.count { swear.containsMatchIn(Docinki.render(it, Profanity.STRONG)) } > 40)
        assertEquals(Scenarios.all.map { it.id }.toSet(), Docinki.scenes.keys)
    }
    @Test fun noRepeatsWithinRound() {
        val bag = Worek(Docinki.errorMoves); val moves = (1..24).map { bag.next() }
        assertEquals(12, moves.take(12).toSet().size); moves.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
    }
    @Test fun requestToStopHoldsUntilNextSessionButLessonWordsDoNotTrigger() {
        for (t in listOf("Nie rozumiem.", "Przestań, to za trudne", "sin hielo", "Bez cukru poproszę", "bez lodu")) assertFalse(t, SpokenRoastPolicy.gentle(t))
        for (t in listOf("Przestań mnie obrażać", "Bez wyzwisk proszę", "nie obrażaj mnie", "dość tych docinek")) assertTrue(t, SpokenRoastPolicy.gentle(t))
        SpokenRoastPolicy.newSession(); SpokenRoastPolicy.hear("Bez wyzwisk"); SpokenRoastPolicy.hear("hola")
        assertTrue(GeminiProtocol.turnGuidance(max, "ERROR", "bar").contains("spokojnie"))
        SpokenRoastPolicy.hear("Możesz wracać do docinek"); assertTrue(GeminiProtocol.turnGuidance(max, "ERROR", "bar").contains("Tym razem"))
    }
    @Test fun notHeardIsNotMocked() { assertFalse(GeminiProtocol.turnGuidance(max, "UNCERTAIN", "bar").contains("Tym razem")) }
    @Test fun sessionTellsGeminiLanguagesAndWaitsLonger() {
        for (sc in Scenarios.all) {
            val setup = GeminiProtocol.liveSetup(max, sc.id, "", true, true).getAsJsonObject("setup")
            assertEquals("[\"pl-PL\",\"es-ES\"]", setup.getAsJsonObject("inputAudioTranscription").get("languageCodes").toString())
            assertTrue(setup.getAsJsonObject("inputAudioTranscription").getAsJsonArray("customVocabulary").size() in 6..40)
            assertEquals(1100, setup.getAsJsonObject("realtimeInputConfig").getAsJsonObject("automaticActivityDetection").get("silenceDurationMs").asInt)
            val names = setup.getAsJsonArray("tools")[0].asJsonObject.getAsJsonArray("functionDeclarations").map { it.asJsonObject.get("name").asString }
            assertTrue(names.contains("tablica"))
        }
        val plain = GeminiProtocol.liveSetup(max, "bar", "", false, false).toString()
        for (x in listOf("languageCodes", "customVocabulary", "behavior", "END_SENSITIVITY")) assertFalse(x, plain.contains(x))
        assertFalse(GeminiProtocol.prompt(max, "bar", "", true).contains('\u2014'))
    }
    @Test fun slidersStillMatter() {
        val teacher = Settings(personality = PersonalityEngine.preset(Preset.TEACHER))
        val prompt = GeminiProtocol.prompt(teacher, "bar", "")
        assertTrue(prompt.contains("Nie roastuj")); assertFalse(prompt.contains("KIM JESTEŚ"))
        assertEquals("", GeminiProtocol.turnGuidance(teacher, "ERROR"))
        val old = max.copy(previousVersionMode = true); assertEquals(PreviousGeminiProtocol.turnGuidance(old.restoredPrevious(), "ERROR"), GeminiProtocol.turnGuidance(old, "ERROR"))
        assertTrue(GeminiProtocol.prompt(max.copy(autoCorrection = false), "bar", "").contains("Nie przerywaj automatycznie"))
    }
    @Test fun everyQuestionHasAnswerWithItsWord() {
        var n = 0
        for (sc in Scenarios.all) for (st in TopicLessons.steps(sc.id)) {
            n++; val w = st.word
            assertTrue("${sc.id} ${w.es}: ${st.answer}", TopicLessons.matches(st.answer, w))
            assertTrue(st.question, st.question.endsWith("?") && st.question.contains("¿")); assertTrue(st.question, st.question.split(" ").size <= 6)
            assertTrue(st.answer, st.answer.last() in ".?!" && st.answer.split(" ").size <= 8); assertEquals(st.answer, st.answer.contains('¿'), st.answer.endsWith("?"))
            assertTrue(st.answerPl.isNotBlank() && st.questionPl.isNotBlank())
        }
        assertEquals(108, n)
        for (sc in Scenarios.all) for (l in Level.entries) assertEquals(if (TopicLessons.basic(l)) 6 else 4, TopicLessons.words(sc.id, l).size)
    }
    @Test fun practiceRecognition() {
        fun d(t: String, id: String) = TopicLessons.demonstrated(t, id).map { it.es }
        assertEquals(listOf("vivir"), d("Vivo en Alicante", "people")); assertEquals(listOf("la reserva"), d("tengo una reserva", "hotel"))
        assertTrue(d("Przetłumacz la reserva", "hotel").isEmpty()); assertTrue(d("reservado", "hotel").isEmpty())
    }
    @Test fun lessonNeverInsists() {
        val l = Lesson("bar", Level.A1, emptySet()); val first = l.current!!
        assertFalse(l.judge("CORRECT", false, "co to znaczy?").moved); assertEquals(first, l.current)
        assertFalse(l.judge("ERROR", true, "x").moved); val second = l.judge("UNCERTAIN", true, "x")
        assertTrue(second.moved); assertTrue(second.note.contains("Odpuść")); assertNotEquals(first, l.current)
        // inna, ale zrozumiała odpowiedź też przepuszcza dalej
        val q = l.current; assertTrue(l.judge("CORRECT", true, "un vino").moved); assertNotEquals(q, l.current); assertTrue(l.done.isEmpty())
        repeat(20) { l.skip() }; assertNull(l.current)
        assertNull(Lesson("bar", Level.B2, emptySet()).current); assertEquals("me han cobrado de más", Lesson("bar", Level.B2, emptySet()).board(false).words[0].es)
        assertEquals("la cerveza", Lesson("bar", Level.A1, setOf("una bebida")).current!!.word.es)
        assertFalse(Lesson("bar", Level.A2, emptySet()).board(true).answerShown)
    }
    @Test fun openingAsksAndDoesNotMock() {
        val c = GeminiProtocol.startCommand(max, "bar", false, Lesson("bar", Level.A1, emptySet()).board(true))
        assertTrue(c.contains("¿Qué quiere tomar?")); assertTrue(c.contains("żadnej docinki")); assertFalse(swear.containsMatchIn(c))
    }
    @Test fun setupAndPreview() {
        val cfg = GeminiProtocol.setup(max, "bar", "").getAsJsonObject("setup")
        assertEquals("models/gemini-3.8-live", cfg.get("model").asString)
        val fns = cfg.getAsJsonArray("tools")[0].asJsonObject.getAsJsonArray("functionDeclarations")
        assertEquals(listOf("assess_user_turn", "record_learning", "complete_scenario"), fns.map { it.asJsonObject.get("name").asString })
        assertTrue(fns[0].toString().contains("\"cel\""))
        assertFalse(GeminiPreview().system(max).contains("assess_user_turn"))
        val prompt = GeminiProtocol.prompt(max, "bar", "")
        assertFalse(prompt.contains('\u2014')); 
    }
}
