<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="128" alt="Pulsr icon">
</p>

<h1 align="center">Pulsr for Android</h1>

<p align="center">
  <b>Recovery, Strain, and Sleep coaching powered by Android Health Connect.</b><br>
  Open source · no subscription · no extra hardware · your data stays on your phone.
</p>

---

**Pulsr for Android** is a native Kotlin & Jetpack Compose port of [0xCodez/pulsr](https://github.com/0xCodez/pulsr). It turns the heart rate, HRV, sleep stages, respiratory rate, skin temperature, SpO₂, steps, and workouts synced to **Android Health Connect** into actionable daily scores — wrapped in a translucent dark/light aurora UI with a live AGSL shader recovery orb.

## Features

| Feature | Details |
|---|---|
| **Halo Recovery Orb** | A living, beating orb whose palette shifts with your recovery zone, rendered via an **AGSL `RuntimeShader`** on Android 13+ (API 33+) with a Compose Canvas fallback on Android 9–12. |
| **Recovery (0–100%)** | Overnight HRV (RMSSD), resting heart rate, respiratory rate, and sleep performance compared against *your own* 30-day rolling baseline (shrunk toward population priors for the first 7 nights). |
| **Strain (0–21)** | Cardiovascular load calculated from minute-by-minute heart rate using Banister's TRIMP formula (with 10-minute gap interpolation), heart-rate zones 1–5, strength time, steps, and per-workout strain. |
| **Sleep Coach** | Tonight's sleep need (goal + yesterday's strain + 3-night sleep debt), sleep performance, consistency, efficiency, restorative sleep share, stage hypnogram (Awake / REM / Light / Deep), and recommended bedtime. |
| **Stress Monitor (0–3)** | Daytime heart-rate stress relative to your resting baseline in 15-minute buckets, with a live gauge and daily Low / Medium / High breakdown. |
| **Health Monitor** | Tracks HRV, RHR, respiratory rate, blood oxygen (SpO₂), and skin temperature against your personal 30-day normal range (±2 SD). |
| **Healthspan & Body Age** | Motivational estimate derived from VO₂ max, resting heart rate, HRV, sleep duration, sleep consistency, daily steps, and weekly Zone 2–3 minutes. |
| **Journal & Recovery Impact** | Log 13 daily habits (alcohol, late caffeine, late meals, hydration, sauna, cold exposure, etc.) and analyze how each affects next-day recovery. |
| **Pulsr Coach** | Multi-backend health coach supporting **on-device Gemini Nano** (ML Kit GenAI Prompt API via AICore), optional **BYOK Cloud / Custom LLM** (Google Gemini API or OpenAI / Ollama-compatible endpoints), and a built-in **Local Analyst** offline fallback. |
| **Trends** | 7-day and 30-day charts for Strain & Recovery, HRV, resting heart rate, and sleep. |
| **Demo Mode** | Deterministic 60-day synthetic dataset so you can explore every screen without a wearable or Health Connect data. |

## How It Works with Health Connect

Pulsr requests **read-only** access to Health Connect (`androidx.health.connect:connect-client:1.1.0`) and never writes records back:

- Heart rate (`HeartRateRecord`)
- Heart rate variability (`HeartRateVariabilityRmssdRecord`)
- Resting heart rate (`RestingHeartRateRecord`)
- Respiratory rate (`RespiratoryRateRecord`)
- Sleep sessions & stages (`SleepSessionRecord`)
- Blood oxygen (`OxygenSaturationRecord`)
- Skin temperature (`SkinTemperatureRecord`)
- VO₂ max (`Vo2MaxRecord`)
- Steps (`StepsRecord`)
- Active calories (`ActiveCaloriesBurnedRecord`)
- Exercise sessions (`ExerciseSessionRecord`)

Any wearable or fitness app that syncs these metrics to Health Connect (Pixel Watch, Wear OS, Samsung Health, Garmin via sync tools, Oura, etc.) works automatically.

## Coach Modes

Tap the status pill under **PULSR COACH** on the Coach tab to inspect or switch backends:

1. **Auto (On-device → Local)** *(default)* — Uses **Gemini Nano** on-device via Google AICore (`com.google.mlkit:genai-prompt`) when available or downloadable on supported devices, and automatically falls back to the built-in **Local Analyst** on all other devices.
2. **Cloud / Custom LLM (BYOK)** — Optionally enter your own **Google Gemini API** key or an **OpenAI / local Ollama-compatible** endpoint and model name, with an in-app connection test.
3. **Local Analyst Only** — Multi-intent local coaching engine (briefings, 7-day trends, journal habit correlations, Health Monitor alerts, sleep stages, strain targets, Body Age, stress, and follow-up questions) with zero network calls.

## Build & Run

### Requirements

- **JDK 17**
- **Android SDK** (`compileSdk 36`, `minSdk 28` / Android 9+, `targetSdk 35`)
- Android Studio or command-line Gradle (`./gradlew` included, Gradle 8.11.1 / AGP 8.9.1)

### Build from CLI

```bash
git clone https://github.com/0xCodez/pulsr.git # or clone this repository
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

Install onto a connected device or emulator with USB debugging enabled:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project Layout

```text
app/src/main/java/com/pulsr/android/
├── MainActivity.kt                  # Navigation, floating tab bar, Health Connect permission flow
├── data/
│   ├── Models.kt                    # Core domain models (RawDay, DayScores, SleepSession, UserProfile)
│   ├── HealthDataSource.kt          # Data source abstraction
│   ├── HealthConnectSource.kt       # Read-only Health Connect queries & sleep-night grouping
│   └── DemoSource.kt                # Deterministic 60-day synthetic generator
├── engine/
│   ├── ScoreEngine.kt               # Baselines, Recovery, Banister TRIMP Strain, Sleep, Stress, Body Age
│   ├── HealthMonitor.kt             # 30-day ±2 SD normal range checks
│   └── Insights.kt                  # Plain-language summaries & Coach context builder
├── store/
│   ├── MetricsStore.kt              # App state, SharedPreferences persistence, rescoring pipeline
│   ├── JournalStore.kt              # Daily habit logs & next-day recovery impact analysis
│   └── CoachEngine.kt               # Gemini Nano, BYOK LLM client, Local Analyst & chat history
└── ui/
    ├── theme/Theme.kt               # Adaptive dark/light palettes & tabular typography
    ├── components/
    │   ├── HaloOrb.kt               # AGSL RuntimeShader orb + Canvas fallback
    │   ├── AuroraBackground.kt      # Animated radial aurora + film grain shader
    │   ├── Components.kt            # Glass cards, metric capsules, contributor rows, scaffolds
    │   └── Charts.kt                # Strain & Recovery, TrendLine, Hypnogram, HR, Stress gauge
    └── screens/
        ├── OnboardingScreen.kt
        ├── TodayScreen.kt
        ├── DetailScreens.kt         # Recovery, Sleep, Strain, Health Monitor details
        ├── StressAndBodyAgeScreens.kt
        ├── TrendsScreen.kt
        ├── JournalScreen.kt         # Daily logging & Recovery Impact analysis
        ├── CoachScreen.kt           # Chat UI & Coach Engine config bottom sheet
        └── SettingsSheet.kt         # Profile, scoring thresholds, data source, about

app/src/test/java/com/pulsr/android/
└── ScoreEngineTest.kt               # Unit tests for scoring, DemoSource, Journal, HealthMonitor, Coach
```

## Privacy

- **Read-only Health Connect:** Pulsr only reads health records and never writes back to Health Connect.
- **Zero telemetry or accounts:** No analytics, tracking SDKs, or user accounts.
- **On-device by default:** Profile, journal entries, and Coach chat history are stored locally on your device. Network calls (`INTERNET` permission) are only made if you explicitly configure a BYOK Cloud / Custom LLM endpoint in the Coach settings sheet.

## Disclaimer

Pulsr is an independent open-source wellness project, **not a medical device**, and does not diagnose, treat, cure, or prevent any medical condition. All scores and Body Age figures are estimates.

## Credits & License

- Original iOS / watchOS project & algorithms: [0xCodez/pulsr](https://github.com/0xCodez/pulsr)
- Licensed under the [MIT License](LICENSE).
