# DayFlow — Focus-First Daily Planner, Habit Streaks & AI Productivity Coach

> **Shape your day with clarity.** DayFlow is a Material Design 3 Android productivity app built with **Kotlin** and **Jetpack Compose** that blends chronological time-blocking, global `#tag` search, local alarm reminders, recurring habit streak tracking, gamified Flow Points & celebrations, weekly analytics, and a multi-turn Gemini AI Coach inside a calm, focus-enhancing visual system.

---

## Quick Start & Sample Login

1. **Launch DayFlow** on an Android device or emulator (`minSdk 24`, `targetSdk 36`).
2. **Sign in immediately** using the pre-seeded local demo account—or tap **Use sample login** on the login card:
   - **Username:** `demo`
   - **Password:** `Focus2026!`
3. Or switch to **Create account** to register your own isolated local profile.

---

## Feature Highlights

### 1. Time-Blocked Daily Schedule & Global Search
- **Interactive 7-Day Strip & Calendar Picker**: Swipe across days, jump back to **Today** in one tap, or open the Material 3 `DatePickerDialog` for any past/future date.
- **Chronological Timeline with Live `NOW` Divider**: Displays start times in `JetBrains Mono`, durations, category accent bars, priority chips, `#tag` pills, and an animated `NOW` indicator during today's timeline.
- **Global Search Bar & Multi-Filter Engine**:
  - Search across **All Dates** or **This Day** by task title, notes, category, priority, or `#tag`.
  - Tap any suggested `#tag` chip or task tag pill to filter instantaneously.
  - Combine search with **Category** (`Work`, `Personal`, `Health`, `Learning`, `Errands`) and **Priority** (`High`, `Medium`, `Low`) filters.
- **Smart Free-Slot Finder**: Automatically detects your next open 30+ minute focus gap on the selected day with a one-tap **Book** shortcut that pre-fills the task editor.
- **Quick Task Actions & Focus Timer**: Launch an in-app countdown **Focus Timer** (Pause/Resume, `+5m` extend, Complete), duplicate a task (`(Copy)`), defer to Tomorrow (`+1d`), or move overdue items to Today.
- **Collapsible Recent To-Do History**: Review recently completed tasks across recent days beneath your active timeline, see Flow Points earned, and restore items in one tap.

### 2. Local Task Reminder Notifications
- **On-Device Alarm Scheduling**: Uses `AlarmManager` (`setExactAndAllowWhileIdle` with `setAndAllowWhileIdle` fallback) and `TaskReminderReceiver` to deliver timely local alerts before tasks begin.
- **Configurable Lead Times**: `No reminder`, `At start time`, `5m`, `10m`, `15m`, `30m`, or `1h` before start.
- **Android 13+ Runtime Permission Flow**: Smooth in-app permission prompt (`POST_NOTIFICATIONS`) plus a **Send Test Reminder** trigger in Preferences.
- **Automatic Alarm Sync**: Alarms reschedule automatically when tasks are added, edited, completed, deferred, or deleted, and clear cleanly on sign-out.

### 3. Recurring Daily Habits & Streak Engine
- **One-Tap Daily Check-Ins & 7-Day Dot Matrix**: Mark habits complete for today or toggle check-ins across any of the last 7 days.
- **Time-of-Day Grouping & Presets**: Filter by `Morning`, `Afternoon`, `Evening`, or `Anytime`, or bootstrap routines with starter presets.
- **Streak Calculation & Milestones**: Tracks active current streaks (keeping active streaks intact before today's check-in), historical best streaks, and progress milestones (`Spark 3d+`, `Week 7d+`, `Ritual 14d+`, `Master 30d+`).

### 4. Flow Points, Overachievement Bonuses & Celebrations
- **Priority & Focus-Weighted Scoring**: Completing tasks earns priority base points (`High` 55, `Medium` 35, `Low` 20) plus `+5 pts` per 15 minutes of focus time (up to `+40 pts`). Each habit check-in awards `+15 pts`.
- **Exceeding-Goal Bonuses**:
  - **Daily Sweep (`+50 pts`)**: Finish every scheduled task in a day (2+ tasks).
  - **Momentum Surge (`+15 pts` / task)**: Earn extra surge points for every task completed beyond 3 in a single day.
- **6 Progression Levels**: `Lv.1 Seedling` (0) → `Lv.2 Flow Seeker` (150) → `Lv.3 Momentum Builder` (400) → `Lv.4 Rhythm Master` (850) → `Lv.5 Zen Architect` (1500) → `Lv.6 DayFlow Legend` (2500).
- **8 Unlockable Badges & Confetti Overlay**: Animated Canvas confetti bursts and milestone banners fire when leveling up, sweeping a day, exceeding daily goals, or unlocking badges:

| Badge | Tier | Bonus | Unlock Criteria |
| :--- | :--- | :--- | :--- |
| **First Step** | Bronze | `+25` | Complete your first scheduled task |
| **Spark Streak** | Bronze | `+40` | Reach a 3-day habit streak |
| **Ritual Sweep** | Silver | `+60` | Check off every daily habit today |
| **Daily Sweep** | Silver | `+75` | Finish every scheduled task in a day (2+ tasks) |
| **Priority Crusher** | Silver | `+90` | Complete 3 high-priority tasks |
| **Overachiever** | Gold | `+100` | Exceed 3 completed tasks in a single day |
| **Deep Focus** | Emerald | `+110` | Complete 120+ minutes of scheduled work |
| **Week Warrior** | Gold | `+120` | Reach a 7-day habit streak |

### 5. Weekly Productivity Summary
- **Native Compose Canvas Trend Charts**: Toggle between **Trend Area/Line** and **Stacked Bars** views over the past 7 days with tap-to-inspect daily tooltips for completed tasks and habits.
- **KPI & Breakdown Cards**: Track completed tasks, habit check-ins, weekly completion rate, peak productive day, focus minutes logged, category breakdown bars, and priority completion rates.
- **Native Share Export**: Export a formatted 7-day progress and Flow Points summary via Android's share sheet.

### 6. Multi-Turn Gemini AI Coach
- **Context-Aware Streaming Chat**: Built with **Firebase AI Logic** (`Firebase.ai`) and secured by **Firebase App Check**, using live snapshots of your scheduled tasks and habit streaks.
- **4 Specialized Coach Personas**:
  - **Schedule Coach** (`gemini-4-hydrogen`) — balanced daily planning & time-blocking
  - **Quick Sprint** (`gemini-3.1-flash-lite`) — fast, crisp micro-plans
  - **Deep Strategist** (`gemini-4-carbon`) — prioritization tradeoffs & deep-work sequencing
  - **Workflow Architect** (`gemini-4-neon`) — structured habit & energy routines

### 7. Focus-Oriented Theme & Material 3 Dynamic Color
- **Everywhere Light / Dark Switcher**: Toggle between Light and Dark mode from the login screen, any tab header, or **Preferences & Account** (`System`, `Light`, `Dark`).
- **Focus Indigo & Botanical Sage Palette**:
  - **Light Mode**: Deep Focus Indigo (`#274B84`) + Restorative Botanical Sage (`#246A5B`) + Warm Amber (`#9A601B`) on low-glare cool paper surfaces (`#F7F9FC`) to support sustained concentration.
  - **Dark Mode**: Soft Focus Periwinkle (`#A6C8FF`) + Calm Night Sage (`#87D6C0`) on deep midnight slate (`#0E131B`) to minimize night eye strain.
- **Material 3 Dynamic Color Standard**: Built across `MaterialTheme.colorScheme` tokens with an optional **Material 3 Dynamic Color** switch in Preferences (`dynamicLightColorScheme` / `dynamicDarkColorScheme` on Android 12+).

---

## Architecture & Tech Stack

DayFlow follows **MVVM** with unidirectional data flow (`StateFlow` + `collectAsStateWithLifecycle`) and strict local account isolation:

| Layer | Technology / Implementation |
| :--- | :--- |
| **UI & Navigation** | Jetpack Compose, Material Design 3, `enableEdgeToEdge()`, adaptive `NavigationBar` (phones) / `NavigationRail` (tablets/foldables), `BackHandler` |
| **Typography** | Locally bundled Google Fonts (`Outfit`, `Plus Jakarta Sans`, `JetBrains Mono`) |
| **Authentication** | Local Username & Password (`LocalAuthManager`) with salted `PBKDF2WithHmacSHA256` (120,000 iterations, constant-time `MessageDigest.isEqual`) & persistent session state |
| **Local Storage** | Room SQLite (`DayFlowDatabase`) with KSP, `UserAccountEntity`, `TaskEntity`, `HabitEntity`, and JSON `TypeConverter`s |
| **Notifications** | `AlarmManager`, `BroadcastReceiver`, `NotificationCompat`, `NotificationChannel` |
| **Generative AI** | Firebase AI Logic (`Firebase.ai` streaming multi-turn chat) + Firebase App Check (`DebugAppCheckProviderFactory` / `RecaptchaAppCheckProviderFactory`) |
| **Testing** | JUnit 4 unit tests (`DateUtilsTest`, `ProductivitySummaryTest`, `RewardAndSearchTest`, `PasswordHasherTest`) |

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # App Check init, dynamic edge-to-edge theming & 4-tab scaffold
├── ai/
│   └── AppCheckInit.kt                  # Debug/Release Firebase App Check configuration
├── auth/
│   ├── LocalAuthManager.kt              # Username/password auth, demo account seeding & session state
│   └── PasswordHasher.kt                # PBKDF2WithHmacSHA256 salted hashing & constant-time verify
├── data/
│   ├── local/
│   │   └── DayFlowDatabase.kt           # Room entities, DAOs, TypeConverters & singleton DB
│   └── ScheduleRepository.kt            # Reactive Flow streams & Result-wrapped Room mutations
├── model/
│   ├── RewardEngine.kt                  # Flow Points, 6 XP levels, surge bonuses & 8 badges
│   └── ScheduleModels.kt                # ScheduleTask, DailyHabit, ThemeMode & category/priority enums
├── notifications/
│   ├── DayFlowNotificationManager.kt    # NotificationChannel & high-priority NotificationCompat builder
│   ├── TaskReminderReceiver.kt          # Alarm BroadcastReceiver
│   └── TaskReminderScheduler.kt         # AlarmManager scheduling, sync & cancellation
├── ui/
│   ├── components/
│   │   ├── EditorSheets.kt              # TaskEditorSheet (w/ tags), HabitEditorSheet & Preferences
│   │   └── RewardCelebration.kt         # Animated confetti overlay, FlowPointsPill & badge showcase
│   ├── screens/
│   │   ├── AiCoachScreen.kt             # Multi-turn Gemini Coach chat with role/model selector
│   │   ├── AuthScreen.kt                # Username/password Sign In & Create Account + theme toggle
│   │   ├── ScheduleScreen.kt            # Global search, timeline, free-slot finder & to-do history
│   │   ├── HabitsScreen.kt              # Daily habits, streak milestones & 7-day dot matrix
│   │   └── SummaryScreen.kt             # Rewards showcase, 7-day Canvas charts & shareable report
│   └── theme/
│       ├── Color.kt                     # Focus Indigo & Calm Sage Light/Dark semantic tokens
│       ├── Theme.kt                     # DayFlowTheme with M3 dynamicColor + extended colors
│       └── Type.kt                      # Outfit, Plus Jakarta Sans & JetBrains Mono type scale
├── util/
│   └── DateUtils.kt                     # Date math, free-slot finder, alarm triggers & streak engine
└── viewmodel/
    ├── AiCoachViewModel.kt              # Streaming Gemini chat, persona prompts & schedule context
    └── ScheduleViewModel.kt             # Combined UI states, global search, focus timer & rewards
```

---

## Building & Running Tests

- **Compile Kotlin & Debug Build**:
  ```bash
  gradle :app:compileDebugKotlin
  ```
- **Run Pure-JVM Unit Test Suite**:
  ```bash
  gradle :app:testDebugUnitTest --tests "com.example.DateUtilsTest" --tests "com.example.ProductivitySummaryTest" --tests "com.example.RewardAndSearchTest" --tests "com.example.PasswordHasherTest"
  ```
