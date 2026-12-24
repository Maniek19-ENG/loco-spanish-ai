# LOCO 2.6.0, kula jak w Ultronie

Wydanie z 24 grudnia 2026. Instalator jest w wydaniu [v2.6.0-ultron](https://github.com/Maniek19-ENG/loco-spanish-ai/releases/tag/v2.6.0-ultron).

## Co się zmieniło

- Loco zaczyna od pytania i nie docina, dopóki uczeń się nie odezwie.
- Zrozumiała odpowiedź innymi słowami przechodzi dalej. Po dwóch nieudanych próbach pytanie się zmienia, można je też pominąć.
- 18 scenariuszy ma po 6 własnych pytań ze słówkami. Od B1 dochodzą trudniejsze zwroty.
- Na ekranie rozmowy widać pytanie, podpowiedź i słówka z tłumaczeniem.
- Jasne litery na ciemnym tle, czerwone przyciski i menu.
- Nowa kula: chmura cząstek z siecią neuronów i pierścieniami, wzorowana na OpenUltron.

## Skąd jest ten kod

To osobna linia, a nie następca 2.3.25 z gałęzi main. Podstawą był instalator 2.3.0, a poprawki z wersji 2.3.8-2.3.25 nie są tu przeniesione. Nie ma tu pełnych źródeł aplikacji: katalog `new/src` zawiera klasy, które zastąpiły te z instalatora 2.3.0, `new/stub` pomocnicze atrapy do kompilacji, `new/test` testy, a `tool` narzędzia do składania APK. Do zbudowania potrzebne są jeszcze Android SDK, kompilator Kotlin, biblioteki i rozpakowany instalator 2.3.0, których w tym katalogu nie ma.

Aplikacja ma nazwę pakietu `com.locospanish.v2` i własny podpis, więc instaluje się obok wersji 2.3.x. Aktualizuje 2.4.0 i 2.5.0. Klucz podpisu nie należy do repozytorium, a hasło skrypt `apk.sh` bierze ze zmiennej `LOCO_KS_PASS`.

## Co sprawdzono

Przeszły 23 testy logiki. Na emulatorze Androida sprawdzono aktualizację z 2.5.0, wszystkie zakładki i rozmowę z podstawionym serwerem. Prawdziwej rozmowy z Gemini i hiszpańskiego głosu na telefonie nie sprawdzono w tych testach.

SHA-256 instalatora: `badc47feb47eaeb336a1171c27ff47a76caa1c282df4f30d0c8dc3d9da94f28c`
