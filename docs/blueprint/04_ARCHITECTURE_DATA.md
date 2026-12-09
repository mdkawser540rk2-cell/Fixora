# 04 — Engineering architecture
## 1. Platform and repository
Kotlin + Jetpack Compose Material 3, Navigation Compose, lifecycle ViewModel/StateFlow, Coroutines/Flow, Room (KSP), DataStore, WorkManager only for optional deferrable work, CameraX if needed, Android SDK public APIs, native PdfDocument. Proposed minSdk 26; compileSdk/targetSdk latest stable compatible and Play policy at build/release, verified from official docs (do not hard-code a guessed version). Gradle wrapper, Kotlin/AGP/JDK compatible version matrix, version catalog, dependency verification/locking where practical. No paid API/backend/root/Termux. Prefer small single app module with clear packages initially; split only for maintainability.

Suggested applicationId `com.fixora.app` is a placeholder; confirm uniqueness/ownership before first release. Permanent signing identity and applicationId frozen at release. Use versionCode monotonic, versionName semantic. Keep a debug suffix and use debug signing only for debug builds.

```
Fixora/
  app/src/main/java/.../fixora/
    app/                 # startup, navigation, DI container
    core/{model,ui,platform,security,io,locale}/
    data/{local,repository,backup}/
    domain/{scan,diagnostics,rules,inspection,reports}/
    feature/{home,tests,battery,storage,device,hardware,network,apk,fix,inspection,reports,settings}/
  app/src/main/res/values/ and values-bn/
  app/src/main/assets/guides/  # reviewed versioned bilingual data
  app/src/test/ and app/src/androidTest/
  docs/  # blueprint + decisions, handoff, test evidence
  .github/workflows/  # verification and signed release separated
  gradle/libs.versions.toml
```

## 2. Boundaries and control flow
Compose → ViewModel (immutable UiState + events) → use case → repository/provider → Android public APIs or Room. Platform providers injected via interfaces; test fakes never wired into release. Use lifecycle-aware StateFlow collection; isolate I/O and CPU-heavy hashing from main thread; bounded concurrency, structured cancellation, cleanup in finally. Centralized typed errors for unsupported, denied, unavailable, timeout, invalid input, disk full and system error. No `catch Throwable` swallowing cancellation. Build state per feature; process death reloads persisted scan or draft; not a global service singleton holding Activity.

| Provider | Responsibilities |
|---|---|
| BatteryProvider | Raw values + support/source, sampling policy |
| DeviceProvider | Build, RAM, storage, display, uptime, thermal |
| HardwareSession | Start/stop resources per user action, manual result |
| NetworkProvider | Local connection facts + cancellable optional probes |
| ApkInspector | Scoped URI, bounded copy/hash/metadata/verification |
| RuleEngine | Pure matching of facts + symptoms, stable rule precedence |
| ReportRepository | Transactional snapshots, query, retention, export |
| BackupService | Validate, stage, preview, transaction import |

## 3. Data contract
Use UUID record keys, UTC epoch millis, displayed in locale/time zone, stable enum codes (not ordinal), integer raw units where meaningful. Unknown value null with reason, never fabricate. Each report uses immutable snapshot; later tests don't mutate old results.

| Entity | Fields / relationships |
|---|---|
| Scan | id, kind, startedAt, endedAt?, state, appVersion, deviceSummary, coverage |
| DiagnosticResult | id, scanId FK, testId, status, method, observedAt, rawValue?, unit?, source, reasonCode?, guideIds, detailsVersion |
| BatterySample | id, observedAt, percent?, tempDeciC?, voltageMv?, currentUa?, chargingStatus, sourceFlags |
| Inspection | id, scanId?, alias?, createdAt, state, updatedAt |
| InspectionStep | inspectionId + stepId composite PK, status, method, timestamp, note? |
| FixAttempt | id, guideId, guideVersion, scanId?, stepProgress, outcome, retestScanId?, updatedAt |
| Guide | stable id, revision, locale, symptomIds, conditions, steps, source, applicability |
| UserPreferences | DataStore: locale, theme, monitoringOptIn, sampling interval, retention, privacy choices |

Indexes: scans startedAt; diagnostic result scanId/testId; samples observedAt; inspection status; fix updatedAt. Foreign keys cascade only on explicit deletion. Avoid large media BLOBs, store temporary private cache. Room schema export committed; migrations tested from every published schema; no destructive migration fallback in release. Transactional insert/finish/cancel and import. Backup manifest: format `fixora-backup`, schemaVersion, appVersion, exportedAt, records, checksum of canonical payload for corruption detection (not authenticity), explicit size/count limits. Reject unknown newer schema, invalid enum, duplicate conflicting IDs, malformed JSON, oversized input; preview then transaction. Replace only with explicit confirmation; merge by stable ID with conflict summary; no silent overwrites. Archive older schema fixtures.

## 4. Background and performance
Default no monitoring. Optional work uses unique named WorkManager request, min platform interval 15 min and inexact timing; disable cancels unique work, prune samples; no always-on service in P0. Avoid polling loops and wakelocks; while screen active, update dynamic facts at bounded cadence (e.g. 2–5s) only when useful. Release sensors on lifecycle stop. Measure cold start, memory and APK size on real low-end hardware; targets: startup <2s p50 on chosen test phone, base APK <25 MB if verifier permits, no obvious jank, no ANR. These are targets, not guaranteed metrics. Record actual build/device/method and explain misses.
