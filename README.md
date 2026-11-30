# DayFlow — Daily Schedule, Habit Streaks & Productivity Insights

**DayFlow** is a modern Android productivity application built with **Kotlin** and **Jetpack Compose (Material Design 3)**. It helps users structure each day with time-blocked tasks, filter by category and priority, receive timely local reminder notifications, build recurring daily habits with streak tracking, and review weekly productivity trends.

---

## Key Features

### 1. Time-Blocked Daily Schedule
- **7-Day Interactive Date Strip & Calendar Picker**: Quickly browse days around your selected date, jump back to **Today**, or jump to any past/future date via the Material 3 `DatePickerDialog`.
- **Chronological Timeline with Live `NOW` Marker**: Tasks are ordered by start time with a `JetBrains Mono` time rail, duration indicator, category accent spine, priority badge, and a live `NOW` divider showing where you are in today's schedule.
- **Category & Priority Filtering + Global Title & `#Tag` Search**:
  - Categories: `Work`, `Personal`, `Health`, `Learning`, `Errands`
  - Priority Levels: `High`, `Medium`, `Low`
  - **Global Search Bar**: Instant search across all scheduled dates by task title, notes, or `#tag`, with one-tap `#tag` chips and **All Dates / This Day** scope toggle.
- **Smart Free-Slot Finder & Quick Actions**: Detects the next open focus window in your day with 1-tap booking, plus 1-tap task duplication, `+1d` move-to-tomorrow, and past-date move-to-today.
- **Built-in Focus Session Timer**: Launch a live countdown timer directly from any scheduled task with Pause/Resume, `+5m` extension, and one-tap task completion.
- **Recent To-Do History**: Collapsible history section below the active timeline displaying recently completed tasks, points earned, and 1-tap restore.
- **Quick Task Presets**: Pre-fill common blocks (`Deep Focus`, `Team Sync`, `Workout`, `Study`) and `#tags` when creating tasks.

### 2. Local Task Reminder Notifications
- **On-Device Alarm Scheduling**: Uses `AlarmManager` (`setExactAndAllowWhileIdle` when permitted, with safe `setAndAllowWhileIdle` fallback) and a dedicated `BroadcastReceiver` (`TaskReminderReceiver`) to trigger high-priority local notifications before a task begins.
- **Flexible Lead Times**: Choose `No reminder`, `At start time`, `5m`, `10m`, `15m`, `30m`, or `1h` before start.
- **Runtime Permission & Test Alert**: Gracefully requests `POST_NOTIFICATIONS` on Android 13+ and includes a **Send Test Reminder** control inside the Reminders & Account sheet.
- **Automatic Sync**: Alarms automatically reschedule when tasks are created, edited, completed, or deleted, and clear cleanly on sign-out.

### 3. Recurring Daily Habits & Streak Tracking
- **One-Tap Daily Check-In**: Check off recurring habits for today or toggle any day in the interactive 7-day dot matrix.
- **Time-of-Day Filtering**: Organize and filter habits by `Morning`, `Afternoon`, `Evening`, or `Anytime`, with starter habit presets.
- **Automatic Streak Engine & Milestones**: Calculates current active streaks (preserving active streaks before today's check-in), historical best streaks, and milestone badges (`Spark 3d+`, `Week 7d+`, `Ritual 14d+`, `Master 30d+`).
- **Progress Dashboard**: Displays an animated circular progress ring for today's check-ins alongside a 7-day consistency bar chart.

### 4. Weekly Productivity Summary & Rewards System
- **Flow Points, Levels & Celebration Badges**: Earn points for completing tasks (weighted by priority and duration), habit check-ins, and **exceeding-goal bonuses** (Daily Sweep `+50 pts` and Momentum Surge `+15 pts` per task beyond 3 in a day). Unlock 8 celebration badges with animated confetti bursts and level-up banners.
- **Interactive 7-Day Trend Chart**: Built natively with Jetpack Compose `Canvas`, supporting both **Trend Area/Line** and **Stacked Bars** modes with tap-to-inspect daily tooltips for completed tasks and habits.
- **KPI Overview Cards & Shareable Report**: Tracks Tasks Completed, Habit Check-Ins, Weekly Rate, Peak Productive Day, Focus Time Logged, and exports your report via the native Android share sheet.

### 5. Multi-Turn Gemini AI Coach & Dynamic Theming
- **Role-Based Gemini Chat (`AiCoachScreen`)**: Multi-turn streaming assistant via **Firebase AI Logic** (`Firebase.ai`) and **App Check**, maintaining conversation history with live awareness of your tasks and habit streaks.
- **Specialized Coach Personas & Models**: Switch between `Schedule Coach` (`gemini-4-hydrogen`), `Quick Sprint` (`gemini-3.1-flash-lite`), `Deep Strategist` (`gemini-4-carbon`), and `Workflow Architect` (`gemini-4-neon`), each configured with tailored system instructions.
- **Dynamic Appearance**: Switch between **System**, **Light**, and **Dark** themes from the header or Preferences sheet.

---

## Architecture & Tech Stack

DayFlow follows **MVVM** with unidirectional data flow (`StateFlow` + `collectAsStateWithLifecycle`) and Room-backed reactive streams:

| Layer | Technology / Pattern |
| :--- | :--- |
| **UI & Design System** | Jetpack Compose, Material Design 3, `enableEdgeToEdge()`, adaptive `NavigationBar` / `NavigationRail`, locally bundled Google Fonts (`Outfit`, `Plus Jakarta Sans`, `JetBrains Mono`) |
| **State Management** | `ScheduleViewModel` combining reactive `StateFlow` streams with coroutine cancellation safety |
| **Authentication** | Local Username & Password (`LocalAuthManager`) with salted `PBKDF2WithHmacSHA256` password hashing (`PasswordHasher`) and persistent session state |
| **Local Persistence** | Room SQLite (`DayFlowDatabase`) with `UserAccountEntity`, `TaskEntity`, `HabitEntity`, KSP annotation processing, and `TypeConverter` support |
| **Local Reminders** | `AlarmManager`, `BroadcastReceiver`, `NotificationCompat`, `NotificationChannel` |
| **AI Assistant** | Firebase AI Logic (`Firebase.ai` streaming multi-turn chat) secured by Firebase App Check (`DebugAppCheckProviderFactory` / `RecaptchaAppCheckProviderFactory`) |
| **Testing** | JUnit 4 unit tests (`DateUtilsTest`, `ProductivitySummaryTest`, `RewardAndSearchTest`, `PasswordHasherTest`) |

---

## Local Data Model & Account Isolation

All user data is stored locally in Room SQLite and strictly isolated per `userId`:

- **`users` (`UserAccountEntity`)**
  - `id`, `username`, `usernameLower` (unique index), `passwordHash` (`PBKDF2WithHmacSHA256`), `passwordSalt` (16-byte random salt), `createdAtMillis`.
- **`tasks` (`TaskEntity`)**
  - `id`, `userId`, `title` (1–120 chars), `notes` (0–500 chars), `tags` (0–10 lowercase strings), `dateKey` (`YYYY-MM-DD`), `startMinute` (`0..1439`), `durationMinutes` (`5..1440`), `category`, `priority`, `completed`, `reminderMinutesBefore`, `createdAtMillis`, `updatedAtMillis`.
- **`habits` (`HabitEntity`)**
  - `id`, `userId`, `title` (1–80 chars), `category`, `preferredTime`, `completedDates` (bounded list of `YYYY-MM-DD` strings, max 365), `createdAtMillis`, `updatedAtMillis`.

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # App Check init, theme persistence, auth-gated 4-tab scaffold
├── ai/
│   └── AppCheckInit.kt                  # Debug/Release Firebase App Check configuration
├── auth/
│   ├── LocalAuthManager.kt              # Username/password sign-in, registration & session manager
│   └── PasswordHasher.kt                # PBKDF2WithHmacSHA256 salted hashing & verification
├── data/
│   ├── local/
│   │   └── DayFlowDatabase.kt           # Room entities, DAOs, TypeConverters & database singleton
│   └── ScheduleRepository.kt            # Reactive Flow streams & Result-wrapped Room mutations
├── model/
│   ├── RewardEngine.kt                  # Flow Points, XP levels, overachievement bonuses & 8 badges
│   └── ScheduleModels.kt                # ScheduleTask, DailyHabit, ThemeMode & enums
├── notifications/
│   ├── DayFlowNotificationManager.kt    # NotificationChannel & NotificationCompat builder
│   ├── TaskReminderReceiver.kt          # Alarm BroadcastReceiver
│   └── TaskReminderScheduler.kt         # AlarmManager sync & cancellation engine
├── ui/
│   ├── components/
│   │   ├── EditorSheets.kt              # TaskEditorSheet (w/ tags), HabitEditorSheet, Preferences
│   │   └── RewardCelebration.kt         # Confetti celebration overlay, points pill & badge showcase
│   ├── screens/
│   │   ├── AiCoachScreen.kt             # Multi-turn Gemini Coach chat with role/model selector
│   │   ├── AuthScreen.kt                # Username & password Sign In / Create Account screen
│   │   ├── ScheduleScreen.kt            # Global search, timeline, free-slot finder & to-do history
│   │   ├── HabitsScreen.kt              # Daily habits, streak milestones, and 7-day dot matrix
│   │   └── SummaryScreen.kt             # Rewards showcase, 7-day productivity charts & shareable report
│   └── theme/                           # Color.kt, Type.kt, Theme.kt
├── util/
│   └── DateUtils.kt                     # Date math, free-slot finder, alarm math & streak engine
└── viewmodel/
    ├── AiCoachViewModel.kt              # Streaming multi-turn Gemini chat & schedule context builder
    └── ScheduleViewModel.kt             # Combined UI states, global search, rewards & focus timer
```

---

## Building & Testing

- **Compile Debug APK / Kotlin**:
  ```bash
  gradle :app:compileDebugKotlin
  ```
- **Run JVM Unit Tests**:
  ```bash
  gradle :app:testDebugUnitTest --tests "com.example.DateUtilsTest" --tests "com.example.ProductivitySummaryTest" --tests "com.example.RewardAndSearchTest" --tests "com.example.PasswordHasherTest"
  ```
