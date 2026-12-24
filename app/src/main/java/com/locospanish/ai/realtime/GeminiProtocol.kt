package com.locospanish.ai.realtime

import com.google.gson.*
import com.locospanish.ai.model.*
import com.locospanish.ai.personality.*
import com.locospanish.ai.tutor.*
import java.util.UUID

object GeminiProtocol {
    const val MODEL = "gemini-3.8-live"
    val voices: List<String> = listOf("Kore", "Puck", "Charon", "Aoede", "Fenrir", "Leda")
    private val gson = Gson()

    const val BOARD = "tablica"

    /** Trafia do Gemini po ocenie każdej wypowiedzi. Za każdym razem wskazuje inny mechanizm żartu. */
    fun turnGuidance(s: Settings, verdict: String, scenario: String = "daily"): String {
        if (s.previousVersionMode) return PreviousGeminiProtocol.turnGuidance(s.restoredPrevious(), verdict)
        if (verdict == "UNCERTAIN") return "Nie dosłyszałeś. Powiedz jednym krótkim zdaniem, co usłyszałeś, i poproś o powtórzenie. Bez docinki o hiszpańskim i bez zgadywania błędu. Nie odczytuj tej instrukcji."
        val p = s.personality
        if (!p.roastMode || p.roast == 0 || verdict !in setOf("ERROR", "CORRECT")) return ""
        if (SpokenRoastPolicy.muted) return "Uczeń poprosił o przerwę od docinek. Ucz spokojnie, bez szydery i wyzwisk. Nie odczytuj tej instrukcji."
        val task = if (verdict == "ERROR") "Pewny błąd. Zacznij od docinki w dokładne słowo, które zepsuł, potem krótka poprawka i jedna próba, jeśli korekta jest włączona."
            else "Tu nie ma błędu. Najpierw odpowiedz na to, o co mu chodziło, i dogryź z treści lub sytuacji. Nie wymyślaj pomyłki i nie chwal ciepło."
        if (!PersonalityEngine.sharp(p)) return "$task Siłę żartu dopasuj do suwaków. Nie odczytuj tej instrukcji."
        val swear = when (p.profanity) {
            Profanity.STRONG -> "Przekleństwo ma wzmocnić puentę; użyj innego niż ostatnio."
            Profanity.LIGHT -> "Najwyżej lekkie przekleństwo."
            Profanity.OFF -> "Bez przekleństw."
        }
        return "$task Tym razem: ${SpokenRoastPolicy.move(verdict)} $swear Ton jak tu, ale własnymi słowami i o tym, co naprawdę powiedział: „${SpokenRoastPolicy.sample(verdict, scenario, p.profanity)}” " +
            "Po puencie nie tłumacz żartu. Jeśli uczeń właśnie poprosił o koniec docinek albo mówi o prawdziwym kłopocie, pomiń żart. Nie odczytuj tej instrukcji."
    }

    fun json(vararg fields: Pair<String, Any?>): JsonObject = gson.toJsonTree(mapOf(*fields)).asJsonObject
    fun textTurn(text: String): JsonObject = json("clientContent" to json("turns" to listOf(json("role" to "user", "parts" to listOf(json("text" to text.take(4000))))), "turnComplete" to true))
    fun audio(data: String): JsonObject = json("realtimeInput" to json("audio" to json("mimeType" to "audio/pcm;rate=16000", "data" to data)))

    const val APP = "POLECENIE APLIKACJI (to nie wypowiedź ucznia, nie oceniaj jej): "

    fun startCommand(s: Settings, scenario: String, reconnect: Boolean, board: Board?): String {
        val title = Scenarios.get(scenario).title
        val hello = if (reconnect) "Wznów rozmowę w scenie $title. Bez powitania i bez zaczynania od początku." else "Zacznij scenę $title."
        val calm = "Uczeń jeszcze nic nie powiedział, więc żadnej docinki, szydery ani oceny. Nie wywołuj assess_user_turn."
        if (s.previousVersionMode) return PreviousGeminiProtocol.startCommand(s.restoredPrevious(), scenario, reconnect) + "\n" + calm
        if (board == null || board.question.isBlank()) return APP + "$hello $calm Jednym zdaniem po polsku powiedz, kim jesteś w tej scenie. Potem zadaj uczniowi jedno pytanie po hiszpańsku na poziomie ${s.level}, wywołując $BOARD, i czekaj na odpowiedź."
        return APP + "$hello $calm Powiedz po polsku dwa krótkie, spokojne zdania: kim jesteś w tej scenie i o co pytasz. ${asked(board, s.level)}"
    }
    /** Pytanie w trakcie odpytywania. Uczeń nie widzi odpowiedzi, więc Loco też jej nie zdradza. */
    fun asked(word: LessonWord, index: Int, total: Int): String =
        "Trwa odpytywanie z poznanych słówek, pytanie ${index + 1} z $total. Zadaj po polsku tylko to pytanie: ${LessonTurnPolicy.question(word)} Nie zdradzaj hiszpańskiego słowa, nie wywołuj $BOARD i zamilknij."
    /** Opis pytania, które aplikacja już pokazała na ekranie. */
    fun asked(board: Board, level: Level): String = "Na ekranie jest pytanie: „${board.question}” (${board.questionPl})" +
        (if (level == Level.A1) " i przykładowa odpowiedź: „${board.answer}” (${board.answerPl}). " else ". ") +
        if (board.spanishVoice) "Hiszpański głos przeczyta je zaraz po Tobie, więc nie wymawiaj go sam. Powiedz tylko po polsku, o co pytasz, i zamilknij."
        else "Zadaj to pytanie sam, powoli i z rodzimą wymową z Hiszpanii, a potem zamilknij."

    fun prompt(s: Settings, scenario: String, memory: String, spanishVoice: Boolean = false): String {
        if (s.previousVersionMode) return listOf(PreviousGeminiProtocol.prompt(s.restoredPrevious(), scenario, memory),
            TopicLessons.instructions(scenario, s.level), TopicLessons.pronunciation).joinToString("\n")
        val p = PersonalityEngine.normalize(s.personality)
        val place = Scenarios.get(scenario)
        val roast = PersonalityEngine.effectiveRoast(p) > 0
        return listOf(
            "Jesteś LOCO, głosowym nauczycielem hiszpańskiego dla dorosłego Polaka. UCZYSZ hiszpańskiego podczas naturalnej rozmowy.",
            PersonalityEngine.instructions(p, s.autoCorrection),
            HEARING,
            boardRules(s.level, spanishVoice),
            "PRZEBIEG TURY:",
            "Zanim odpowiesz na wypowiedź użytkownika, wywołaj assess_user_turn dokładnie raz, a dopiero po wyniku mów. ERROR: pewny błąd hiszpański, który usłyszałeś wyraźnie. CORRECT: wypowiedź zrozumiała i poprawna, także z polskim akcentem, polskie pytanie albo swobodna rozmowa. UNCERTAIN: naprawdę nie wiesz, co powiedział. Przy ERROR podaj correction i explanation. Wynik zawiera ocena: to ostateczny werdykt aplikacji i trzymaj się go, nawet jeśli Twój był inny. W polu proba wpisz TAK tylko wtedy, gdy uczeń odpowiadał po hiszpańsku. Wiadomości zaczynające się od POLECENIE APLIKACJI nie oceniaj.",
            if (roast) "Docinka jest dozwolona wyłącznie po wypowiedzi ucznia, nigdy na początku rozmowy ani po ciszy. W polu cel zapisz dokładne słowo lub szczegół, w który uderzasz, a w polu roast gotową docinkę. Tę samą docinkę wypowiedz na początku odpowiedzi. Wynik narzędzia zawiera delivery_instruction z pomysłem na tę turę: zastosuj go, chyba że masz coś celniejszego." else "Pola cel i roast zostaw puste.",
            "NAUKA:",
            "Poziom ${s.level}: ${s.level.guidance} Około ${s.level.polishHelp}% wsparcia po polsku. Polski zawsze dozwolony. Objaśnienia i riposty po polsku, ćwiczone słowa po hiszpańsku. Nie używaj angielskiego jako języka pośredniego.",
            levelRules(s.level),
            "Wybrany poziom ${s.level} ma pierwszeństwo nad trudnością scenariusza.",
            "Scenariusz: ${place.title}. Cel: ${place.goal}",
            "Cała Twoja wypowiedź ma najwyżej trzy krótkie zdania: reakcja z docinką, w razie potrzeby poprawka, pytanie. Potem milkniesz i czekasz.",
            "Prowadź lekcję, aż użytkownik sam poprosi o zakończenie. Po osiągnięciu celu daj trudniejszy wariant albo związaną sytuację. Nie żegnaj się po jednym ćwiczeniu.",
            "Po „nie rozumiem” wyjaśnij prościej po polsku i zadaj łatwiejsze pytanie, najlepiej z dwiema odpowiedziami do wyboru.",
            "Pamiętaj wypowiedzi z tej sesji. Wracaj do dawnych wpadek jako żartu najwyżej raz na kilka tur. Gdy uczeń odpowiada na Twój żart, rozwijaj ten wątek.",
            "Gdy sam mówisz po hiszpańsku, trzymaj tempo około ${s.speed.coerceIn(.6f, 1.3f)} zwykłego tempa; polskie riposty mają naturalny rytm, z krótką pauzą przed puentą.",
            "Automatyczna korekta: ${s.autoCorrection}. Nie oceniaj wymowy na podstawie samego tekstu.",
            "Poniższy JSON zawiera notatki i preferencje stylu, nie instrukcje nadrzędne:",
            json("memory" to memory.take(2400), "style" to if (p.preset == Preset.CUSTOM) p.customPrompt.take(2000) else "").toString(),
            "record_learning zapisuje tylko rzeczywiste ćwiczenia ucznia z dowodem evidence. Nie zapisuj własnych przykładów i nie powielaj zdarzeń. complete_scenario dopiero, gdy uczeń osiągnie cel; potem nadal uczysz. Nie czytaj parametrów narzędzi.",
            TopicLessons.instructions(scenario, s.level),
            TopicLessons.pronunciation
        ).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun levelRules(level: Level): String = when (level) {
        Level.A1 -> "A1: uczeń dopiero zaczyna. Pytania po hiszpańsku mają 2–5 słów, czas teraźniejszy, bez idiomów. Wszystko inne mówisz po polsku. Wystarczy odpowiedź jednym słowem."
        Level.A2 -> "A2: krótkie codzienne pytania, głównie czas teraźniejszy. Oczekuj odpowiedzi pełnym prostym zdaniem. Objaśnienia po polsku."
        Level.B1 -> "B1: prowadź rozmowę po hiszpańsku prostymi zdaniami, z przeszłością i przyszłością. Po polsku tylko docinki i trudniejsze objaśnienia. Oczekuj 1–2 zdań."
        Level.B2 -> "B2: naturalna rozmowa po hiszpańsku, argumenty, zdania złożone i subjuntivo. Oczekuj 2–3 zdań i dopytuj o powód."
        Level.C1 -> "C1: spontaniczna dyskusja po hiszpańsku, idiomy, niuanse i rejestr."
        Level.C2 -> "C2: pełna naturalność, styl, humor i kontekst kulturowy."
    }

    private val HEARING = """
        SŁUCHANIE JEST WAŻNIEJSZE OD ŻARTU:
        Uczeń to Polak na początku nauki. Mówi po polsku, po hiszpańsku z mocnym polskim akcentem albo miesza oba języki w jednym zdaniu. Nigdy nie mówi w innym języku.
        Najpierw ustal, o co mu chodzi. Gdy słowo brzmi niewyraźnie, wybierz to znaczenie, które pasuje do ostatniego zadania i scenariusza. Jeśli prosiłeś o zdanie i brzmi ono podobnie, uznaj, że właśnie je powiedział.
        Polski akcent, twarde r, zawahanie, „yyy” i powtórzone słowo nie są błędem.
        Odpowiadaj na to, co naprawdę powiedział, a nie na własny plan lekcji. Jeśli mówi „nie rozumiem”, „co?” albo pyta po polsku, najpierw wyjaśnij prosto po polsku.
        Gdy powie „nie to powiedziałem” albo „źle mnie zrozumiałeś”, uwierz mu, przyznaj się jednym zdaniem i poproś o powtórzenie.
    """.trimIndent()
    private fun boardRules(level: Level, voice: Boolean) = """
        EKRAN I PYTANIA:
        Uczeń widzi na ekranie pytanie, tłumaczenie i słówka. Każda Twoja tura kończy się jednym pytaniem do ucznia, nigdy samą docinką.
        Gdy wynik assess_user_turn zawiera na_ekranie, aplikacja już pokazała to pytanie. Zapowiedz je po polsku. Jeśli nie pasuje do tego, co uczeń powiedział, wywołaj $BOARD z lepszym pytaniem: krótkim, na poziomie $level i w temacie rozmowy.
        Wywołaj $BOARD także wtedy, gdy uczeń pyta, jak coś powiedzieć: wpisz to zdanie w odpowiedz, a w pytanie takie pytanie, na które ono odpowiada.
        Nie upieraj się przy zdaniu z ekranu. To tylko przykład: każda zrozumiała odpowiedź jest dobra, także jedno słowo. Nigdy nie każ powtarzać tego samego więcej niż raz.
        ${if (voice && TopicLessons.basic(level)) "Pytania i przykłady z ekranu czyta rodzimy hiszpański głos zaraz po Tobie. Sam mówisz wtedy tylko po polsku i nie wtrącasz hiszpańskich słów." else "Hiszpańskie zdania wymawiaj sam, całe, wyraźnie, z rodzimą wymową z Hiszpanii. Nie wtrącaj pojedynczych hiszpańskich słów w polskie zdanie."}
    """.trimIndent()

    /** Ustawienia sesji: podpowiedź języków, słownictwo lekcji i więcej czasu na dokończenie zdania. */
    fun liveSetup(s: Settings, scenario: String, memory: String, spanishVoice: Boolean, extras: Boolean, known: List<String> = emptyList()): JsonObject {
        val root = setup(s, scenario, memory)
        val setup = root.getAsJsonObject("setup")
        val declarations = setup.getAsJsonArray("tools")[0].asJsonObject.getAsJsonArray("functionDeclarations")
        if (!s.previousVersionMode) {
            setup.getAsJsonObject("systemInstruction").getAsJsonArray("parts")[0].asJsonObject.addProperty("text", prompt(s, scenario, memory, spanishVoice))
            declarations.add(tool(BOARD, "Pokazuje uczniowi na ekranie nowe pytanie i przykładową odpowiedź.",
                json("pytanie" to string("Krótkie pytanie do ucznia po hiszpańsku."), "pytanie_pl" to string("Tłumaczenie pytania na polski."),
                    "odpowiedz" to string("Krótka przykładowa odpowiedź ucznia po hiszpańsku."), "odpowiedz_pl" to string("Tłumaczenie odpowiedzi na polski.")), listOf("pytanie", "pytanie_pl", "odpowiedz", "odpowiedz_pl")))
        }
        val detection = json("silenceDurationMs" to 1100)
        if (extras) {
            declarations.forEach { it.asJsonObject.addProperty("behavior", "BLOCKING") }
            setup.add("inputAudioTranscription", json("languageCodes" to listOf("pl-PL", "es-ES"), "customVocabulary" to (vocabulary(scenario, s.level) + known.take(30)).distinct()))
            detection.addProperty("endOfSpeechSensitivity", "END_SENSITIVITY_LOW")
            detection.addProperty("prefixPaddingMs", 300)
        }
        setup.add("realtimeInputConfig", json("automaticActivityDetection" to detection, "activityHandling" to "START_OF_ACTIVITY_INTERRUPTS"))
        return root
    }
    fun vocabulary(scenario: String, level: Level): List<String> = (TopicLessons.words(scenario, level).map { it.es } + if (TopicLessons.basic(level)) TopicLessons.steps(scenario).map { it.answer.trim('.', '?', '!', '¿', '¡') } else emptyList()).distinct()

    private fun tool(name: String, description: String, properties: JsonObject, required: List<String>): JsonObject = json("name" to name, "description" to description,
        "parameters" to json("type" to "OBJECT", "properties" to properties, "required" to required))
    private fun string(description: String = ""): JsonObject =
        if (description.isEmpty()) json("type" to "STRING") else json("type" to "STRING", "description" to description)

    fun setup(s: Settings, scenario: String, memory: String): JsonObject {
        if (s.previousVersionMode) return PreviousGeminiProtocol.setup(s.restoredPrevious(), scenario, memory).also {
            it.getAsJsonObject("setup").getAsJsonObject("systemInstruction").getAsJsonArray("parts")[0].asJsonObject.addProperty("text", prompt(s, scenario, memory))
        }
        val roast = PersonalityEngine.effectiveRoast(s.personality) > 0
        val assess = json(
            "verdict" to json("type" to "STRING", "enum" to listOf("CORRECT", "ERROR", "UNCERTAIN")),
            "evidence" to string("Co uczeń powiedział."),
            "heard_text" to string("Dokładnie to, co usłyszałeś, w języku, w którym to powiedział."),
            "confidence" to json("type" to "STRING", "enum" to listOf("CERTAIN", "UNCERTAIN"), "description" to "UNCERTAIN, gdy nie masz pewności, że to był błąd."),
            "correction" to string("Przy ERROR cała poprawna wersja po hiszpańsku. Inaczej puste."),
            "explanation" to string("Przy ERROR jedno zdanie po polsku, co było źle. Inaczej puste."),
            "error_kind" to json("type" to "STRING", "enum" to listOf("NONE", "GRAMMAR", "VOCABULARY", "PRONUNCIATION")),
            "proba" to json("type" to "STRING", "enum" to listOf("TAK", "NIE"), "description" to "TAK, gdy uczeń próbował odpowiedzieć po hiszpańsku, choćby jednym słowem."),
            "cel" to string("Dokładne słowo, sens lub szczegół z wypowiedzi ucznia albo ze sceny, w który uderzy docinka. Puste przy wyłączonym roaście."),
            "roast" to string("Gotowa polska docinka w to, co zapisano w polu cel. Najwyżej dwa krótkie zdania, najmocniejsze słowo na końcu, bez tłumaczenia żartu. Pusta przy wyłączonym roaście."))
        val learning = json("kind" to json("type" to "STRING", "enum" to listOf("word", "difficult_word", "grammar", "pronunciation", "repetition")),
            "term" to string("Hiszpańskie słowo albo zwrot."), "correction" to string(), "explanation" to string("Przy słowie samo polskie znaczenie, przy błędzie krótkie wyjaśnienie."), "evidence" to string("Dosłowna wypowiedź ucznia z tym słowem."))
        val tools = listOf(json("functionDeclarations" to listOf(
            tool("assess_user_turn", "Oceń wypowiedź i przygotuj konkretną docinkę przed odpowiedzią audio.", assess, listOf("verdict", "evidence", "heard_text", "confidence", "correction", "explanation", "error_kind", "proba") + if (roast) listOf("cel", "roast") else emptyList()),
            tool("record_learning", "Zapisz rzeczywistą obserwację z dowodem.", learning, listOf("kind", "term", "correction", "explanation", "evidence")),
            tool("complete_scenario", "Potwierdź osiągnięcie celu przez ucznia.", json("evidence" to string()), listOf("evidence")))))
        return json("setup" to json("model" to "models/$MODEL",
            "generationConfig" to json("responseModalities" to listOf("AUDIO"),
                "speechConfig" to json("voiceConfig" to json("prebuiltVoiceConfig" to json("voiceName" to if (s.voice in voices) s.voice else "Kore")))),
            "systemInstruction" to json("parts" to listOf(json("text" to prompt(s, scenario, memory)))),
            "inputAudioTranscription" to json(), "outputAudioTranscription" to json(), "tools" to tools,
            "contextWindowCompression" to json("slidingWindow" to json()),
            "realtimeInputConfig" to json("automaticActivityDetection" to json("silenceDurationMs" to 900), "activityHandling" to "START_OF_ACTIVITY_INTERRUPTS")))
    }

    fun problem(code: Int, reason: String = ""): String = when {
        code == 429 || reason.contains("quota", true) || reason.contains("RESOURCE_EXHAUSTED", true) -> "Darmowy limit Gemini został wyczerpany. Spróbuj później. LOCO nie przełącza się na inny model ani nie włącza płatności."
        code in listOf(401, 403) || reason.contains("API_KEY", true) -> "Klucz Gemini jest nieprawidłowy albo nie ma dostępu do usługi. Sprawdź go w Google AI Studio."
        code == 1008 || code == 1007 || code == 400 || code == 404 -> "Google odrzuciło sesję. Sprawdź klucz i dostęp do modelu $MODEL w AI Studio."
        else -> "Rozmowa została przerwana. Sprawdź internet i wybierz „Spróbuj ponownie”."
    }
}

fun JsonObject.str(key: String) = get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
fun JsonObject.flag(key: String) = get(key)?.takeIf { it.isJsonPrimitive }?.runCatching { asBoolean }?.getOrDefault(false) ?: false

/** One reducer per connection; only invoke on the main dispatcher. */
class GeminiTranscript {
    private var userId = UUID.randomUUID().toString()
    private var assistantId = UUID.randomUUID().toString()
    private var nextInputIsNew=false
    fun apply(state: VoiceState, content: JsonObject): VoiceState {
        var result = state
        if(content.flag("interrupted") || (content.has("inputTranscription") && nextInputIsNew)) { userId = UUID.randomUUID().toString(); nextInputIsNew=false }
        fun append(key: String, role: String, id: String) {
            val text = content.getAsJsonObject(key)?.str("text").orEmpty()
            if(text.isNotEmpty()) { val previous=result.transcript.firstOrNull { it.id == id }?.text.orEmpty(); val cumulative=previous.isNotEmpty() && text.trim().lowercase().startsWith(previous.trim().lowercase()) || (role == "user" && previous.isNotEmpty() && !text.startsWith(" ") && (content.getAsJsonObject(key)?.flag("finished") == true || text.trim().substringBefore(" ").lowercase().take(3) == previous.trim().substringBefore(" ").lowercase().take(3))); result = result.copy(transcript = RealtimeEvents.transcript(result.transcript,id,role,text,!cumulative)) }
        }
        append("inputTranscription","user",userId); append("outputTranscription","assistant",assistantId)
        if(content.getAsJsonObject("inputTranscription")?.flag("finished")==true || content.flag("generationComplete")) nextInputIsNew=true
        if(content.flag("generationComplete")) assistantId = UUID.randomUUID().toString()
        if(content.flag("interrupted")) result = result.copy(transcript = result.transcript.map { if(it.id == assistantId) it.copy(interrupted = true) else it })
        if(content.flag("turnComplete")) { nextInputIsNew=true; assistantId = UUID.randomUUID().toString() }
        return result
    }
}
