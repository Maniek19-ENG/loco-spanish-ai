# LOCO Spanish AI

Głosowa nauka hiszpańskiego na Androidzie: polskie objaśnienia, scenariusze, poziomy A1–C2, zapis poznanych słów i regulowany charakter nauczyciela — od spokojnego do ostrego roastu.

**Aktualny kod: 2.7.0 · Android 8.0+**

Wersja 2.7.0 łączy rozmowę i wygląd z 2.6.0 z odpytywaniem i poprawkami oceniania z 2.3.25. Szczegóły: [docs/ZMIANY-2.7.0.md](docs/ZMIANY-2.7.0.md).

Instalator: [LOCO-2.7.0.apk](archives/LOCO-2.7.0.apk). Zainstaluj go na wcześniejszą wersję bez odinstalowywania, wtedy klucz i postępy zostają.

Pakiet to `com.locospanish.v2`, więc aplikacja aktualizuje wersje 2.4.0-2.6.0, a wersja 2.3.x zostaje na telefonie osobno. Kod 2.3.25 jest pod znacznikiem [v2.3.25-ocena](https://github.com/Maniek19-ENG/loco-spanish-ai/tree/v2.3.25-ocena).

## Otwórz projekt w innym AI

Przekaż AI adres tego repozytorium lub sklonuj je:

```sh
git clone https://github.com/Maniek19-ENG/loco-spanish-ai.git
```

**Punkt startowy: [ZACZNIJ_TUTAJ.md](ZACZNIJ_TUTAJ.md).** Zawiera wymagania użytkownika, stan projektu, konkretne zgłoszenia oraz miejsca wymagające dalszego sprawdzenia. [AGENTS.md](AGENTS.md) opisuje zasady pracy, [reports/STATUS.md](reports/STATUS.md) — faktyczny zakres testów, a [docs/BUDOWANIE.md](docs/BUDOWANIE.md) — budowanie i konfigurację podpisu.

Proponowane polecenie dla AI: „Przeczytaj AGENTS.md, ZACZNIJ_TUTAJ.md i reports/STATUS.md. Naprawiaj ten projekt, zachowując postępy, zasoby i oryginalne instalatory. Przed uznaniem wydania za gotowe sprawdź rzeczywistą rozmowę z Gemini. Nie zastępuj tej weryfikacji samymi testami z atrapą serwera.”

## Co jest w repozytorium

| Ścieżka | Zawartość |
| --- | --- |
| `app/src/main/` | Kod aplikacji i komplet zasobów, w tym nagranie śmiechu. |
| `app/src/test/`, `app/src/androidTest/` | Testy oceniania, lekcji, scenariuszy, ustawień, ekranu, audio i postępów. |
| `gradle/`, `gradlew`, `gradlew.bat` | Gradle Wrapper i pliki potrzebne do budowania projektu. |
| `references/` | Oryginalne APK 2.3.8 i 2.3.16, nagranie oraz materiał porównawczy z 2.3.8. |
| `reports/`, `docs/` | Wyniki kontroli, opis napraw i ograniczenia weryfikacji. |
| `archives/` | Instalatory zachowane z wcześniejszej publikacji. |

Katalogi kompilacji, pamięć Gradle, ustawienia konkretnego komputera, klucz Gemini i prywatny klucz podpisu nie należą do repozytorium. Do aktualizowania istniejącej instalacji potrzebny jest dotychczasowy podpis; instrukcja użycia prywatnego pliku konfiguracyjnego jest w dokumentacji budowania.

## Budowanie

JDK 21 i Android SDK 37. Otwórz katalog w Android Studio albo uruchom:

```powershell
.\gradlew.bat testDebugUnitTest lintRelease assembleDebug assembleAndroidTest
```

Na Linux/macOS użyj `./gradlew`. APK debug pojawi się w `app/build/outputs/apk/debug/`. Wydanie release aktualizujące dotychczasową instalację wymaga prywatnej konfiguracji podpisu opisanej w [instrukcji budowania](docs/BUDOWANIE.md).
