# 07 — QA, CI and Android-only release
## Test layers
Unit: result statuses, unit conversion, API guards, rules, time/retention, parser limits, APK compatibility, migrations, backup validation. Instrumented: Room, DataStore, navigation, runtime denial, lifecycle recreation, process death, SAF, export, actual test controls. Device: physical sensors/camera/audio/touch, charging, GPS, OEM settings, low memory, offline, upgrade. Accessibility: TalkBack, font 200%, touch targets, contrast, keyboard/switch where relevant, color-independent status. Security: manifest, dependency advisories, secrets, malicious files, exported components, network traces, signing fingerprint.

| Matrix | Coverage |
|---|---|
| API 26 / 28 emulator | minSdk + legacy paths |
| API 29 / 30 emulator | scoped storage / thermal / package visibility |
| API 31 / 33 emulator | runtime changes and notification permission |
| API 34 / 35 / latest stable emulator | edge-to-edge and latest policy/permission behavior |
| Actual owner phone | Android model/OS recorded; full guided checks and update test |
| Additional OEM physical if available | Samsung, Vivo/Oppo, Xiaomi/Redmi; report NOT RUN if unavailable |
| Screen / locale | compact 320dp, typical 360–480dp, tablet/landscape, BN/EN, light/dark, large font |
| Fault scenarios | denial/revoke, unsupported sensor, process death, airplane mode, low disk, malformed APK/backup, canceled file picker |

Test evidence table in `acceptance_matrix.csv`; all entries are PLANNED_NOT_RUN. Update result, actual date, device/API, command/log link, issue and disposition after execution. A skipped critical P0 test prevents production-ready claim; if physical devices unavailable, release as beta/RC with explicit gaps.

## CI workflow contract
PR verification: checkout pinned action, setup compatible JDK, Gradle wrapper validation, dependencies/cache with safe keys, `./gradlew --no-daemon :app:assembleDebug :app:lintDebug :app:testDebugUnitTest`; add release lint and instrumentation as project supports. Separate emulator job and upload test logs even on failure. No privileged secrets for fork PRs. Pin action versions/SHAs and keep dependency graph/licensing audit. Release owner-approved workflow: secure keystore material from secrets, `:app:assembleRelease` and optional `:app:bundleRelease`, run apksigner verify --verbose --print-certs, sha256sum, upload signed artifacts and evidence; cleanup keystore in runner. Names may change with module setup; test exact tasks in Batch 01. No automatic deployment from failing CI. Free hosted runner limits must be checked; do not start paid overages.

## Owner release checklist (Android only)
1. In Chrome open GitHub repository and Actions (desktop site if needed), open the latest verified run, inspect lint/tests and download artifact/Release APK. Do not install debug APK over release.
2. Save original version + local backup, check actual release filename, version and trusted certificate SHA-256 from prior build. Compare APK SHA-256 with trusted release manifest when possible. Download from official repo only.
3. Install APK after enabling install permission for trusted browser/file manager temporarily if required. Don't disable Play Protect or bypass developer verification. If install fails, record OS/version/error; use safe diagnostics. Turn off installation permission after install if not needed.
4. First install: test language, light/dark, scan, denied permissions, hardware, offline fix, APK compare, export/restore. Upgrade test: install earlier release with sample records, then new release using same key/package; verify records and settings intact. Test rollback via backup/recovery; Android generally blocks version downgrade, so plan forward fix rather than uninstalling with data loss.
5. Keep release notes, APK, SHA-256, certificate fingerprint, CI URL and actual device test evidence. Never distribute signing key or passwords. Release only after owner sign-off.

## Release gates
All P0 implemented with real data; no critical/high unresolved security findings (document audited exceptions); lint/errors, unit/build/instrumentation results documented; migration and restore pass; signed fingerprint matches; no accidental permissions/analytics; privacy notice matches final behavior; no unapproved external costs; visual review pass. Play submission separate and owner-funded only if chosen. Public sideload policy and regional developer verification checked at release.
