<div align="center">

# CarePulse Health

### Smart Medicine Reminder, Dose Tracker & AI Health Assistant

**A native Android application built with Kotlin and Jetpack Compose for managing medication schedules, tracking daily adherence, receiving reliable reminders, and chatting with an AI medication assistant.**

[![Platform](https://img.shields.io/badge/Platform-Android-006D77.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-0D9488.svg)](https://kotlinlang.org)
[![API](https://img.shields.io/badge/Min%20API-26-E29578.svg)](https://developer.android.com/about/versions/oreo)
[![License](https://img.shields.io/badge/License-MIT-0A2338.svg)](LICENSE)

</div>

---

## Features

| Feature | Description |
|---|---|
| **Cursive Entry Splash** | Minimalist text-only `CarePulse Health` typing & flourish entry screen |
| **Daily Schedule & Week Strip** | Interactive 7-day calendar strip, `UP NEXT` action cards, `COMPLETED` log rows with one-tap `Undo` |
| **Medicine Management** | Add, edit, and delete medicines with dosage, frequency presets, custom times, label colors, and stock tracking |
| **Smart Exact Reminders** | Exact `AlarmManager` scheduling with non-dismissable notifications and inline **Taken / Missed** actions |
| **Missed Dose Detection** | Automatically marks pending doses as `MISSED` 60 minutes after their scheduled time |
| **Dose History** | Timeline-grouped dose logs with date-range (`7 Days`, `30 Days`, `All Time`) and status filters |
| **CarePulse AI Assistant** | Medication Q&A powered by Groq (`llama3-70b-8192`) with local active-medicine context and quick prompts |
| **Adherence Reports** | Monthly adherence ring, daily bar chart, per-medicine breakdown bars, and plain-text Share export |
| **Stock & Refill Alerts** | Auto-decrements stock on intake and sends refill notifications at your configured threshold |
| **Boot & Time Persistence** | Reschedules all active alarms after device reboot, app update, clock, or timezone change |
| **Theme & Text Scaling** | Light / Dark / System theme modes and Normal / Large / Extra Large typography presets |
| **Optional Cloud Sync** | Firebase Auth + Firestore real-time sync layered over offline-first local Room storage |

---

## Architecture

```
┌──────────────────────────────────────────────────────┐
│                   Presentation                       │
│  Screens (Compose)    │ ViewModels │ Shared Chrome   │
│  SplashScreen         │ HomeVM     │ CarePulseChrome │
│  HomeScreen           │ HistoryVM  │ BottomNavBar    │
│  AddMedicineScreen    │ AiAssistVM │ PendingDoseCard │
│  HistoryScreen        │ ReportVM   │ DoseLogItem     │
│  AiAssistantScreen    │ SettingsVM │ AdherenceChart  │
│  ReportScreen         │ AuthVM     │                 │
│  SettingsScreen       │            │                 │
│  Login / Register     │            │                 │
├──────────────────────────────────────────────────────┤
│                      Domain                          │
│  Use Cases            │ Models                       │
│  AddMedicineUseCase   │ Medicine, Frequency          │
│  LogDoseUseCase       │ DoseLog, DoseStatus          │
│  GetAdherenceReport   │                              │
├──────────────────────────────────────────────────────┤
│                       Data                           │
│  Repositories         │ Room / Prefs / Remote        │
│  MedicineRepository   │ MediTrackDatabase (v2)       │
│  DoseLogRepository    │ AppPreferences (DataStore)   │
│  AuthRepository       │ GroqAiService, Supabase      │
│  FirestoreSyncService │                              │
├──────────────────────────────────────────────────────┤
│                  System Services                     │
│  AlarmScheduler • AlarmReceiver • AlarmBootReceiver  │
│  MissedDoseReceiver • NotificationHelper             │
└──────────────────────────────────────────────────────┘
```

---

## Getting Started

### Prerequisites
- Android Studio **Hedgehog (2023.1.1)** or later
- JDK **17** or **21** (Gradle 8.5 + AGP 8.2.2)
- Android device or emulator running **API 26+**

### 1. Clone & Configure Secrets (Optional)
```bash
git clone https://github.com/RNS-Forge/CarePulse-Health.git
cd CarePulse-Health
```

Copy `secrets.properties.example` to `secrets.properties` (gitignored) to enable **CarePulse AI** (Groq) or Supabase:
```properties
GROQ_API_KEY=your_groq_api_key
SUPABASE_URL=
SUPABASE_ANON_KEY=
```
> The app builds and works fully offline without `secrets.properties` or Firebase.

### 2. Open & Build
- Open the folder in **Android Studio** and sync Gradle, **or**
- Build from CLI with Gradle 8.5 (note: `gradle-wrapper.jar` is gitignored per Android repo conventions, so use Android Studio or a local Gradle 8.5 installation):
```bash
gradle assembleDebug
```

### 3. Release Signing (Optional)
Create a gitignored `keystore.properties` in the project root:
```properties
storeFile=path/to/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

---

## Firebase Setup (Optional)

Firebase is completely optional (`FEATURE_FIREBASE` defaults to `false` when `app/google-services.json` is absent).

To enable cloud sync & authentication:
1. Create a project in [Firebase Console](https://console.firebase.google.com) and add an Android app with package `com.meditrack.app`.
2. Download `google-services.json` into `app/google-services.json` (gitignored).
3. Enable **Email/Password** (and optionally Google) authentication.
4. Enable **Cloud Firestore** with the user-scoped rules in [FIRESTORE_RULES.txt](FIRESTORE_RULES.txt).

---

## Permissions

| Permission | Purpose |
|---|---|
| `RECEIVE_BOOT_COMPLETED` | Reschedule reminders after device reboot |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Accurate medicine-time alarms |
| `POST_NOTIFICATIONS` | Dose reminder and refill notifications (Android 13+) |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Reliable background alarms on OEM devices |
| `VIBRATE` | Haptic notification alerts |
| `WAKE_LOCK` | Ensure alarm receivers complete work |
| `INTERNET` | Optional CarePulse AI & Firebase cloud sync |
| `FOREGROUND_SERVICE` | Background reliability |

---

## License

MIT License — see `LICENSE` or source headers for details.
