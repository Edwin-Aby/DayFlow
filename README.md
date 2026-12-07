# DayFlow — Focus-First Daily Planner, Focus Sanctuary, Habit Streaks & AI Coach

> **Shape your day with clarity.** DayFlow is a Material Design 3 Android productivity app built with **Kotlin** and **Jetpack Compose** that blends chronological time-blocking (`TaskViewModel`), a dedicated **Focus Sanctuary** (`FocusScreen`) with Pomodoro presets and box breathing, global `#tag` search, local alarm reminders, recurring habit streaks, gamified Flow Points & celebrations, weekly analytics, and a multi-turn Gemini AI Coach.

---

## Quick Start & Sample Login

1. **Launch DayFlow** on an Android device or emulator (`minSdk 24`, `targetSdk 36`).
2. **Sign in immediately** using any of the pre-seeded demo credentials—or tap **Use sample login** on the login card:
   - **Username:** `demo`
   - **Password:** `Focus2026!`
   - **Quick PIN:** `2026`
   - **Recovery Key:** `DF-DEMO-2026-FLOW`
3. Switch to **Create account** to register your own isolated local profile (you will automatically receive a personal one-time Recovery Key `DF-XXXX-XXXX-XXXX` and can optionally set a Quick PIN or enable Device Lock unlock in **Preferences & Security**).

---

## Feature Highlights

### 1. Time-Blocked Daily Schedule & `TaskViewModel`
- **Dedicated `TaskViewModel`**: Manages reactive `StateFlow` task lists, completions, inline edits, duplicates, deferred moves, **Undo Delete** snackbar restoration, and one-tap **Move Overdue Tasks to Today** catch-up.
- **Interactive 7-Day Strip & Calendar Picker**: Swipe across days, jump back to **Today** in one tap, or open the Material 3 `DatePickerDialog` for any past/future date.
- **Global Search Bar & Multi-Filter Engine**: Search across **All Dates** or **This Day** by task title, notes, category, priority, or `#tag`, combined with **Category** and **Priority** filters.
- **Smart Free-Slot Finder & Recent To-Do History**: Automatically detects your next open 30+ minute gap with a one-tap **Book** shortcut, and keeps a collapsible **Recent To-Do History** card below the timeline.

### 2. Dedicated Focus Mode Tab (`FocusScreen`)
- **Interactive Countdown Dial**: Animated Canvas ring around a crisp `JetBrains Mono` countdown timer.
- **Presets & Custom Durations**: Choose **Sprint (15m)**, **Pomodoro (25m)**, **Deep Work (50m)**, **Reset Break (5m)**, or slide to any custom duration (5–90m).
- **Task Queue Binding & Session Intention**: Link any pending task from Today's Focus Queue, set a focus intention, toggle optional completion chime audio, and track today's sessions toward an adjustable daily focus goal (`60m`, `90m`, `120m`).
- **4-4-4 Box Breathing Reset**: Built-in animated breathing coach (`Inhale 4s` → `Hold 4s` → `Exhale 4s`) to reset focus between blocks.

### 3. Security, Authentication & Workspace Authorization
- **4 Sign-In Methods**:
  - **Password** (salted `PBKDF2WithHmacSHA256`, 120,000 iterations, constant-time `MessageDigest.isEqual`)
  - **Quick PIN** (4–8 numeric digits, separately salted and PBKDF2-hashed)
  - **Recovery Key** (`DF-XXXX-XXXX-XXXX` personal key with optional inline password reset)
  - **Device Lock Unlock** (Android `KeyguardManager` biometric/pattern/screen-PIN verification, opt-in per account)
- **Brute-Force Lockout Protection**: Automatic 30-second cooldown after 5 consecutive failed sign-in attempts.
- **Authorized Workspace Isolation & Backup Hardening**: `ScheduleRepository` verifies that every read and mutation matches the active authenticated `LocalUserSession.userId`, while `android:allowBackup="false"` and explicit `backup_rules.xml` / `data_extraction_rules.xml` exclusions keep hashed credentials and Room data on-device.

### 4. Local Task Reminder Notifications
- **On-Device Alarm Scheduling**: Uses `AlarmManager` (`setExactAndAllowWhileIdle` with `setAndAllowWhileIdle` fallback) and `TaskReminderReceiver`.
- **Configurable Lead Times**: `No reminder`, `At start time`, `5m`, `10m`, `15m`, `30m`, or `1h` before start.
- **Android 13+ Runtime Permission Flow**: Smooth `POST_NOTIFICATIONS` prompt plus a **Send Test Reminder** action in Preferences.

### 5. Recurring Daily Habits & Flow Rewards
- **7-Day Habit Matrix & Streaks**: Filter by `Morning`, `Afternoon`, `Evening`, or `Anytime`, toggle check-ins across the last 7 days, and track current & best streaks.
- **Flow Points & Overachievement Bonuses**: Priority-weighted task points + `+50 pts` **Daily Sweep** bonus + `+15 pts/task` **Momentum Surge** bonus when exceeding 3 tasks in a day, 6 progression levels, 8 unlockable badges, and animated confetti overlays.

### 6. Weekly Productivity Summary & Multi-Turn Gemini AI Coach
- **Native Compose Canvas Trend Charts**: Toggle between **Trend Area/Line** and **Stacked Bars** views over the past 7 days with tap-to-inspect daily tooltips and a shareable report export.
- **Context-Aware Streaming Gemini Coach**: Powered by **Firebase AI Logic** (`Firebase.ai`) and authenticated for all users via **Firebase App Check** (`RecaptchaAppCheckProviderFactory` in release builds — no manual API key required):
  - **Schedule Coach** & **Workflow Architect** (`gemini-4-hydrogen`, `ThinkingLevel.LOW`, automatic `gemini-3.5-flash-lite` failover)
  - **Deep Strategist** (`gemini-3.8-flash`, `ThinkingLevel.LOW`, automatic `gemini-3.5-flash-lite` failover)
  - **Quick Sprint** (`gemini-3.5-flash-lite`, `ThinkingLevel.MINIMAL`)
  - *(Note: All Schedule, Focus Sanctuary, Habit Streaks, Flow Rewards, Analytics, and Local Auth features operate 100% offline/on-device without AI billing. Live Gemini Coach requires the linked Firebase project to have free-tier or billed Gemini AI Logic enabled.)*

### 7. Focus-Oriented Theme & Material 3 Dynamic Color
- **Everywhere Light / Dark Switcher**: Toggle Light/Dark mode from the login screen, every tab header, or **Preferences & Security** (`System`, `Light`, `Dark`), plus an optional **Material 3 Dynamic Color** switch on Android 12+.

---

## Architecture & Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # App Check init, dynamic theming, 5-tab scaffold & Undo Snackbar
├── ai/
│   └── AppCheckInit.kt                  # Debug/Release Firebase App Check configuration
├── auth/
│   ├── LocalAuthManager.kt              # Password, Quick PIN, Recovery Key, Device Lock & lockout protection
│   └── PasswordHasher.kt                # PBKDF2WithHmacSHA256 hashing & CSPRNG recovery key generator
├── data/
│   ├── local/
│   │   └── DayFlowDatabase.kt           # Room v2 schema + MIGRATION_1_2 + UserAccount/Task/Habit DAOs
│   └── ScheduleRepository.kt            # Session-authorized Flow streams, undo restore & overdue bulk move
├── model/
│   ├── RewardEngine.kt                  # Flow Points, 6 XP levels, surge bonuses & 8 badges
│   └── ScheduleModels.kt                # ScheduleTask, DailyHabit, ThemeMode & category/priority enums
├── notifications/
│   ├── DayFlowNotificationManager.kt    # NotificationChannel & NotificationCompat builder
│   ├── TaskReminderReceiver.kt          # Alarm BroadcastReceiver
│   └── TaskReminderScheduler.kt         # AlarmManager exact/fallback scheduling
├── ui/
│   ├── components/
│   │   ├── EditorSheets.kt              # TaskEditorSheet, HabitEditorSheet & Preferences & Security sheet
│   │   └── RewardCelebration.kt         # Animated confetti overlay, FlowPointsPill & badge showcase
│   ├── screens/
│   │   ├── AiCoachScreen.kt             # Streaming Gemini Coach chat with role/model selector
│   │   ├── AuthScreen.kt                # 4-method Sign In, Create Account & one-time Recovery Key dialog
│   │   ├── FocusScreen.kt               # Focus Sanctuary: Pomodoro dial, task queue & 4-4-4 box breathing
│   │   ├── HabitsScreen.kt              # Daily habits, streak milestones & 7-day dot matrix
│   │   ├── ScheduleScreen.kt            # Global search, overdue catch-up banner, timeline & history
│   │   └── SummaryScreen.kt             # Rewards showcase, 7-day Canvas charts & shareable report
│   └── theme/
│       ├── Color.kt                     # Focus Indigo & Calm Sage Light/Dark semantic tokens
│       ├── Theme.kt                     # DayFlowTheme with M3 dynamicColor + extended colors
│       └── Type.kt                      # Outfit, Plus Jakarta Sans & JetBrains Mono type scale
├── util/
│   └── DateUtils.kt                     # Date math, free-slot finder, alarm triggers & streak engine
└── viewmodel/
    ├── AiCoachViewModel.kt              # Streaming Gemini chat (`gemini-4-hydrogen` / `gemini-3.8-flash` / `gemini-3.5-flash-lite`)
    ├── ScheduleViewModel.kt             # Focus Mode timer/goals, Habits, Weekly Summary & Rewards
    └── TaskViewModel.kt                 # Task list StateFlow, CRUD, Undo Delete & Overdue bulk reschedule
```

---

## Building, Testing & GitHub APK Release

- **Compile Debug & Release Kotlin**:
  ```bash
  gradle :app:compileDebugKotlin :app:compileReleaseKotlin
  ```
- **Run Pure-JVM Unit Test Suite**:
  ```bash
  gradle :app:testDebugUnitTest \
    --tests "com.example.DateUtilsTest" \
    --tests "com.example.ProductivitySummaryTest" \
    --tests "com.example.RewardAndSearchTest" \
    --tests "com.example.PasswordHasherTest" \
    --tests "com.example.TaskViewModelTest" \
    --tests "com.example.AiCoachErrorHandlingTest"
  ```
- **Automated GitHub Releases APK Workflow**: `.github/workflows/android-release.yml` automatically runs unit tests, builds the APK, and attaches it to a GitHub Release whenever pushed to `main`/`master` or a `v*` tag (use **Settings -> Push to GitHub** in AI Studio, or export an APK/AAB directly from the settings menu). AI features authenticate automatically via Firebase App Check without requiring users to supply or embed a `GEMINI_API_KEY`.
