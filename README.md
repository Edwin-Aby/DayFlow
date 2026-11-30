# DayFlow — Daily Schedule, Habit Streaks & Productivity Insights

**DayFlow** is a modern Android productivity application built with **Kotlin** and **Jetpack Compose (Material Design 3)**. It helps users structure each day with time-blocked tasks, filter by category and priority, receive timely local reminder notifications, build recurring daily habits with streak tracking, and review weekly productivity trends.

---

## Key Features

### 1. Time-Blocked Daily Schedule
- **7-Day Interactive Date Strip & Calendar Picker**: Quickly browse days around your selected date, jump back to **Today**, or jump to any past/future date via the Material 3 `DatePickerDialog`.
- **Chronological Timeline with Live `NOW` Marker**: Tasks are ordered by start time with a `JetBrains Mono` time rail, duration indicator, category accent spine, priority badge, and a live `NOW` divider showing where you are in today's schedule.
- **Category & Priority Filtering + Search**:
  - Categories: `Work`, `Personal`, `Health`, `Learning`, `Errands`
  - Priority Levels: `High`, `Medium`, `Low`
  - Instant search across task titles and notes, plus one-tap **Clear** filters.
- **Built-in Focus Session Timer**: Launch a live countdown timer directly from any scheduled task with Pause/Resume, `+5m` extension, and one-tap task completion.
- **Quick Task Presets & Rescheduling**: Pre-fill common blocks (`Deep Focus`, `Team Sync`, `Workout`, `Study`) when creating tasks, or move incomplete tasks from earlier dates directly to **Today**.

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

### 4. Weekly Productivity Summary
- **Interactive 7-Day Trend Chart**: Built natively with Jetpack Compose `Canvas`, supporting both **Trend Area/Line** and **Stacked Bars** modes with tap-to-inspect daily tooltips for completed tasks and habits.
- **KPI Overview Cards**: Tracks Tasks Completed, Habit Check-Ins, Weekly Completion Rate, Peak Productive Day, and Focus Time Logged.
- **Category Donut & Priority Execution**: Visualizes completed work across categories (`Canvas` donut chart) and completion ratios across `High`, `Medium`, and `Low` priorities.
- **Shareable Weekly Report**: Export your 7-day summary via the native Android share sheet.

---

## Architecture & Tech Stack

DayFlow follows **MVVM** with unidirectional data flow (`StateFlow` + `collectAsStateWithLifecycle`) and repository-backed real-time Firestore streams:

| Layer | Technology / Pattern |
| :--- | :--- |
| **UI & Design System** | Jetpack Compose, Material Design 3, `enableEdgeToEdge()`, adaptive `NavigationBar` / `NavigationRail`, locally bundled Google Fonts (`Outfit`, `Plus Jakarta Sans`, `JetBrains Mono`) |
| **State Management** | `ScheduleViewModel` combining `StateFlow` streams with two-tier `CancellationException` / `FirebaseFirestoreException` unwrapping |
| **Authentication** | Firebase Authentication + Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` & silent `GetGoogleIdOption`) |
| **Cloud Persistence** | Cloud Firestore (named database via `R.string.firestore_database_id`), `@Keep` / `@IgnoreExtraProperties` models, `@DocumentId`, and `FieldValue.serverTimestamp()` |
| **Local Reminders** | `AlarmManager`, `BroadcastReceiver`, `NotificationCompat`, `NotificationChannel` |
| **Testing** | JUnit 4 unit tests (`DateUtilsTest`, `ProductivitySummaryTest`), Robolectric, and `@firebase/rules-unit-testing` (`firestore.test.js`) against the local Firestore emulator |

---

## Firestore Data Model & Security

All user data is strictly isolated under `/users/{userId}/` subcollections and enforced by hardened rules in `firestore.rules`:

- **`/users/{userId}/tasks/{taskId}`**
  - `userId`, `title` (1–120 chars), optional `notes` (0–500 chars), `dateKey` (`YYYY-MM-DD`), `startMinute` (`0..1439`), `durationMinutes` (`5..1440`), `category`, `priority`, `completed`, `reminderMinutesBefore`, `createdAt`, `updatedAt`.
- **`/users/{userId}/habits/{habitId}`**
  - `userId`, `title` (1–80 chars), `category`, `preferredTime`, `completedDates` (bounded list of `YYYY-MM-DD` strings, max 365), `createdAt`, `updatedAt`.

Security rules validate ownership (`request.auth.uid == userId`), field types, string bounds, enum allowlists, server timestamp upper bounds (`<= request.time`), immutable `createdAt`/`userId`, and `affectedKeys().hasOnly(...)` action branches.

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Auth-gated root navigation & adaptive scaffold
├── auth/
│   └── AuthHelper.kt                    # Credential Manager Google Sign-In & NonCancellable sign-out
├── data/
│   ├── FirestoreErrorHandler.kt         # Structured JSON Firestore error logger
│   └── ScheduleRepository.kt            # Real-time flows & Result-wrapped Firestore mutations
├── model/
│   └── ScheduleModels.kt                # ScheduleTask, DailyHabit & category/priority/reminder enums
├── notifications/
│   ├── DayFlowNotificationManager.kt    # NotificationChannel & NotificationCompat builder
│   ├── TaskReminderReceiver.kt          # Alarm BroadcastReceiver
│   └── TaskReminderScheduler.kt         # AlarmManager sync & cancellation engine
├── ui/
│   ├── components/EditorSheets.kt       # TaskEditorSheet, HabitEditorSheet, ProfileAndNotificationsSheet
│   ├── screens/
│   │   ├── AuthScreen.kt                # Editorial Google Sign-In screen
│   │   ├── ScheduleScreen.kt            # Day timeline, filters, search, and live Focus Timer
│   │   ├── HabitsScreen.kt              # Daily habits, streak milestones, and 7-day dot matrix
│   │   └── SummaryScreen.kt             # Interactive 7-day productivity charts & shareable report
│   └── theme/                           # Color.kt, Type.kt, Theme.kt
├── util/
│   └── DateUtils.kt                     # API-24+ date formatting, alarm math & streak calculations
└── viewmodel/
    └── ScheduleViewModel.kt             # Combined UI states, focus timer & summary aggregator
```

---

## Building & Testing

- **Compile Debug APK / Kotlin**:
  ```bash
  gradle :app:compileDebugKotlin
  ```
- **Run JVM Unit Tests**:
  ```bash
  gradle :app:testDebugUnitTest --tests "com.example.DateUtilsTest" --tests "com.example.ProductivitySummaryTest"
  ```
- **Run Firestore Security Rules Tests**:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
