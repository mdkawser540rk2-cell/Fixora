# Batch 01 — verification report
Date 2026-12-09. Source candidate; release gate **BLOCKED**.

| Check | Result | Evidence |
|---|---|---|
| Blueprint review | PASS | all 14 original files retained; DECISIONS.md |
| Kotlin core contract smoke | PASS 10/10 | evidence/contract-smoke.txt; compiled with local Kotlin 1.9.0 and JDK21, independent of Android build |
| Static source checks | PASS 21/21 | evidence/static-checks.txt: XML, source permissions, backup, exported component, localization, contrast, pins, no bundled secrets/keys |
| Shell script syntax | PASS | evidence/shell-check.txt |
| Gradle bootstrap attempt | FAIL (environment) | evidence/android-build-attempt.txt; exit 6, DNS services.gradle.org |
| Android assembleDebug | NOT RUN | Gradle distribution not available, no Android SDK |
| Android lint Debug / Release | NOT RUN | blocked before Gradle task invocation |
| Gradle JUnit | NOT RUN | six JUnit tests provided, distinct from standalone smoke |
| Room schema generation, transaction and DataStore instrumented | NOT RUN | Android test code provided; generated JSON not fabricated |
| APK packaged manifest/security | NOT RUN | source manifest checks only; CI packaged manifest gate provided |
| Dependency resolution / CVE / licensing | NOT RUN | fixed versions and dependency tree CI only; no actual vulnerability scan |
| BN/EN / theme / navigation runtime | NOT RUN | instrumented suite provided; UX01 remains PLANNED_NOT_RUN |
| Screenshot and visual/accessibility inspection | NOT RUN | no Android SDK, emulator or physical device here; debug previews provided |
| APK/signature/hash | NOT RUN | no APK generated, no certificate; CI verifies debug APK |
| GitHub Actions | NOT RUN | workflow source only; repository not supplied |

## Reproduction
See README. Standalone smoke: `kotlinc app/src/main/java/com/fixora/app/core/Contracts.kt tools/ContractSmoke.kt -include-runtime -d /tmp/fixora-smoke.jar && java -jar /tmp/fixora-smoke.jar`. Static: `python3 tools/check_source.py`. Shell: `bash -n gradlew && bash -n tools/emulator_test.sh`. Android: `bash gradlew --no-daemon :app:assembleDebug :app:lintDebug :app:lintRelease :app:testDebugUnitTest`. Android instrumented: `bash gradlew --no-daemon :app:connectedDebugAndroidTest`.

## Manual UI gate
Record owner device/model/API, screen width, BN/EN, all three theme modes, first start and skip, no second Settings entry, 5 tabs and back behavior, language/theme survives process death, airplane mode and no permission prompts, no fake diagnostic values, actual empty report, 320dp/landscape/tablet, font 200%, TalkBack focus/selected state and screenshots. Confirm no clipping; all real device checks currently NOT RUN. API 26 and 35/36/37 coverage pending. Do not mark UX01 passed using static checks. No production release/next batch until build, lint, tests and UI gate verified.

## Final verification revision 2
See [FINAL_VERIFICATION.md](FINAL_VERIFICATION.md) for latest local rerun, CI changes, blockers and evidence. Android gates remain NOT RUN.
