package com.locospanish.ai
import android.content.ContextWrapper
import com.google.gson.*
import com.locospanish.ai.model.*
import com.locospanish.ai.realtime.*
import com.locospanish.ai.tutor.*
import com.locospanish.ai.voice.*
import kotlinx.coroutines.*
import okhttp3.*
import okio.ByteString
import org.junit.Assert.*
import org.junit.Test

class ConversationTest {
    private class Audio(override val routeLabel: String = "audio telefonu") : LiveAudio {
        val out = ArrayList<Int>(); var interrupts = 0; lateinit var mic: (ByteArray) -> Unit; lateinit var playing: (Boolean) -> Unit
        override fun start(onInput: (ByteArray) -> Unit, onError: () -> Unit, onPlaying: (Boolean) -> Unit) { mic = onInput; playing = onPlaying }
        override fun enqueue(bytes: ByteArray): Boolean { out.add(bytes.size); return true }
        override fun interrupt() { interrupts++ }
        override fun mute(value: Boolean) {}
        override fun close() {}
    }
    private class Voice(val works: Boolean = true, val installed: Boolean = true) : PatternVoice {
        val said = ArrayList<String>()
        override suspend fun ready() = installed
        override suspend fun say(text: String, rate: Float): ByteArray? { said.add(text); return if (works) ByteArray(200000) else null }
        override fun close() {}
    }
    private class Net : WebSocket.Factory {
        class S(val req: Request, val l: WebSocketListener) : WebSocket {
            val sent = ArrayList<JsonObject>()
            override fun request() = req
            override fun queueSize() = 0L
            override fun send(text: String): Boolean { sent.add(JsonParser.parseString(text).asJsonObject); return true }
            override fun send(bytes: ByteString) = true
            override fun close(code: Int, reason: String?) = true
            override fun cancel() {}
            fun event(j: String) = l.onMessage(this, j)
            fun open() = l.onOpen(this, Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(101).message("ok").build())
        }
        val all = ArrayList<S>()
        override fun newWebSocket(request: Request, listener: WebSocketListener): WebSocket = S(request, listener).also { all.add(it) }
    }
    private fun run(voice: Voice = Voice(), audio: Audio = Audio(), known: List<LessonWord> = emptyList(), block: suspend CoroutineScope.(GeminiLiveClient, Net, Audio) -> Unit) = runBlocking {
        val net = Net(); val job = SupervisorJob()
        val c = GeminiLiveClient(object : ContextWrapper(null) {}, CoroutineScope(coroutineContext + job), net, "wss://example.test/", { audio }, { voice }, { RiposteLaughter { ByteArray(1000) } })
        c.start(Settings(), "K", "bar", "", reviewWords = known); net.all[0].open(); delay(50)
        block(c, net, audio); c.stop(); job.cancel()
    }
    private fun tool(name: String, args: String, id: String = name) = """{"toolCall":{"functionCalls":[{"id":"$id","name":"$name","args":$args}]}}"""
    private val pcm = """{"serverContent":{"outputTranscription":{"text":"Piwo. Słuchaj i powtórz."},"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"AAAAAA=="}}]}}}"""
    private val done = """{"serverContent":{"turnComplete":true}}"""

    @Test fun politeAnswerNoLongerTriggersExtraSpeechOverStudent() = run { c, net, _ ->
        val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20); val n = s.sent.size
        s.event("""{"serverContent":{"inputTranscription":{"text":"quiero un agua"}}}"""); s.event(pcm); s.event(done); delay(100)
        assertEquals(n, s.sent.size)
    }
    @Test fun questionIsShownAtOnceAndReadAfterIntroduction() { val v = Voice(); run(v) { c, net, a ->
        val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(30)
        assertEquals("¿Qué quiere tomar?", LessonBoard.state.value!!.question); assertEquals(6, LessonBoard.state.value!!.words.size)
        assertTrue(s.sent.last().toString().contains("żadnej docinki")); assertTrue(a.out.isEmpty())
        s.event(done); delay(100); assertTrue("puste zakończenie nie wyprzedza", a.out.isEmpty())
        s.event(pcm); s.event(done); delay(50)
        assertEquals(4, a.out[0]); assertEquals(14400 + 200000 + 43200 + 200000, a.out.drop(1).sum()); assertTrue(a.out.all { it <= 192000 })
        assertEquals(listOf("¿Qué quiere tomar?", "Quiero una bebida fría."), v.said)
    } }
    @Test fun silenceIsNotMocked() = run { _, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.event(tool("assess_user_turn", """{"verdict":"ERROR","evidence":"","proba":"TAK"}""")); delay(20)
        assertTrue(s.sent.last().toString().contains("nic jeszcze nie powiedział")); assertTrue(a.out.isEmpty()) }
    @Test fun studentSpeakingCancelsQuestionAudio() = run { _, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.event("""{"serverContent":{"inputTranscription":{"text":"hola"}}}"""); s.event(pcm); s.event(done); delay(50); assertEquals(1, a.out.size) }
    @Test fun modelCanReplaceQuestionAndStudentCanSkipOrListen() = run { _, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.event(tool("tablica", """{"pytanie":"¿Te gusta el fútbol?","pytanie_pl":"Lubisz piłkę?","odpowiedz":"Sí, mucho.","odpowiedz_pl":"Tak, bardzo."}""")); delay(30)
        assertEquals("¿Te gusta el fútbol?", LessonBoard.state.value!!.question)
        LessonBoard.onSkip!!(); delay(30); assertEquals("¿Una cerveza o un vino?", LessonBoard.state.value!!.question)
        val n = a.out.size; LessonBoard.onListen!!(true); delay(50); assertTrue(a.out.size > n) }
    @Test fun noPhoneVoiceMeansLocoReadsItself() = run(Voice(installed = false)) { c, net, _ -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        assertTrue(s.sent.last().toString().contains("Zadaj to pytanie sam")); assertTrue(c.state.value.message.contains("brak hiszpańskiego")) }
    @Test fun rejectedExtrasRetryOnceWithPlainSetup() = run { c, net, _ ->
        net.all[0].l.onClosing(net.all[0], 1007, "Unknown name languageCodes"); delay(30); assertEquals(2, net.all.size)
        net.all[1].open(); delay(40); assertFalse(net.all[1].sent[0].toString().contains("languageCodes"))
        net.all[1].l.onClosing(net.all[1], 1007, "bad"); delay(30); assertEquals(2, net.all.size); assertEquals(VoicePhase.ERROR, c.state.value.phase)
    }
    @Test fun badKeyIsNotRetried() = run { c, net, _ -> net.all[0].l.onClosing(net.all[0], 1007, "API key not valid"); delay(30); assertEquals(1, net.all.size); assertEquals(VoicePhase.ERROR, c.state.value.phase) }
    @Test fun nextQuestionComesOnlyAfterAttempt() = run { c, net, _ ->
        val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.event("""{"serverContent":{"inputTranscription":{"text":"nie rozumiem"}}}"""); s.event(tool("assess_user_turn", """{"verdict":"CORRECT","evidence":"x","proba":"NIE"}""", "1")); delay(30)
        assertFalse(s.sent.last().toString().contains("na_ekranie"))
        s.event("""{"serverContent":{"inputTranscription":{"text":"quiero una bebida"}}}"""); s.event(tool("assess_user_turn", """{"verdict":"CORRECT","evidence":"x","proba":"TAK"}""", "2")); delay(30)
        assertTrue(s.sent.last().toString().contains("¿Una cerveza o un vino?")); assertEquals("una bebida", c.state.value.learning.single().term)
        assertTrue(LessonBoard.state.value!!.words[0].done)
    }
    private fun noise(level: Int) = ByteArray(3200).also { for (i in 0 until 1600) { val v = if (i % 2 == 0) level else -level; it[2 * i] = v.toByte(); it[2 * i + 1] = (v shr 8).toByte() } }
    @Test fun echoIsSilencedButLoudStudentGetsThrough() {
        var barge = 0; val g = EchoGate { barge++ }
        assertArrayEquals(noise(300), g.filter(noise(300), false, false).single())
        repeat(10) { assertEquals(0.0, EchoGate.rms(g.filter(noise(900), true, false).single()), 0.0) }
        assertTrue(g.filter(noise(5000), true, false).isEmpty()); assertTrue(g.filter(noise(5000), true, false).isEmpty())
        assertEquals(3, g.filter(noise(5000), true, false).size); assertEquals(1, barge)
        assertEquals(1, g.filter(noise(400), true, false).size); assertEquals(1, barge)
        g.filter(noise(100), false, false); repeat(5) { g.filter(noise(900), true, false) }
        g.filter(noise(5000), true, false); assertEquals("stuknięcie nie przerywa, a czas się zgadza", 2, g.filter(noise(500), true, false).size); assertEquals(1, barge)
    }
    @Test fun microphoneReachesGeminiWhenLocoIsSilent() = run { _, net, a ->
        val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20); val n = s.sent.size
        a.mic(noise(300)); assertEquals(n + 1, s.sent.size); a.playing(true); a.mic(noise(300))
        val d = java.util.Base64.getDecoder().decode(s.sent.last().getAsJsonObject("realtimeInput").getAsJsonObject("audio").get("data").asString); assertTrue(d.all { it == 0.toByte() })
        a.playing(false); a.mic(noise(300)); assertEquals(n + 3, s.sent.size)
    }

    private fun Net.S.says(text: String) = event("""{"serverContent":{"turnComplete":true}}""").also { event(GeminiProtocol.json("serverContent" to GeminiProtocol.json("inputTranscription" to GeminiProtocol.json("text" to text))).toString()) }
    private var ids = 0
    private fun Net.S.grades(verdict: String, heard: String, correction: String = "", kind: String = "GRAMMAR", tried: String = "TAK") = event(tool("assess_user_turn",
        """{"verdict":"$verdict","evidence":"$heard","heard_text":"$heard","confidence":"CERTAIN","correction":"$correction","explanation":"bo tak","error_kind":"$kind","proba":"$tried"}""", "g${ids++}"))
    private fun Net.S.answer() = sent.last().getAsJsonObject("toolResponse").getAsJsonArray("functionResponses")[0].asJsonObject.getAsJsonObject("response")

    @Test fun realMistakeGetsLaughCorrectionAndIsSaved() = run { c, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("yo quiere una bebida"); s.grades("CORRECT", "yo quiere una bebida"); delay(20)
        assertEquals("ERROR", s.answer().get("ocena").asString); assertTrue(s.answer().toString().contains("Yo quiero una bebida"))
        assertEquals("śmiech raz, przed ripostą", listOf(1000), a.out.toList())
        val saved = c.state.value.learning.single(); assertEquals("grammar", saved.kind); assertEquals("Yo quiero una bebida", saved.correction)
    }
    @Test fun inventedMistakeIsOverruledWithoutLaugh() = run { c, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("una bebida"); s.grades("ERROR", "una bebida", "la llave", "VOCABULARY"); delay(20)
        assertEquals("CORRECT", s.answer().get("ocena").asString); assertTrue(a.out.isEmpty()); assertEquals("una bebida", c.state.value.learning.single().term)
        assertEquals("¿Una cerveza o un vino?", LessonBoard.state.value!!.question)
    }
    @Test fun lateAnswerToPreviousQuestionIsNotAnError() = run { _, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("una bebida"); s.grades("CORRECT", "una bebida"); delay(20)
        s.says("bebida"); s.grades("ERROR", "bebida", "la cerveza", "VOCABULARY"); delay(20)
        assertEquals("CORRECT", s.answer().get("ocena").asString); assertTrue(s.answer().toString().contains("spóźniona")); assertTrue(a.out.isEmpty())
        assertEquals("¿Una cerveza o un vino?", LessonBoard.state.value!!.question)
    }
    @Test fun lessonWordSaidCorrectlyIsNeverAnError() = run { _, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("la cuenta"); s.grades("ERROR", "la cuenta", "la llave", "VOCABULARY"); delay(20); assertEquals("CORRECT", s.answer().get("ocena").asString); assertTrue(a.out.isEmpty())
        s.says("el cuenta"); s.grades("CORRECT", "el cuenta"); delay(20); assertEquals("ERROR", s.answer().get("ocena").asString) }
    @Test fun notKnowingIsNotLaughedAt() = run { _, net, a -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("nie wiem"); s.grades("ERROR", "nie wiem", "una bebida"); delay(20); assertEquals("CORRECT", s.answer().get("ocena").asString); assertTrue(a.out.isEmpty()) }
    @Test fun modelCannotSaveWordsTheStudentNeverSaid() = run { c, net, _ -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("quiero vino"); s.grades("CORRECT", "quiero vino"); delay(10); val n = c.state.value.learning.size
        s.event(tool("record_learning", """{"kind":"word","term":"la leche","explanation":"mleko","evidence":"quiero leche"}""", "r1")); delay(10); assertEquals(n, c.state.value.learning.size)
        s.event(tool("record_learning", """{"kind":"word","term":"el vino","explanation":"wino","evidence":"quiero vino"}""", "r2")); delay(10); assertEquals("el vino", c.state.value.learning.last().term) }

    private val words = listOf(LessonWord("la llave", "klucz"), LessonWord("el perro", "pies"))
    @Test fun quizAsksHidesAnswersCountsAndReturnsToLesson() = run(known = words) { c, net, _ -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        c.startReview(); delay(20)
        val b = LessonBoard.state.value!!; assertEquals("Odpytywanie 1 z 2", b.review); assertFalse(b.answerShown); assertTrue(b.words.isEmpty())
        val first = words.first { it.es == b.answer }; val second = words.first { it != first }
        assertFalse("polecenie nie zdradza odpowiedzi", s.sent.last().toString().contains(first.es)); assertTrue(s.sent.last().toString().contains(first.pl))
        s.says(first.es.substringAfter(' ')); s.grades("ERROR", first.es, "coś", "VOCABULARY"); delay(20)
        assertEquals("CORRECT", s.answer().get("ocena").asString); assertEquals("Odpytywanie 2 z 2", LessonBoard.state.value!!.review)
        assertEquals("known_word", c.state.value.learning.last().kind); assertEquals(first.pl, c.state.value.learning.last().explanation)
        s.says("gato"); s.grades("CORRECT", "gato"); delay(20); assertEquals("ERROR", s.answer().get("ocena").asString); assertEquals(second.es, LessonBoard.state.value!!.answer)
        assertFalse("pierwsza podpowiedź nie zdradza słowa", s.answer().toString().contains(second.es))
        s.says("mesa"); s.grades("CORRECT", "mesa"); delay(20)
        assertTrue(s.answer().toString().contains("1 z 2")); assertTrue(s.answer().toString().contains(second.es))
        assertEquals("", LessonBoard.state.value!!.review); assertEquals("¿Qué quiere tomar?", LessonBoard.state.value!!.question)
    }
    @Test fun quizCanBeSkippedStoppedAndNeedsWords() {
        run(known = words) { c, net, _ -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20); c.startReview(); delay(10)
            LessonBoard.onSkip!!(); delay(20); assertEquals("Odpytywanie 2 z 2", LessonBoard.state.value!!.review)
            c.stopReview(Settings()); delay(10); assertEquals("", LessonBoard.state.value!!.review); assertTrue(s.sent.last().toString().contains("przerwał odpytywanie")) }
        run { c, net, _ -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20); val n = s.sent.size; c.startReview(); assertEquals(n, s.sent.size); assertTrue(c.state.value.message.contains("Nie ma jeszcze")) }
    }
    @Test fun wordsLearnedNowJoinTheQuiz() = run { c, net, _ -> val s = net.all[0]; s.event("""{"setupComplete":{}}"""); delay(20)
        s.says("quiero una bebida"); s.grades("CORRECT", "quiero una bebida"); delay(20); c.startReview(); delay(10)
        assertEquals("una bebida", LessonBoard.state.value!!.answer); assertEquals("Jak powiesz „napój”?", LessonBoard.state.value!!.question) }
}
