# LOCO 2.7.0

- Rozmowa, charakter, tablica z pytaniami, czerwone kolory i kula pochodzą z 2.6.0. Teraz są w pełnych źródłach projektu.
- Odpytaj mnie: do 10 poznanych słówek z historii i z bieżącej rozmowy. Odpowiedź jest ukryta, po drugiej nieudanej próbie Loco ją podaje i idzie dalej. Na końcu jest wynik i powrót do lekcji.
- Werdykt modelu sprawdza `tutor/Grading.kt`. Wyłapuje m.in. „yo quiere” i „un habitación”, a odrzuca zmyślone błędy, spóźnione odpowiedzi na poprzednie pytanie i „nie wiem” ocenione jako pomyłka.
- Śmiech przed ripostą działa od roastu 80 (w 2.6.0 od 90), raz na wypowiedź i tylko przy potwierdzonym błędzie.
- Do postępów trafiają tylko słowa, które uczeń naprawdę powiedział.
- Kula reaguje na rzeczywistą głośność głosu Loco i ucznia.
- Usunięto silnik lekcji jednego słowa z 2.3.25 i osadzony instalator 2.3.24. Są pod znacznikiem [v2.3.25-ocena](https://github.com/Maniek19-ENG/loco-spanish-ai/tree/v2.3.25-ocena).

## Sprawdzone

91 testów logiki. Na emulatorze: aktualizacja z 2.6.0 z zachowaniem klucza i historii, rozmowa i odpytywanie z podstawionym serwerem. Testy nie obejmują prawdziwej rozmowy z Gemini, hiszpańskiego głosu ani mikrofonu na telefonie.
