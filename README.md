# Sydex Speech — Android

An Android version of the meeting-recording assistant: records through your
phone's mic, transcribes on-device (free, no API key), and generates a
professional PDF (summary + full transcript) saved to your phone's
Documents folder and opened automatically.

Optional: add an OpenAI or Anthropic API key in Settings for smarter,
structured AI summaries — otherwise a built-in local summarizer is used.

---

## Why there's no .apk included

A real, installable `.apk` has to be compiled and signed with the Android
SDK — that build step needs to happen on a machine with Android Studio
installed (mine doesn't have it available). This project is a complete,
ready-to-build Android Studio project — building it is a couple of clicks.

## 1. Prerequisites

- [Android Studio](https://developer.android.com/studio) (free, any recent
  version — this project uses Android Gradle Plugin 8.3)
- An Android phone or emulator running Android 8.0 (API 26) or newer

## 2. Get the .apk without installing anything (recommended: GitHub Actions)

This project includes a ready-made GitHub Actions workflow that builds the
APK in the cloud automatically — free, and you don't install Android
Studio or anything else.

1. Create a free account at [github.com](https://github.com) if you don't have one
2. Click **+ → New repository** (top right), name it e.g. `sydex-speech`,
   set it to **Private** or Public, click **Create repository**
3. On the new repo page, click **uploading an existing file**
4. Unzip this project on your computer, then drag the *contents* of the
   `sydex-speech-android` folder (not the folder itself) into the upload
   area, and click **Commit changes**
5. Click the **Actions** tab at the top of the repo — a build will already
   be running (it starts automatically). Wait 3–5 minutes for the green
   checkmark
6. Click the finished build → scroll down to **Artifacts** →
   download **sydex-speech-apk** — that's a zip containing your `.apk`
7. Transfer the `.apk` to your Android phone (email it to yourself, Google
   Drive, USB, etc.) and tap it to install — allow "install unknown apps"
   for whichever app you use to open it, since it's not from the Play Store

## 3. Or build it yourself with Android Studio

1. Unzip this project
2. Open Android Studio → **Open** → select the `sydex-speech-android`
   folder
3. Let Gradle sync (first time: it downloads dependencies, a few minutes)
4. Either click the green **Run ▶** button to install straight to a
   connected phone/emulator, or use
   **Build → Build Bundle(s) / APK(s) → Build APK(s)** to just get the
   file — find it at `app/build/outputs/apk/debug/app-debug.apk`

For a proper release build (smaller, optimized, ready to share widely):
**Build → Generate Signed Bundle / APK**, follow the wizard to create a
signing key (one-time), and it produces a release `.apk`.

## 4. Using the app

- Tap **Start Recording** — grant microphone permission the first time
- Talk normally; a live transcript appears on screen as you go
- Tap **Stop & Generate Document** — a PDF is generated and opens
  automatically
- Files are also saved in the app's Documents folder on your phone

## 5. Adding an AI API key (optional)

Tap **Settings**, choose `openai` or `anthropic`, and paste your key. Keys
are stored encrypted on-device (`EncryptedSharedPreferences`) and are only
ever sent directly to that provider's API when generating a summary — the
audio and transcript never go anywhere else.

## Notes & limitations

- Speech recognition quality depends on your phone's built-in engine;
  some older/budget devices may fall back to requiring an internet
  connection for recognition.
- The recognizer restarts automatically to keep listening continuously,
  so very brief gaps between sentences are normal and expected.
- This is a debug-signed app by default (fine for personal use / sideloading);
  see step 3 above if you want a proper release-signed build.
