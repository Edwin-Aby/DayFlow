# DayFlow — Focus-First Daily Planner, Focus Sanctuary, Habit Streaks & Free Qwen AI Coach

> **Shape your day with clarity.** DayFlow is a Material Design 3 Android productivity app built with **Kotlin** and **Jetpack Compose** that blends animated chronological time-blocking (`TaskViewModel`), a dedicated **Focus Sanctuary** (`FocusScreen`) with Zen Mode and box breathing, global `#tag` search, local alarm reminders, recurring habit streaks, gamified Flow Points & celebrations, animated weekly analytics, and a **Free Streaming Qwen AI Coach** (Cloudflare Worker proxy + optional personal BYOK key).

## Screenshots

| Today (night, dark) | Today (night, light) | Swipe + Undo | Focus | Widget |
|---|---|---|---|---|
| ![Today dark](docs/screenshots/today.jpg) | ![Today light](docs/screenshots/today-light.jpg) | ![Swipe and undo](docs/screenshots/swipe-undo.jpg) | ![Focus](docs/screenshots/focus.jpg) | ![Widget](docs/screenshots/widget.jpg) |

## Design

- **Liquid Lens glass**: the floating bottom bar blurs the content scrolling behind it (real backdrop blur on Android 12+, frosted tint on older versions) with a lens that springs between tabs and stretches as it travels.
- **Living colour**: background aurora and the *Up next* hero follow the time of day (dawn peach, day sky, evening violet, night indigo) and drift slowly; Android's *Remove animations* setting freezes them.
- **Premium type**: Outfit (headings) + Plus Jakarta Sans (UI), every weight a real font file, tabular digits so timers and counters never jiggle. Fonts: SIL Open Font License, see `app/src/main/assets/licenses/`.
- **Motion with meaning**: staggered section entrance, rolling numbers, spring check-offs, tasks glide when completed, live progress on the current task.
- **Gestures**: swipe a task right to complete it, left to move it to tomorrow; *Up next* has **+15m** snooze; complete / snooze / defer can be undone from the snackbar.

## What's new (v2)

- **Today home**: greeting, *Up next* card with one-tap **Start focus / Done**, daily progress (tasks, focus minutes, habits), habit check-offs and the rest of today at a glance. Points & badges open from the progress card.
- **Quick add**: type a whole task in one line and see it understood before you save:
  `Gym tomorrow 6pm 45m #health !high` · `Standup weekdays 9am 15m` · `Team sync every monday 10am`
  (dates: today/tomorrow/weekday/"next fri"; times: 6pm, 18:00, noon, "at 6"; durations: 45m, 1h30m, 1.5h; `#tags` (a tag naming a category sets it); `!high/!med/!low`; repeat: daily, weekdays, weekly, every monday). With no time it goes into your next free slot.
- **Recurring tasks**: Repeat → every day / weekdays / every week, in the editor or quick add. Editing one occurrence keeps the series; deleting asks *only this one* or *this and future*.
- **Home-screen widget**: next tasks with tap-to-complete and habit check-offs, updating live. Add it from **Profile → Add to home screen**.
- **Backup & restore**: Profile → *Back up* writes a JSON file you choose (Downloads, Drive…); *Restore* merges it into your account (nothing deleted, no passwords in the file).
- **Clean, minimal design**: flat surfaces, consistent type, 5 clear tabs (**Today · Plan · Focus · Habits · Coach**), search & filters tucked behind a button, no always-animating background (better battery).
- **AI Coach**: shows whether the AI server is actually ready (not just "connected"), explains setup when it isn't, Retry no longer duplicates messages, and models updated after Groq retired the old ones.

## Download the APK

Every push to `main` runs **Build and Release DayFlow APK** (GitHub Actions) and publishes a GitHub Release with the APK attached: open the repo's **Releases** page and download `DayFlow-*.apk`. You can also run it by hand from **Actions → Build and Release DayFlow APK → Run workflow**, or push a tag such as `v2.0.0`.

Without signing secrets the workflow builds a debug-signed APK (installs fine, but can't go on the Play Store). For a signed release, add repository secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD` and `RELEASE_KEY_PASSWORD`.

## AI Coach setup (free, ~3 minutes)

The coach talks to the Cloudflare Worker in [`proxy/cloudflare-worker.js`](proxy/cloudflare-worker.js), which holds the AI key so it is never inside the APK.

1. Create a free key at **aistudio.google.com/apikey** (Google Gemini, starts with `AIza`). A Groq key (`gsk_…`, console.groq.com) or OpenRouter key (`sk-or-…`) also works; the worker detects the provider from the key.
2. Cloudflare dashboard → **Workers & Pages → dayflow → Settings → Variables and Secrets** → add a **Secret** named `AI_API_KEY` with that key → Deploy.
3. In the app, open **Coach → Check again**. The status changes to *Free AI coach ready*.

Optional Text variables `MODEL_FAST`, `MODEL_BALANCED`, `MODEL_DEEP` override the model per tier (Gemini default `gemini-flash-lite-latest` / `gemini-flash-latest`; Groq default `openai/gpt-oss-20b` / `openai/gpt-oss-120b`), so a model retirement can be fixed from the dashboard without an app update. Users can also skip the server and paste their own key in **Coach → Configure**.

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

### 1. Living Time-Blocked Daily Schedule & `TaskViewModel`
- **Dedicated `TaskViewModel`**: Manages reactive `StateFlow` task lists, completions, inline edits, duplicates, deferred moves, **Undo Delete** snackbar restoration, and one-tap **Move Overdue Tasks to Today** catch-up.
- **Swipe Gestures & Animated Timeline**: Swipe right on any task card to **Complete / Reopen**, swipe left to **Defer to Tomorrow (+1d)**, and watch items reorder smoothly with a pulsing live **NOW** timeline beacon and time-of-day gradient hero ring.
- **Interactive 7-Day Strip & Calendar Picker**: Animated date slide transitions, one-tap jump back to **Today**, or Material 3 `DatePickerDialog` for any date.
- **Global Search Bar & Multi-Filter Engine**: Search across **All Dates** or **This Day** by task title, notes, category, priority, or `#tag`, combined with **Category** and **Priority** filters.
- **Smart Free-Slot Finder & Recent To-Do History**: Detects your next open 30+ minute gap with a one-tap **Book** shortcut and maintains a collapsible **Recent To-Do History** card.

### 2. Atmospheric Focus Sanctuary (`FocusScreen`)
- **Breathing Countdown Dial & Rolling Digits**: Animated Canvas progress ring with a soft pulsing radial glow while active and rolling vertical `MM:SS` digit transitions.
- **Zen Mode Toggle**: Collapse secondary dashboard cards cleanly during active sessions so only the dial, intention banner, and timer controls stay on screen.
- **Presets & Custom Durations**: Choose **Sprint (15m)**, **Pomodoro (25m)**, **Deep Work (50m)**, **Reset Break (5m)**, or slide to any custom duration (5–90m).
- **Task Queue Binding & 4-4-4 Box Breathing Reset**: Link any pending task from Today's Focus Queue, set a session intention, toggle optional completion chime audio, and track sessions against an adjustable daily focus goal (`60m`, `90m`, `120m`).

### 3. Security, Authentication & Workspace Authorization
- **4 Sign-In Methods**:
  - **Password** (salted `PBKDF2WithHmacSHA256`, 120,000 iterations, constant-time `MessageDigest.isEqual`)
  - **Quick PIN** (4–8 numeric digits, separately salted and PBKDF2-hashed)
  - **Recovery Key** (`DF-XXXX-XXXX-XXXX` personal key with optional inline password reset)
  - **Device Lock Unlock** (Android `KeyguardManager` biometric/pattern/screen-PIN verification, opt-in per account)
- **Brute-Force Lockout Protection**: Automatic 30-second cooldown after 5 consecutive failed sign-in attempts.
- **Authorized Workspace Isolation & Backup Hardening**: `ScheduleRepository` verifies that every read and mutation matches the active authenticated `LocalUserSession.userId`, while `android:allowBackup="false"` and explicit `backup_rules.xml` / `data_extraction_rules.xml` exclusions keep credentials, Room data, and personal AI keys on-device.

### 4. Local Task Reminder Notifications
- **On-Device Alarm Scheduling**: Uses `AlarmManager` (`setExactAndAllowWhileIdle` with `setAndAllowWhileIdle` fallback) and `TaskReminderReceiver`.
- **Configurable Lead Times**: `No reminder`, `At start time`, `5m`, `10m`, `15m`, `30m`, or `1h` before start.
- **Android 13+ Runtime Permission Flow**: Smooth `POST_NOTIFICATIONS` prompt plus a **Send Test Reminder** action in Preferences.

### 5. Recurring Daily Habits & Flow Rewards
- **7-Day Habit Matrix & Streaks**: Filter by `Morning`, `Afternoon`, `Evening`, or `Anytime`, toggle check-ins with tactile spring pops, animated reordering, and pulsing active streak flames.
- **Flow Points & Overachievement Bonuses**: Rolling Flow Points counter, priority-weighted task points, `+50 pts` **Daily Sweep** bonus, `+15 pts/task` **Momentum Surge** bonus when exceeding 3 tasks in a day, 6 progression levels, 8 unlockable badges, and animated confetti overlays.

### 6. Animated Productivity Summary & Free Qwen AI Coach
- **Native Compose Canvas Analytics**: Sweep-animated **Trend Area/Line** and **Stacked Bars** charts, animated category donut chart, and shareable text summary export.
- **Streaming Qwen AI Coach (`QwenStreamClient`)**: Zero-lock-in OkHttp SSE streaming client supporting:
  1. **Free Public Proxy Mode** (recommended for GitHub APK releases): Deploy the bundled [`proxy/cloudflare-worker.js`](proxy/cloudflare-worker.js) once on Cloudflare Workers (free tier) with your server-side `AI_API_KEY` secret and set `DEFAULT_COACH_PROXY_URL` in `app/build.gradle.kts` (or paste it in **Preferences & Security -> AI Coach Connection**).
  2. **Optional Personal API Key (BYOK)**: Power users can paste their own key in **Preferences & Security** for **Qwen (Alibaba Cloud DashScope Intl)**, **OpenRouter (`:free` Qwen models)**, or **Groq**. Keys stay strictly on-device (`dayflow_coach_prefs.xml` excluded from cloud backup).
- **One-Tap Schedule Application**: When the Coach proposes time blocks (e.g. `- [25m] Draft design spec`), tap the generated **Apply** chip directly on the chat bubble to insert it into your next open slot on today's schedule.
- **4 Coach Personas**: **Schedule Coach** (`qwen-plus`), **Quick Sprint** (`qwen-turbo`), **Deep Strategist** (`qwen-max`), and **Workflow Architect** (`qwen-plus`).

---

## Deploying the Free AI Coach Proxy (Cloudflare Workers — ~2 Minutes)

So anyone who downloads your GitHub release APK gets the AI Coach immediately with **zero user setup** and **zero exposed keys** in your repository:

1. Connect your GitHub repository in [dash.cloudflare.com](https://dash.cloudflare.com) -> **Workers & Pages** -> **Create** (or import an existing repo). The bundled [`wrangler.toml`](wrangler.toml) points Cloudflare directly to [`proxy/cloudflare-worker.js`](proxy/cloudflare-worker.js), so `npx wrangler deploy` from `/` works automatically.
2. Under the Worker's **Settings -> Variables and Secrets**, add an encrypted **Secret**:
   - Name: `AI_API_KEY`
   - Value: Your OpenRouter (`sk-or-...`), Alibaba Model Studio, or Groq (`gsk_...`) key *(OpenRouter keys automatically route to `:free` Qwen models)*.
3. Visit your Worker URL (`https://dayflow.<your-subdomain>.workers.dev`) in a browser—you should see `{"ok":true,"configured":true,...}`.
4. Paste that Worker URL into `DEFAULT_COACH_PROXY_URL` in `app/build.gradle.kts` before releasing, **or** paste it anytime inside **Preferences & Security -> AI Coach Connection** in the app.

---

## Architecture & Project Structure

```text
proxy/
└── cloudflare-worker.js                 # Zero-key-in-APK streaming proxy with per-IP rate limiting

app/src/main/java/com/example/
├── MainActivity.kt                      # Directional tab transitions, haptic feedback, 5-tab scaffold & Undo Snackbar
├── ai/
│   ├── CoachConfigStore.kt              # Proxy URL + BYOK provider presets (Qwen, OpenRouter, Groq)
│   └── QwenStreamClient.kt              # OkHttp SSE streaming & HTTP error formatting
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
│   │   ├── EditorSheets.kt              # TaskEditorSheet, HabitEditorSheet & Preferences + AI Coach Connection sheet
│   │   └── RewardCelebration.kt         # Animated confetti overlay, rolling FlowPointsPill & badge showcase
│   ├── screens/
│   │   ├── AiCoachScreen.kt             # Streaming Qwen Coach chat, pulsing dots & one-tap task apply chips
│   │   ├── AuthScreen.kt                # 4-method Sign In, Create Account & one-time Recovery Key dialog
│   │   ├── FocusScreen.kt               # Focus Sanctuary: breathing dial halo, Zen Mode & box breathing
│   │   ├── HabitsScreen.kt              # Daily habits, pulsing streak flames & spring 7-day dot matrix
│   │   ├── ScheduleScreen.kt            # Swipe-to-complete/defer, pulsing Now beacon, search & history
│   │   └── SummaryScreen.kt             # Rewards showcase, sweep-animated Canvas charts & shareable report
│   └── theme/
│       ├── Color.kt                     # Focus Indigo & Calm Sage Light/Dark semantic tokens
│       ├── Theme.kt                     # DayFlowTheme with M3 dynamicColor + extended colors
│       └── Type.kt                      # Outfit, Plus Jakarta Sans & JetBrains Mono type scale
├── util/
│   └── DateUtils.kt                     # Date math, free-slot finder, alarm triggers & streak engine
└── viewmodel/
    ├── AiCoachViewModel.kt              # Streaming Qwen/BYOK chat & action-item parser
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
- **Automated GitHub Releases APK Workflow**: `.github/workflows/android-release.yml` automatically runs unit tests, builds the APK, and attaches it to a GitHub Release whenever pushed to `main`/`master` or a `v*` tag.
