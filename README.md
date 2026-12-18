# Live Subs

An Android app that shows live subtitles over any other app. It captures the audio
other apps play, transcribes it, and translates it in a floating, draggable window.

The first target is Hebrew → English. The language list in
[`SupportedLanguages`](app/src/main/java/com/audiocapture/subs/language/Language.kt)
already includes Arabic, Russian, French, Spanish and German. Any language supported by
both Whisper and ML Kit can be added with one line.

## How it works

```
other apps' audio ──► AudioPlaybackCapture (Android 10+)
                      │  16 kHz mono PCM, 100 ms frames
                      ▼
                SpeechSegmenter (energy-based voice activity detection)
                      │  one WAV segment per phrase (≤ 8 s)
                      ▼
                Transcriber ── OpenAI-compatible /audio/transcriptions (Whisper)
                      │
                      ▼
                Translator ── Google ML Kit, on-device, offline after first download
                      │
                      ▼
                SubtitleOverlay (TYPE_APPLICATION_OVERLAY window)
```

| Package | Responsibility |
|---|---|
| `capture` | Foreground service, MediaProjection + `AudioRecord`, segmentation, WAV encoding |
| `transcription` | `Transcriber` interface and the OpenAI-compatible implementation |
| `translation` | `Translator` interface and the ML Kit implementation |
| `overlay` | The floating subtitle window |
| `language` | Supported languages |
| `settings` | Persisted user configuration |

## Requirements

- Android 10 (API 29) or newer.
- An API key for a Whisper-compatible transcription service:
  - **OpenAI**: base URL `https://api.openai.com/v1`, model `whisper-1` (or `gpt-4o-transcribe`).
  - **Groq** (faster, cheaper): base URL `https://api.groq.com/openai/v1`, model `whisper-large-v3`.

## Installing on a phone

1. On the phone, while signed in to GitHub, open
   <https://github.com/shlomog12/audio-captue-subs/releases/download/latest/live-subs.apk>.
   Every push rebuilds the app and replaces this release, so the link always points to the newest build.
2. Open the downloaded `live-subs.apk`. Allow installing from unknown sources if asked.
   Builds share one signing key, so a newer APK installs as an update over the old one.
3. Open the app, enter an API key, choose the languages, and tap **Start subtitles**.
4. Grant the permissions. When Android asks what to share, choose **entire screen**.
5. Switch to any app that plays audio. Subtitles appear in the floating window.
   Drag it up or down, or close it with ✕.

## Building locally

```
./gradlew testDebugUnitTest assembleDebug
```

This needs JDK 17+ and the Android SDK (set `ANDROID_HOME` or `sdk.dir` in `local.properties`).

## Known limitations

- Android lets apps opt out of audio capture. Phone and VoIP calls
  (`USAGE_VOICE_COMMUNICATION`) can never be captured. Some streaming apps with DRM
  also block capture, and the window then shows no subtitles.
- Subtitles are generated per phrase, so they appear about 1–3 seconds after the speech.
- The voice activity threshold is fixed. Very quiet playback may not be detected.

## Possible next steps

- On-device transcription (whisper.cpp) for offline use and privacy.
- A streaming transcription API for lower latency.
- Adjustable font size, opacity and detection sensitivity.
