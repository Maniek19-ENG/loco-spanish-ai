package com.locospanish.ai.realtime

import android.content.Context
import android.util.Base64
import com.google.gson.*
import com.locospanish.ai.model.*
import com.locospanish.ai.tutor.*
import com.locospanish.ai.voice.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.*
import okio.ByteString
import java.util.Locale
import java.util.concurrent.TimeUnit

class GeminiLiveClient(
    context: Context, private val scope: CoroutineScope,
    private val http: WebSocket.Factory = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(0, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS).build(),
    private val endpoint: String = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent",
    private val audioFactory: (AudioRoutePreference) -> LiveAudio = { PcmAudio(context, scope, it) },
    private val patternFactory: (Context) -> PatternVoice = { SpanishSpeech(it) },
    laughterFactory: (Context) -> RiposteLaughter = { RiposteLaughter(it) }
) {
    private val appContext = context.applicationContext ?: context
    private val mutable = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = mutable.asStateFlow()
    private var socket: WebSocket? = null
    private var audio: LiveAudio? = null
    private var pattern: PatternVoice? = null
    private var timeout: Job? = null
    private var flushJob: Job? = null
    @Volatile private var epoch = 0
    @Volatile private var playing = false
    @Volatile private var headset = false
    private var transcript = GeminiTranscript()
    private val toolIds = mutableSetOf<String>()
    private val cancelledTools = mutableSetOf<String>()
    private val completionIds = mutableSetOf<String>()
    private var lesson: Lesson? = null
    private var board: Board? = null
    private var clip: Clip? = null
    private var speed = 1f
    private var answerText = ""
    private var spanishVoice = false
    /** Pytanie w przygotowaniu: synteza trwa, gdy LOCO jeszcze mówi po polsku. */
    private class Clip(val pcm: Deferred<ByteArray?>)

    private val laughter = laughterFactory(appContext)
    private val review = ReviewSession()
    private val bank = mutableListOf<LessonWord>()
    private var reviewTries = 0
    private var verdict = ""

    fun preparing() { mutable.update { it.copy(phase = VoicePhase.CONNECTING, connected = false, message = "Przygotowuję rozmowę…") } }
    fun start(settings: Settings, key: String, scenario: String, memory: String, reset: Boolean = true, reviewWords: List<LessonWord> = emptyList()) {
        if (reset) { review.stop(); laughter.reset(); bank.clear(); bank.addAll(reviewWords) }
        connect(settings, key, scenario, memory, reset, true)
    }

    private fun connect(settings: Settings, key: String, scenario: String, memory: String, reset: Boolean, extras: Boolean) {
        close(); val generation = epoch
        if (reset) { mutable.value = VoiceState(); toolIds.clear(); completionIds.clear(); SpokenRoastPolicy.newSession() }
        speed = settings.speed
        lesson = if (settings.previousVersionMode) null else Lesson(scenario, settings.level,
            TopicLessons.completed(memory, scenario) + state.value.learning.filter { it.id.startsWith("scenario:$scenario:") }.map { it.term })
        transcript = GeminiTranscript(); cancelledTools.clear(); answerText = ""
        mutable.update { it.copy(phase = VoicePhase.CONNECTING, connected = false, message = "Łączę z Gemini Live…") }
        if (key.isBlank()) { fail("Wpisz klucz Gemini w Ustawieniach."); return }
        fun dispatch(action: () -> Unit) { scope.launch { if (epoch == generation) action() } }
        /** Gdy Google odrzuci dodatkowe ustawienia, łączymy raz jeszcze w podstawowej wersji. */
        fun rejected(code: Int, reason: String) {
            if (extras && !state.value.connected && code in setOf(400, 1007) && !reason.contains("API key", true) && !reason.contains("API_KEY", true)) connect(settings, key, scenario, memory, reset, false)
            else fail(GeminiProtocol.problem(code, reason))
        }
        val voice = if (settings.previousVersionMode) null else runCatching { patternFactory(appContext) }.getOrNull()
        pattern = voice
        val resume = if (reset) "" else state.value.transcript.takeLast(6).joinToString("\n") { "${it.role}: ${it.text.take(250)}" }
        val request = Request.Builder().url(endpoint).header("x-goog-api-key", key).build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { dispatch { scope.launch {
                val ready = runCatching { voice?.ready() == true }.getOrDefault(false)
                if (epoch != generation) return@launch
                spanishVoice = ready
                val notes = ("Ostatnia rozmowa:\n$resume\nWcześniejsza nauka:\n$memory").take(2400)
                webSocket.send(GeminiProtocol.liveSetup(settings, scenario, notes, ready, extras, bank.map { it.es }).toString())
            } } }
            override fun onMessage(webSocket: WebSocket, text: String) { dispatch {
                try { event(JsonParser.parseString(text).asJsonObject, generation, reset, settings, scenario, memory, ::rejected) }
                catch (_: SecurityException) { fail("Brak dostępu do mikrofonu. Włącz uprawnienie w ustawieniach telefonu.") }
                catch (_: Exception) { fail("Odebrano nieprawidłową odpowiedź Gemini. Spróbuj ponownie.") }
            } }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = onMessage(webSocket, bytes.utf8())
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { dispatch { fail(GeminiProtocol.problem(response?.code ?: 0)) } }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(code, null); dispatch { rejected(code, reason) } }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { dispatch { rejected(code, reason) } }
        })
        timeout = scope.launch { delay(25000); if (epoch == generation && !state.value.connected) fail("Upłynął czas łączenia. Sprawdź internet, klucz i dostępność Gemini.") }
    }

    private fun event(e: JsonObject, generation: Int, reset: Boolean, settings: Settings, scenario: String, memory: String, rejected: (Int, String) -> Unit) {
        if (e.has("error")) { val error = e.getAsJsonObject("error"); rejected(error.get("code")?.asInt ?: 0, error.str("message")); return }
        if (e.has("setupComplete")) begin(generation, reset, settings, scenario, memory)
        e.getAsJsonObject("serverContent")?.let { content(it, generation) }
        e.getAsJsonObject("toolCallCancellation")?.getAsJsonArray("ids")?.forEach { id ->
            cancelledTools.add(id.asString); completionIds.remove(id.asString)
            mutable.update { it.copy(learning = it.learning.filterNot { item -> item.id == id.asString }, completed = completionIds.isNotEmpty()) }
        }
        e.getAsJsonObject("toolCall")?.getAsJsonArray("functionCalls")?.let { calls ->
            val list = calls.map { it.asJsonObject }
            reply(list.map { answerTool(it, settings, scenario) })
        }
        if (e.has("goAway")) mutable.update { it.copy(message = "Google wkrótce zamknie tę sesję. Po rozłączeniu wybierz „Spróbuj ponownie”.") }
    }

    private fun begin(generation: Int, reset: Boolean, settings: Settings, scenario: String, memory: String) {
        timeout?.cancel()
        mutable.update { it.copy(phase = VoicePhase.LISTENING, connected = true) }
        val device = audioFactory(settings.audioRoute); audio = device; playing = false
        device.observeLevel { if (epoch == generation) LessonBoard.level = it }
        val gate = EchoGate { scope.launch { if (epoch == generation) { dropClip(); audio?.interrupt() } } }
        device.start(onInput = { bytes ->
            if (epoch == generation && !state.value.muted) for (part in gate.filter(bytes, playing, headset)) {
                val ws = socket
                if (ws != null && (ws.queueSize() > 256000 || !ws.send(GeminiProtocol.audio(Base64.encodeToString(part, Base64.NO_WRAP)).toString())))
                    scope.launch { if (epoch == generation) fail("Sieć nie nadąża za rozmową. Spróbuj ponownie przy lepszym połączeniu.") }
            }
        }, onError = { scope.launch { if (epoch == generation) fail("Mikrofon lub głośnik jest niedostępny. Sprawdź uprawnienia i spróbuj ponownie.") } },
            onPlaying = { value -> playing = value; scope.launch { if (epoch == generation && state.value.connected) mutable.update { it.copy(phase = if (value) VoicePhase.SPEAKING else VoicePhase.LISTENING) } } })
        headset = device.routeLabel.startsWith("słuchawki")
        device.mute(state.value.muted)
        mutable.update { it.copy(message = device.routeLabel.replaceFirstChar { c -> c.uppercase() } + if (spanishVoice) (if (lesson?.basic == true) " • pytania czyta hiszpański głos" else "") else " • brak hiszpańskiego głosu w telefonie, pytania czyta LOCO") }
        LessonBoard.onListen = { slow -> scope.launch { if (epoch == generation) listen(slow) } }
        LessonBoard.onSkip = { scope.launch { if (epoch == generation) skip(settings) } }
        val word = review.current
        if (word != null) { showReview(); command(GeminiProtocol.APP + "Wznów bez powitania i bez docinki. " + GeminiProtocol.asked(word, review.index, review.total)); return }
        lesson?.let { show(it.board(voiceReads())) }
        command(GeminiProtocol.startCommand(settings, scenario, !reset || memory.contains("KONTYNUACJA_LEKCJI"), board))
        prepare()
    }

    /** Na A1 i A2 pytania czyta hiszpański głos; wyżej całą rozmowę po hiszpańsku prowadzi Gemini. */
    private fun voiceReads() = spanishVoice && lesson?.basic == true
    private fun show(value: Board) { board = value; LessonBoard.state.value = value }
    private fun prepare() {
        val b = board ?: return
        if (!voiceReads() || b.question.isBlank() || b.review.isNotBlank()) return
        clip?.pcm?.cancel()
        clip = Clip(scope.async { render(b, speed) })
    }
    private suspend fun render(b: Board, rate: Float): ByteArray? {
        if (b.review.isNotBlank()) return pattern?.say(b.answer, rate)
        val ask = pattern?.say(b.question, rate) ?: return null
        val hint = if (b.answerShown && b.answer.isNotBlank()) pattern?.say(b.answer, rate) else null
        return ByteArray(14400) + ask + if (hint != null) ByteArray(43200) + hint else ByteArray(0)
    }
    private fun play(pcm: ByteArray) { for (from in pcm.indices step CHUNK) audio?.enqueue(pcm.copyOfRange(from, minOf(from + CHUNK, pcm.size))) }
    private suspend fun listen(slow: Boolean) {
        val b = board?.takeIf { it.question.isNotBlank() } ?: return
        dropClip(); audio?.interrupt()
        val generation = epoch
        val pcm = if (spanishVoice) runCatching { render(b.copy(answerShown = true), if (slow) .6f else speed) }.getOrNull() else null
        if (epoch != generation) return
        if (pcm != null) play(pcm) else command(GeminiProtocol.APP + "Przeczytaj ${if (slow) "bardzo powoli" else "wyraźnie"}, tylko po hiszpańsku i bez komentarza: ${if (b.review.isBlank()) b.question + " " else ""}${b.answer}")
    }
    /** Zaczyna odpytywanie ze słówek z historii i z tej rozmowy. */
    fun startReview() {
        if (!state.value.connected || lesson == null) return
        val words = WordKnowledge.reviewWords(Library(listOf(Session("live", 0, scenarioId = "daily", level = Level.A1, learning = state.value.learning)))) + bank
        if (!review.start(words, null, REVIEW_SIZE)) { mutable.update { it.copy(message = "Nie ma jeszcze z czego odpytywać. Najpierw powiedz poprawnie kilka słówek.") }; return }
        reviewTries = 0; showReview()
        command(GeminiProtocol.APP + "Uczeń chce, żebyś go odpytał. Zapowiedz to jednym krótkim zdaniem, bez docinki. " + GeminiProtocol.asked(review.current!!, review.index, review.total))
    }
    fun stopReview(settings: Settings) {
        if (!review.active) return
        val score = "Wynik: ${review.correct} z ${review.correct + review.skipped}."
        review.stop(); lesson?.let { show(it.board(voiceReads())) }
        command(GeminiProtocol.APP + "Uczeń przerwał odpytywanie. $score Bez docinki wróć do sceny. " + next(settings)); prepare()
    }
    private fun next(settings: Settings) = board?.takeIf { it.question.isNotBlank() }?.let { GeminiProtocol.asked(it, settings.level) } ?: "Zadaj pytanie z tej sceny przez ${GeminiProtocol.BOARD}."
    private fun showReview() {
        val w = review.current ?: return
        show(Board("Jak powiesz „${w.pl}”?", "", w.es, "", false, emptyList(), spanishVoice, "Odpytywanie ${review.index + 1} z ${review.total}"))
    }
    /** Następne słówko albo podsumowanie i powrót do lekcji. */
    private fun advanceReview(passed: Boolean, settings: Settings): String {
        reviewTries = 0
        val word = review.advance(passed)
        if (word != null) { showReview(); return GeminiProtocol.asked(word, review.index, review.total) }
        val score = "Koniec odpytywania. Wynik: ${review.correct} z ${review.total}. Podsumuj go jednym zdaniem i wróć do sceny. "
        review.stop(); lesson?.let { show(it.board(voiceReads())) }; prepare()
        return score + next(settings)
    }

    private fun skip(settings: Settings) {
        val word = review.current
        if (word != null) { command(GeminiProtocol.APP + "Uczeń pominął słówko. Powiedz, że „${word.pl}” to po hiszpańsku ${word.es}. Bez docinki. " + advanceReview(false, settings)); prepare(); return }
        val l = lesson ?: return
        l.skip(); show(l.board(voiceReads()))
        val b = board
        command(GeminiProtocol.APP + "Uczeń pominął pytanie. Bez docinki i bez wracania do poprzedniego. " +
            if (b == null || b.question.isBlank()) "Zadaj inne pytanie z tej sceny przez ${GeminiProtocol.BOARD}." else GeminiProtocol.asked(b, settings.level))
        prepare()
    }

    private fun content(content: JsonObject, generation: Int) {
        mutable.value = transcript.apply(state.value, content)
        if (content.flag("interrupted")) { dropClip(); answerText = ""; audio?.interrupt(); mutable.update { it.copy(phase = VoicePhase.LISTENING) } }
        answerText += content.getAsJsonObject("outputTranscription")?.str("text").orEmpty()
        content.getAsJsonObject("modelTurn")?.getAsJsonArray("parts")?.forEach { part ->
            part.asJsonObject.getAsJsonObject("inlineData")?.let { data ->
                if (!content.flag("interrupted") && data.str("mimeType").startsWith("audio/pcm")) {
                    flushJob?.cancel()
                    if (audio?.enqueue(Base64.decode(data.str("data"), Base64.DEFAULT)) != true) fail("Odtwarzanie audio nie nadąża. Spróbuj ponownie.")
                }
            }
        }
        if (content.has("inputTranscription")) dropClip()
        if (content.has("inputTranscription") && state.value.phase != VoicePhase.SPEAKING) mutable.update { it.copy(phase = VoicePhase.THINKING) }
        if (content.flag("turnComplete")) {
            state.value.transcript.lastOrNull { it.role == "user" }?.let { SpokenRoastPolicy.hear(it.text) }
            if (clip != null) flush(if (answerText.isNotBlank()) 0 else 1500, generation)
            answerText = ""
        }
    }

    /** Pytanie trafia do tej samej kolejki co głos rozmowy, więc zawsze pada po komentarzu. */
    private fun flush(wait: Long, generation: Int) {
        flushJob?.cancel()
        flushJob = scope.launch {
            delay(wait)
            val waiting = clip ?: return@launch
            val pcm = runCatching { waiting.pcm.await() }.getOrNull()
            if (epoch == generation && clip === waiting) { clip = null; if (pcm != null) play(pcm) }
        }
    }
    private fun dropClip() { flushJob?.cancel(); clip?.pcm?.cancel(); clip = null }

    private fun answerTool(fn: JsonObject, settings: Settings, scenario: String): JsonObject {
        val id = fn.str("id"); val args = fn.getAsJsonObject("args") ?: JsonObject()
        val fresh = id.isNotEmpty() && id !in cancelledTools && toolIds.add(id)
        val out = JsonObject()
        when (fn.str("name")) {
            "assess_user_turn" -> {
                val claimed = args.str("verdict").uppercase(Locale.ROOT)
                out.addProperty("saved", claimed in setOf("CORRECT", "ERROR", "UNCERTAIN"))
                if (!fresh) return result(fn, out)
                val said = state.value.transcript.lastOrNull { it.role == "user" }
                val l = lesson
                if (l == null) { GeminiProtocol.turnGuidance(settings, claimed, scenario).takeIf { it.isNotBlank() }?.let { out.addProperty("delivery_instruction", it) }; return result(fn, out) }
                if (said == null) {
                    out.addProperty("delivery_instruction", "Uczeń nic jeszcze nie powiedział. Bez docinki. Zadaj spokojnie pytanie z ekranu i czekaj.")
                    return result(fn, out)
                }
                val word = review.current
                val grade = if (word != null) Grading.review(said.text, args, word)
                    else Grading.lesson(said.text, args, args.str("proba").uppercase(Locale.ROOT) != "NIE", l.current, l.previous, TopicLessons.vocabulary(scenario))
                verdict = grade.verdict
                out.addProperty("ocena", grade.verdict)
                if (grade.verdict == "ERROR") {
                    if (!SpokenRoastPolicy.muted) laughter.error(settings, said.id, grade.verdict, !grade.tried)?.let { audio?.enqueueReference(it) }
                    mistake(settings, said, args, grade)
                }
                val notes = mutableListOf(if (grade.tried || word == null) GeminiProtocol.turnGuidance(settings, grade.verdict, scenario) else "")
                if (grade.verdict == "ERROR" && grade.correction.isNotBlank() && settings.autoCorrection && settings.personality.correction > 0) notes += "Poprawna wersja: ${grade.correction}"
                if (word != null) {
                    if (!grade.tried) notes += "Odpowiedz krótko na to, o co pyta, a potem wróć do odpytywania. " + GeminiProtocol.asked(word, review.index, review.total)
                    else if (grade.verdict == "CORRECT") { known(word, said); notes += advanceReview(true, settings) }
                    else if (++reviewTries >= 2) notes += "Nie zna tego słówka. Powiedz, że „${word.pl}” to po hiszpańsku ${word.es}, i idź dalej. " + advanceReview(false, settings)
                    else { notes.clear(); notes += "Jeszcze nie to. Daj krótką podpowiedź po polsku, np. pierwszą literę albo skojarzenie, ale nie mów całego słowa. Jedna krótka docinka jest dozwolona." ; notes += GeminiProtocol.asked(word, review.index, review.total) }
                } else if (grade.late) {
                    notes += "To poprawna, spóźniona odpowiedź na poprzednie pytanie. Nie nazywaj jej błędem i wróć do pytania z ekranu."
                } else {
                    if (grade.verdict == "CORRECT" && grade.tried) practised(scenario, said)
                    val outcome = l.judge(grade.verdict, grade.tried, said.text)
                    notes += outcome.note
                    if (outcome.moved && l.basic) {
                        show(l.board(voiceReads()))
                        if (l.current != null) { out.addProperty("na_ekranie", GeminiProtocol.asked(board!!, settings.level)); prepare() }
                        else out.addProperty("na_ekranie", "Pytania z planu się skończyły. Wymyśl własne, pasujące do rozmowy, i pokaż je przez ${GeminiProtocol.BOARD}.")
                    } else board?.let { show(it.copy(words = l.words())) }
                }
                notes.filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() }?.let { out.addProperty("delivery_instruction", it) }
            }
            GeminiProtocol.BOARD -> {
                val question = args.str("pytanie").trim().take(160)
                if (fresh && question.isNotBlank() && !review.active) {
                    show(Board(question, args.str("pytanie_pl").trim().take(160), args.str("odpowiedz").trim().take(160), args.str("odpowiedz_pl").trim().take(160),
                        settings.level == Level.A1, lesson?.words().orEmpty(), voiceReads()))
                    prepare()
                }
                out.addProperty("instrukcja", review.current?.let { GeminiProtocol.asked(it, review.index, review.total) } ?: board?.let { GeminiProtocol.asked(it, settings.level) } ?: "")
            }
            "record_learning" -> {
                // Zapisujemy tylko to, co uczeń naprawdę powiedział; błędy zapisuje ocena wypowiedzi.
                val said = state.value.transcript.lastOrNull { it.role == "user" }?.text.orEmpty()
                val term = args.str("term")
                val ok = fresh && args.str("evidence").isNotBlank() && term.isNotBlank() && when (args.str("kind")) {
                    "word", "repetition" -> verdict == "CORRECT" && !AssessmentPolicy.isLearningQuestion(said) && (AssessmentPolicy.contains(said, term) || TopicLessons.matches(said, LessonWord(term, "")))
                    "difficult_word" -> true
                    else -> false
                }
                if (ok) { val item = LearningEvent(id, args.str("kind"), args.str("term").take(150), args.str("correction").take(200), args.str("explanation").take(300), (if (args.str("kind") == "difficult_word") args.str("evidence") else said).take(300), System.currentTimeMillis())
                    mutable.update { it.copy(learning = it.learning + item) } }
                out.addProperty("saved", ok)
            }
            "complete_scenario" -> {
                val ok = fresh && args.str("evidence").isNotBlank()
                if (ok) { completionIds.add(id); mutable.update { it.copy(completed = true) } }
                out.addProperty("saved", ok)
            }
            else -> out.addProperty("saved", false)
        }
        return result(fn, out)
    }
    private fun practised(scenario: String, said: Transcript) {
        for (word in TopicLessons.demonstrated(said.text, scenario)) {
            val id = "scenario:$scenario:${said.id}:${TopicLessons.fold(word.es)}"
            if (state.value.learning.none { it.id == id }) mutable.update { it.copy(learning = it.learning + LearningEvent(id, "repetition", word.es, "",
                "Poprawna próba w scenariuszu ${Scenarios.get(scenario).title}", said.text.take(300), System.currentTimeMillis())) }
        }
    }
    private fun learned(item: LearningEvent) { if (state.value.learning.none { it.id == item.id }) mutable.update { it.copy(learning = it.learning + item) } }
    private fun known(word: LessonWord, said: Transcript) = learned(LearningEvent("quiz:${said.id}:${AssessmentPolicy.key(word.es)}", "known_word", word.es, "", word.pl, said.text.take(300)))
    private fun mistake(settings: Settings, said: Transcript, args: JsonObject, grade: Grading.Result) {
        if (!settings.autoCorrection || settings.personality.correction == 0 || grade.correction.isBlank()) return
        learned(LearningEvent("assessment:${said.id}", if (args.str("error_kind") == "PRONUNCIATION") "pronunciation" else "grammar", said.text.take(150), grade.correction.take(200), args.str("explanation").take(300), said.text.take(300)))
    }
    private fun result(fn: JsonObject, value: JsonObject) = GeminiProtocol.json("id" to fn.str("id"), "name" to fn.str("name"), "response" to value)
    private fun reply(all: List<JsonObject>) = send(GeminiProtocol.json("toolResponse" to GeminiProtocol.json("functionResponses" to all)))
    private fun send(value: JsonObject) { if (socket?.send(value.toString()) != true) fail("Nie udało się wysłać wiadomości. Spróbuj ponownie.") }

    fun command(text: String) {
        if (!state.value.connected) return
        dropClip(); audio?.interrupt(); send(GeminiProtocol.textTurn(text)); mutable.update { it.copy(phase = VoicePhase.THINKING) }
    }
    fun mute() {
        val muted = !state.value.muted; audio?.mute(muted); mutable.update { it.copy(muted = muted) }
        if (muted && state.value.connected) send(GeminiProtocol.json("realtimeInput" to GeminiProtocol.json("audioStreamEnd" to true)))
    }
    private fun fail(message: String) { close(); mutable.update { it.copy(phase = VoicePhase.ERROR, connected = false, message = message) } }
    private fun close() {
        epoch++; timeout?.cancel(); timeout = null; dropClip(); answerText = ""; playing = false
        pattern?.let { runCatching { it.close() } }; pattern = null
        socket?.cancel(); socket = null; audio?.close(); audio = null
        board = null; LessonBoard.clear()
    }
    fun stop() { close(); mutable.update { it.copy(phase = VoicePhase.IDLE, connected = false, muted = false, message = "Rozmowa zakończona.") } }

    private companion object { const val CHUNK = 96000; const val REVIEW_SIZE = 10 }
}
