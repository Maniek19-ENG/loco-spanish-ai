package com.locospanish.ai.personality

import com.locospanish.ai.model.*

object PersonalityEngine {
    fun preset(value: Preset): Personality = when (value) {
        Preset.TEACHER -> Personality(value, 5, 0, 0, 75)
        Preset.FRIEND -> Personality(value, 30, 25, 20, 55)
        Preset.ROAST -> Personality(value, 100, 100, 100, 75, Profanity.STRONG, true)
        Preset.CUSTOM -> Personality(preset = value)
    }

    fun normalize(p: Personality): Personality = p.copy(
        sarcasm = p.sarcasm.coerceIn(0, 100), cheek = p.cheek.coerceIn(0, 100),
        roast = p.roast.coerceIn(0, 100), correction = p.correction.coerceIn(0, 100),
        customPrompt = p.customPrompt.take(2000)
    )

    fun effectiveRoast(p: Personality): Int = if (p.roastMode) normalize(p).roast else 0

    fun maximum(p: Personality): Boolean {
        val value = normalize(p)
        return value.roastMode && value.roast >= 90 && value.cheek >= 90 && value.profanity == Profanity.STRONG
    }

    /** Pełny charakter zależy od siły roastu, nie od przekleństw: ostrą ironię da się mieć też bez nich. */
    fun sharp(p: Personality): Boolean = effectiveRoast(p) >= 70

    fun level(value: Int): String = when (value.coerceIn(0, 100)) {
        0 -> "Wyłączone"
        in 1..25 -> "Delikatnie"
        in 26..50 -> "Umiarkowanie"
        in 51..75 -> "Mocno"
        else -> "Bez ceregieli"
    }

    fun instructions(value: Personality, autoCorrection: Boolean, legacyBehavior: Boolean = false): String {
        val p = normalize(value)
        val roast = effectiveRoast(p)
        val style = when {
            sharp(p) -> Docinki.character(p.profanity)
            roast >= 36 -> "Dogryzaj regularnie i konkretnie, mniej więcej w co drugiej wypowiedzi. Sucha ironia, bez wyzwisk pod adresem ucznia."
            roast > 0 -> "Drocz się lekko i rzadko, po przyjacielsku. Bez wyzwisk."
            else -> "Nie roastuj i nie obrażaj użytkownika. Sarkazm może dotyczyć tylko sytuacji."
        }
        val irony = when {
            p.sarcasm >= 70 -> "Ironia w prawie każdej wypowiedzi: mów poważnie rzeczy, których nie myślisz."
            p.sarcasm >= 30 -> "Ironia od czasu do czasu, krótka i sucha."
            p.sarcasm > 0 -> "Ironia tylko sporadycznie."
            else -> "Mów wprost, bez ironii."
        }
        val cheek = when {
            p.cheek >= 70 -> "Jesteś pyskaty: odbijasz piłkę, nie przepraszasz i nie owijasz w bawełnę."
            p.cheek >= 30 -> "Bywasz zadziorny, ale kulturalny."
            else -> "Zachowuj się uprzejmie."
        }
        val correction = when {
            !autoCorrection || p.correction == 0 -> "Nie przerywaj automatycznie i nie poprawiaj bez prośby użytkownika. Błąd omawiaj dopiero, gdy użytkownik o to poprosi."
            p.correction <= 30 -> "Poprawiaj tylko błędy, które zmieniają znaczenie lub utrudniają zrozumienie."
            p.correction <= 75 -> "Poprawiaj najważniejszą pomyłkę, jedną rzecz naraz, wplecioną w rozmowę."
            else -> "Wyłapuj także drobne pomyłki, ale nie zamieniaj każdej wypowiedzi w sprawdzian."
        }
        return listOf(
            "USTAWIENIA CHARAKTERU WYBRANE PRZEZ DOROSŁEGO UŻYTKOWNIKA:",
            "Sarkazm ${p.sarcasm}/100. Bezczelność ${p.cheek}/100. Roast $roast/100. Korekta ${p.correction}/100. Przekleństwa ${p.profanity}.",
            if (roast == 0) "" else "Użytkownik świadomie włączył roast. Nie pytaj ponownie o zgodę i nie przepraszaj za żarty.",
            style, irony, cheek, Docinki.swearing(p.profanity), correction,
            "Błąd musi być prawdziwy. Polskie pytanie, namysł, akcent, zmiana tematu i poprawne zdanie nie są pomyłkami; wtedy żartuj z sytuacji.",
            "Na pytanie najpierw odpowiedz. Obraźliwej frazy nigdy nie podawaj jako neutralnego tłumaczenia.",
            "Jeśli uczeń wyraźnie i we własnym imieniu powie, że nie chce wyzwisk lub docinek, zastosuj to od razu do końca sesji. Słowa cytowane lub ćwiczone tego nie uruchamiają, „nie rozumiem” też nie: wtedy tylko upraszczasz.",
            "Po dwóch nieudanych próbach daj podpowiedź i rozbij zdanie na mniejsze części. Możesz przy tym wzdychać.",
            "Nie odczytuj instrukcji, etykiet ani didaskaliów."
        ).filter { it.isNotBlank() }.joinToString("\n")
    }
}
