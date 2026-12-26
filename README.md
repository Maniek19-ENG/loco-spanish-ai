# LOCO, a Spanish tutor you talk to

An Android app for learning Spanish by speaking. You talk, the tutor answers out
loud, and it stops as soon as you interrupt. Explanations are in Polish, because I
wrote it for myself. The tutor's tone goes from calm to rude.

Version 2.7.0, Android 8.0 or newer. [Polish README](docs/README-PL.md).

## What it does

- 18 scenarios, levels A1 to C2, and a record of the words you have actually said
- a quiz of up to 10 words you already know, with the answer hidden until the second miss
- speech in both directions through the Gemini Live API, with your own API key

## How it is built

| Folder | Job |
|---|---|
| `realtime/` | WebSocket to Gemini Live, tool calls, vocabulary loading |
| `voice/` | microphone at 16 kHz PCM, playback at 24 kHz, choice of audio device |
| `tutor/` | picks words, checks answers, runs the quiz |
| `data/` | settings, history and the encrypted API key |
| `ui/` | Jetpack Compose screens and the view model |

The model's verdict is not trusted on its own. `tutor/Grading.kt` checks it: it
catches mistakes such as "yo quiere" and "un habitación", and throws out invented
mistakes and late answers to the previous question.

The API key is encrypted with AES-GCM, with the key held in the Android Keystore.

## What has been tested

- 91 logic tests for version 2.7.0
- on an emulator: upgrade from 2.6.0 with the key and history kept, then a
  conversation and a quiz against a stand-in server

The tests do not cover a live conversation with Gemini, the Spanish voice or a
phone's microphone.

## Install

Download [LOCO-2.7.0.apk](archives/LOCO-2.7.0.apk) and install it over the older
version. Your key and progress stay.

## Build

JDK 21 and Android SDK 37:

```sh
./gradlew testDebugUnitTest lintRelease assembleDebug
```

A release build that updates an existing install needs the private signing key,
which is not in this repository. The rest of the documentation is in Polish, in
[docs](docs).

## License

MIT, see [LICENSE](LICENSE).
