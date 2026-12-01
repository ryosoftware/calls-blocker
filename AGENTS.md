# AGENTS.md — Calls Blocker

Guidance for AI coding agents working in this repository. Read this file and `PLAN.md`
before doing anything. `PLAN.md` is the source of truth for current work and progress.

## Golden rules

- **Never commit, amend, push, or open PRs.** The user reviews, tests and commits.
- Work **one point of `PLAN.md` at a time**; stop after each point for manual testing.
- Update the "Estado" of the point in `PLAN.md` when done.
- Respect accepted decisions in `PLAN.md` (do not "fix" D2 or D3).
- Do not add `android.permission.INTERNET` or network dependencies (privacy invariant).
- Do not renumber `Reason`, `Action`, `Type`, `Direction`, `NumberType` codes or change
  `@SerialName` values: they are persisted in Room and JSON backups.
- Keep `values/strings.xml` and `values-es/strings.xml` in sync.
- Do not edit generated/output dirs: `app/build/`, `build/`, `.gradle/`, `.idea/`,
  `local.properties`, `app/build/outputs/`.
- Follow existing style; avoid comments unless they add real value.

## Project

Privacy-first, on-device call screening app for Android. No internet permission.

- Package: `com.ryosoftware.calls_blocker`
- Language: Kotlin 2.4.21, JVM 17
- UI: Jetpack Compose + Material 3 (dynamic color)
- Architecture: MVVM + Repository, Dagger Hilt, Room (KSP), WorkManager
- minSdk 30, compile/target SDK 37, version 1.26 (code 26)
- Gradle 9.8.2, AGP 9.5.3, KSP 2.3.12
- Other: libphonenumber 9.0.44, kotlinx-serialization-json 1.13.0
- License: CC BY-NC-SA 4.0

## Build and verify

```bash
./gradlew assembleDebug
./gradlew lintDebug
./gradlew testDebugUnitTest   # after tests are added
./gradlew assembleRelease     # verifies R8/minify
```

Lint baseline: 0 errors (~10 warnings, some environmental). Do not introduce new errors.

## Runtime flow

1. `Main` (`@HiltAndroidApp`) creates notification channels, WorkManager config, logger.
2. `CallsBlockerService` (`CallScreeningService`) receives `onScreenCall`.
3. Incoming calls go to `Logic.isCallBlocked()`; outgoing calls are only logged and are
   **not** answered/allowed/cancelled by design.
4. `Logic` normalizes the number to E.164 and evaluates the rule pipeline.
5. `CallsBlockerService` responds via `respondToCall` and enqueues `PostServiceWorker`.
6. `PostServiceWorker` writes history, posts notifications, and starts/stops Find My Phone.

## Rule pipeline (`Logic.kt` / `RulesModule.kt`)

Order in `Logic.performTests`:

1. Hidden/unknown check (`blockHidden` / `blockUnknown`).
2. `BlockByFindMyPhoneRule` (highest priority; skipped in testing mode).
3. First-level allow rules (whitelist exact/prefix).
4. First-level block rules (blacklist exact/prefix).
5. Second-level allow rules (allow repeated calls).
6. Second-level block rules (block all, not-contact, groups, country, not-dialed,
   rejected-before, repeated, schedule, DND).

Rules are Hilt multibound into `Set<Abstract*Rule>` in `RulesModule.kt` and evaluated via
`evaluateFirst` using `flatMapMerge`. This is intentionally parallel/nondeterministic in
*which* reason wins; the blocking decision is what matters. Do not change without an
explicit request.

## Data model (Room, DB version 3)

- `numbers`: unique `(phone_number, action, type)`; `Action` block/allow; `Type` exact/prefix.
- `history`: one row per screened call; `flags` bitmask (`FLAG_CALL_SILENCED`,
  `FLAG_SKIP_CALL_LOG`, `FLAG_SKIP_NOTIFICATION`).
- `dismissed_block_suggestions`: numbers the user marked as "isn't spam".
- `schedule_rules`: day/minute ranges + `repeat_days` bitmask.
- Migrations are manual in `AppDatabase.kt`; `exportSchema = false` currently.

## Important behavior

- `notifySuggestionsFromContacts` (pref key `notify-suggestions-from-contacts`) gates
  **suggestion** notifications for contacts. It does not affect blocking, history, or
  blocked-call notifications. Default is `false`.
- Suggestion notification: posted when `reason == NONE`, number is not empty, not dismissed,
  not already in exact block/allow list, and allowed by the contacts switch.
- Blocked notification: governed by `shouldNotifyForReason` (exact/prefix toggles) and the
  block reason; it is not suppressed for contacts.
- `isContact()` requires `READ_CONTACTS`; otherwise returns false (so suggestions for
  contacts can still appear when the switch is off).
- Find My Phone runs inside `PostServiceWorker` as a foreground `mediaPlayback` worker and
  loops until stopped; uses `FindMyPhonePlayer` (Ringtone + vibration).
- Quick Settings tile `BlockAllTileService` can toggle Block All / DND / International /
  Schedule and broadcasts `ACTION_BLOCK_ALL_CHANGED`.

## Key files

| Path | Responsibility |
|---|---|
| `Main.kt` | Application, channels, WorkManager factory, permission helpers |
| `service/CallsBlockerService.kt` | CallScreeningService entry point |
| `service/callsblocker/Logic.kt` | Normalization + rule orchestration |
| `service/callsblocker/logic/RulesModule.kt` | Hilt rule bindings + `evaluateFirst` |
| `service/callsblocker/PostServiceWorker.kt` | History, notifications, Find My Phone |
| `service/BlockAllTileService.kt` | Quick Settings tile |
| `service/callsblocker/FindMyPhonePlayer.kt` | Alarm playback/vibration |
| `data/SettingsManager.kt` | SharedPreferences typed delegates |
| `data/repository/*` | Number, history, schedule, suggestions repositories |
| `data/BackupManager.kt` | JSON backup/restore via SAF |
| `data/importexport/CommaSeparatedImporter.kt` | CSV import/export |
| `ui/activities/MainActivity.kt` | Compose host, nav, top bar, multi-select |
| `ui/screens/*` | Compose screens (some very large; refactor planned) |
| `viewmodel/*` | Hilt ViewModels |

## Testing

There are no tests yet. When added, prefer:

- Pure unit tests for `PhoneUtils`, import/export parsing, schedule window math.
- Fakes/MockK for repositories/rules; Robolectric for `Context`/ContentResolver.
- Room in-memory + `room-testing` for DAOs/migrations (needs `exportSchema = true`).

## Conventions

- 4-space indentation, explicit imports, trailing commas common.
- Mix of `jakarta.inject.Inject` and `javax.inject.Singleton` exists; keep consistent
  with the file you edit.
- `PendingIntent` must be `FLAG_IMMUTABLE`; receivers use `RECEIVER_NOT_EXPORTED`.
- Foreground services declare their type; `SystemForegroundService` is mediaPlayback.
- Do not add analytics, ads, or network calls.
