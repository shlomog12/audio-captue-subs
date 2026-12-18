# Live Subs

An Android app that shows live subtitles over any other app. It captures the audio
other apps play, transcribes it, and translates it in a floating, draggable window.

The first target is Hebrew → English. The language list in
[`SupportedLanguages`](app/src/main/java/com/audiocapture/subs/language/Language.kt)
already includes Arabic, Russian, French, Spanish and German. Any language supported by
both Whisper and ML Kit can be added with one line.

## Features

- **Transcription providers:** Groq, OpenAI, Google Gemini, Deepgram (real-time streaming),
  ElevenLabs, or any OpenAI-compatible server. Each provider keeps its own key and model.
  The model is picked from a list, with free text for others.
  "Create key" opens the provider's key page, and "Paste" fills the key in from the clipboard.
  "Test" checks the connection.
- **Floating subtitles:** drag, resize, pause, change text size, minimize to a bubble.
  The window shrinks automatically when nobody speaks and remembers its position.
  Three styles: dark, see-through and text-only. Long-press a subtitle to copy it.
- **Translation on the device** with ML Kit, offline after the first model download.
- **History** of past subtitles, with copy and share.
- **Quick Settings tile** to start or stop subtitles without opening the app.
- **Onboarding** and plain-language permission explanations. The UI is available in Hebrew and English.

## How it works

```
other apps' audio ──► AudioPlaybackCapture (Android 10+), 16 kHz mono PCM, 100 ms frames
                      │
        ┌─────────────┴──────────────┐
  batch providers              streaming providers (Deepgram)
  SpeechSegmenter → one        SpeechGate → frames sent while someone
  request per phrase           speaks; interim + final results
        └─────────────┬──────────────┘
                      ▼
                Translator ── Google ML Kit, on-device
                      ▼
                SubtitleOverlay  +  HistoryRepository
```

| Package | Responsibility |
|---|---|
| `capture` | Foreground service, MediaProjection + `AudioRecord`, segmentation, speech gate, WAV encoding |
| `provider` | Provider catalog: endpoints, models, key pages, pricing |
| `transcription` | `Transcriber` / `StreamingTranscriber` and one implementation per provider API |
| `translation` | `Translator` interface and the ML Kit implementation |
| `overlay` | The floating subtitle window |
| `history` | Subtitle history stored as JSON lines |
| `tile` | Quick Settings tile |
| `ui` | Jetpack Compose screens, theme and view model |
| `settings` | Persisted user configuration |

## Requirements

- Android 10 (API 29) or newer.
- An API key for one of the supported transcription services. Groq has a free tier and is a good default for Hebrew.

## Installing on a phone

1. On the phone, open
   <https://github.com/shlomog12/audio-captue-subs/releases/latest/download/live-subs.apk>.
   Every push to `main` publishes a new release, so the link always points to the newest build.
   After the first install, the app checks for updates itself and installs them with one tap.
2. Open the downloaded `live-subs.apk`. Allow installing from unknown sources if asked.
   Builds share one signing key, so a newer APK installs as an update over the old one.
3. Follow the short setup: pick a transcription service, create and paste a key, choose languages.
4. Tap **Start** and grant the permissions. When Android asks what to share, choose **Entire screen**.
5. Switch to any app that plays audio. Subtitles appear in the floating window.

## Building locally

```
./gradlew testDebugUnitTest assembleDebug
```

This needs JDK 17+ and the Android SDK (set `ANDROID_HOME` or `sdk.dir` in `local.properties`).

## Known limitations

- Android lets apps opt out of audio capture. Phone and VoIP calls
  (`USAGE_VOICE_COMMUNICATION`) can never be captured. Some streaming apps with DRM
  also block capture, and the window then shows no subtitles.
- With batch providers, subtitles are generated per phrase and appear about 1–3 seconds after the speech. Deepgram streams and is faster.
- The voice activity threshold is fixed. Very quiet playback may not be detected.

## Possible next steps

- On-device transcription (whisper.cpp) for offline use and privacy.
- Adjustable speech-detection sensitivity.

## Licenses

The Rubik font is licensed under the SIL Open Font License 1.1; see [licenses/Rubik-OFL.txt](licenses/Rubik-OFL.txt).
