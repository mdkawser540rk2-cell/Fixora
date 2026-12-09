# 06 — Batch roadmap (large, safe updates)
Every batch is a self-contained source delivery with evidence, no placeholder production screens, no data loss, no unrelated changes. Commit UI/UX improvements in the same batch as feature code. Keep backlog for deferred issues; don't mark unsupported features complete unless graceful unsupported behavior is the agreed spec.

| Version / batch | Implementation | Exit gate |
|---|---|---|
| V0.1.0 · 01 Foundation | Verify toolchain/package/name; scaffold native app, theme, navigation, BN/EN, Room/DataStore, provider interfaces, CI, preview/test fixtures, first real Home/Settings states | Clean build, debug APK, smoke launch, locale/theme tests, initial UI screenshots; no fake metrics |
| V0.2.0 · 02 Core diagnostics | F01/F02/F03/F04/F11: real battery, memory/storage, thermal, device facts, scan snapshots, cancellation and history foundations | API guard tests, unsupported/denied/cancel tests, device/emulator evidence, Room migration |
| V0.3.0 · 03 Hardware + inspection | F05/F10: hardware tests, checklist, pause/resume, lifecycle cleanup, report draft | Camera/mic/sensor tests on actual device where possible; unavailable explicit; no retained media |
| V0.4.0 · 04 Network + APK | F06/F08: local facts, optional probes, APK metadata/hash/signature, compare, malformed input guards | Offline/timeout fixtures and signed/tampered APK corpus, package visibility fallback; no auto-install |
| V0.5.0 · 05 Smart Fix | F09: offline rule engine, curated 30 guides target, BN/EN, search, OEM notes, settings links, re-test | Guide source review, rule tests, no AI API, no risky one-click fixes |
| V0.6.0 · 06 Privacy + reports | F07/F12: privacy center, report export, history, backup/restore, optional P1 only if approved | PDF Bengali legibility, import/migration/rollback, redaction, security review |
| V0.9.0 · 07 Polish & optimization | UI design consistency audit; dark/large text, accessibility, startup/RAM/size, device matrix, optional P1 review | No visual placeholders; all P0 traceability, benchmark records, physical phone tests; defer nonessential P1 |
| V1.0.0-RC → V1.0.0 · 08 Release | Full regression, security/dependency/license audit, signed production build, update/restore verification, Android-only install guide | All release gates with actual evidence; no new feature; signed fingerprint, APK hash, owner acceptance and explicit untested areas |

## Batch delivery template
- Version, base commit, source revision and changes; include updated README, changelog, test evidence, migration notes, actual APK if built, SHA-256 when available.
- Preserve previous working features, database schema compatibility, language resources, signing certificate, applicationId. Do not overwrite repository without inspecting current branch; use PR/review or owner-approved push.
- Build/lint/unit tests, targeted instrumented test, screenshots (light/dark and BN/EN representative), dependency/manifest diff; label each PASS/FAIL/NOT RUN with evidence. Failure blocks next batch until resolved or explicitly accepted as deferred non-P0.
- Record exact commands and CI run URL if available, artifacts and known issues. A GitHub Actions green build alone doesn't prove physical hardware tests.
- For each next chat attach latest complete source ZIP + this blueprint or accessible repository commit; include handoff. Do not rely on model memory alone.

## Change control
Scope freeze P0 after Batch 01; feature suggestions go to backlog. Security/compatibility fixes allowed with tests. New permission, paid service, renamed package, signing change, data collection or new dependency with meaningful risk needs owner approval. If current tools cannot build/push/test, deliver source/patch and exact commands; no false claims. Release only after independent owner device check.
