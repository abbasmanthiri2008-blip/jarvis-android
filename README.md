# Jarvis — Personal AI Agent for Abbas (Android, Version 1.1)

Native Android (Kotlin + Jetpack Compose + Material 3) personal AI agent built with **on-device open-source models (Google AI Edge LiteRT-LM)** AND **Gemini through Firebase AI Logic** with **App Check**, featuring:

- **Local Open-Source Models (100% Offline, No Login Needed)**:
  - Runs on-device via **Google AI Edge LiteRT-LM** (`com.google.ai.edge.litertlm:litertlm-android:0.16.1`) with CPU/GPU backend selector and automatic CPU fallback
  - Built-in one-tap Apache 2.0 downloads from Hugging Face (`litert-community`):
    - **Qwen3 0.6B** (~585 MB, 4GB+ RAM)
    - **Qwen3 1.7B** (~932 MB, 6GB+ RAM, Recommended)
    - **Qwen2.5 1.5B Instruct Q8** (~1.49 GB, 6GB+ RAM)
  - Also supports importing custom **`.litertlm`** models from phone storage
  - Engine mode switcher: **Auto** / **Local (Offline)** / **Gemini Cloud**
- **Interactive Speaking Avatar (`Avatar` tab)**:
  - Stylized holographic Jarvis bust (`JarvisAvatar`) with breathing shoulders, glowing chest core, blinking eyes with gaze tracking, expressive brows, audio-reactive HUD rings, and **real-time lip-sync mouth animation**
  - **Offline Avatar Speech**: Android `SpeechRecognizer` (`EN / Tanglish` or `தமிழ்`) → Local Open-Source LLM → Android `TextToSpeech` (auto-switches between Tamil `ta-IN` and Indian English `en-IN`)
  - **Cloud Live Voice**: **Gemini Live API** (`gemini-4-live`) with the **`Charon`** voice, barge-in interruption, live transcript, and smooth auto-reconnect
  - Tap the avatar (or **Interrupt**) anytime to stop Jarvis mid-sentence
- **Text & Live Voice Chat** in **Tamil, English, and Tanglish** using the exact **Jarvis Master Prompt**
- **Daily Task Planner & Local Reminders**:
  - Top 3 Priorities card, Today / Upcoming / Completed sections
  - Date/time scheduling with `AlarmManager` notifications and a **Mark Done** action
  - Boot-safe reminder rescheduling
- **Mandatory Sensitive-Action Confirm Gate**:
  - Text tools, Live Voice tools, and local sensitive-intent checks route payments, bank actions, personal data, sending/posting, deleting/modifying (including tasks and downloaded model files), and app installs through `ConfirmationGate`
  - Shows a high-contrast **Confirm / Cancel** card with *What*, *To whom*, *Amount*, and *Risk*
  - **Voice alone is never enough**, and **one Confirm tap covers one action only**
- **Safety & Memory**:
  - `SecretGuard` blocks storing OTP, PIN, password, CVV, card, or bank account numbers
  - Warns about suspicious/scam links
  - View/add/forget non-secret memories inside **Settings & Memory**

## Architecture

- `app/src/main/java/com/abbas/jarvis/domain/JarvisPrompt.kt` — Verbatim Jarvis Master Prompt + live runtime task/memory snapshot
- `app/src/main/java/com/abbas/jarvis/domain/SecretGuard.kt` — Secret blocking & suspicious-link / sensitive-action checks
- `app/src/main/java/com/abbas/jarvis/domain/ConfirmationGate.kt` — Single-action on-screen confirmation gate
- `app/src/main/java/com/abbas/jarvis/domain/TaskPlannerLogic.kt` — Prioritization, date parsing, and morning/night summaries
- `app/src/main/java/com/abbas/jarvis/ai/JarvisChatClient.kt` — Gemini (`gemini-3.8-flash`) via Firebase AI Logic with function calling
- `app/src/main/java/com/abbas/jarvis/ai/JarvisVoiceController.kt` — Gemini Live (`gemini-4-live`) + `Charon` voice, AudioRecord/AudioTrack, barge-in, transcription, auto-reconnect
- `app/src/main/java/com/abbas/jarvis/ai/ToolSchemas.kt` & `JarvisToolExecutor.kt` — Shared tool definitions and execution
- `app/src/debug/java/com/abbas/jarvis/ai/AppCheckInstaller.kt` — `DebugAppCheckProviderFactory` (debug builds only)
- `app/src/release/java/com/abbas/jarvis/ai/AppCheckInstaller.kt` — `PlayIntegrityAppCheckProviderFactory` (release builds)
- `app/src/main/java/com/abbas/jarvis/reminder/` — `AlarmManager` scheduler, notification receiver, action receiver, boot receiver
- `app/src/main/java/com/abbas/jarvis/ui/` — Theme, `JarvisFace`, `ConfirmationCard`, `ChatScreen`, `VoiceScreen`, `PlannerScreen`, `MemorySettingsSheet`, `JarvisViewModel`

## Firebase & App Check Setup (Required for Gemini Chat & Live Voice)

The app compiles cleanly without credentials and lets you use the Daily Planner, Reminders, and UI immediately. To activate Gemini text chat and Live Voice:

1. Create or open a project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name **`com.abbas.jarvis`**.
3. Download **`google-services.json`** and place it at **`app/google-services.json`** (see `app/google-services.json.template`).
   - `app/build.gradle.kts` automatically applies the `com.google.gms.google-services` plugin once `app/google-services.json` is present.
4. Go to **AI Services → AI Logic** in the Firebase Console and enable the **Gemini Developer API** provider (which supports `gemini-3.8-flash` and `gemini-4-live`).
5. Ensure **Firebase App Check** is enforced under **Security → App Check → APIs → Firebase AI Logic**:
   - **Debug builds** automatically install `DebugAppCheckProviderFactory`. Run the app once, copy the debug token from Logcat (`D DebugAppCheckProvider: Enter this debug secret...`), and register it under **Security → App Check → Apps → Manage debug tokens**.
   - **Release builds** automatically install `PlayIntegrityAppCheckProviderFactory` (no debug provider is included in release). Link Play Integrity in Google Play Console and register your release SHA-256 fingerprint in Firebase Console.

## Honest Version 1 Scope

The following external tools are **not yet connected** in Version 1 (and Jarvis explicitly tells you so rather than pretending):
- Live internet / web search / live weather
- Camera input
- File upload & management
- Direct payment, bank, or messaging app execution (tapping **Confirm** logs your approval and reminds you to complete the step manually in the official app)

## Build & Run

Open `/home/antigravity/Jarvis` in Android Studio, or run from terminal:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```
