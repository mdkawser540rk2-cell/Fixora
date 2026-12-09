# 02 — Brand & premium human-designed UI/UX
## 1. Visual direction
A practical precision instrument, not a template dashboard. Brand personality: calm, trustworthy, compact, helpful. Clean warm-white background, deep teal ink, one restrained accent. No gradient blobs, glassmorphism, neon, giant decorative hero, emoji navigation, repetitive rounded cards, AI sparkle icons, animated fake scanning or marketing copy inside utility screens. No decorative health gauge. Use purposeful whitespace, aligned edges, clear hierarchy and human-written copy. Premium means quality and clarity, not visual noise.

| Token | Light | Dark | Use |
|---|---|---|---|
| Background | #F5F7F5 | #101715 | Main canvas |
| Surface | #FFFFFF | #18221F | Sheets / active groups |
| Ink | #172C27 | #EAF2EE | Primary text |
| Muted | #51645C | #A9BAB2 | Supporting text |
| Primary | #17634F | #8DD9B9 | Main action, selection |
| On primary | #FFFFFF | #122B21 | Action text |
| Border | #D9E2DC | #34433D | Dividers |
| Warning text | #815500 | #F4CC80 | Check required |
| Error text | #A52B35 | #FFB4AB | Problem detected |
| Success text | #17634F | #8DD9B9 | Confirmed normal |

Typography: Android system sans, Bengali fallback verified on device; optionally bundle Noto Sans Bengali only with OFL license and review APK size. 28sp screen title, 22sp key metric, 18sp section title, 16sp body, 14sp row support, 12sp metadata; no tiny labels for essential info. BN line height ~1.5; use tabular numerals where supported. Spacing 4/8/12/16/20/24/32dp; content padding 20dp (16dp compact), dividers rather than excessive cards. Shape 8dp controls, 12dp grouped surfaces, 16dp sheets; icons 24dp consistent outline, 48dp touch targets. Brand mark concept: single continuous F/diagnostic line, no shield-plus-sparkle cliché; final vector asset after owner approval. Launcher adaptive icon foreground + solid background, monochrome variant when supported. No dynamic color by default to preserve brand; optional later.

## 2. Navigation / screen hierarchy
Five bottom destinations: Home, Tests, Fix, Reports, Settings. BN: হোম, পরীক্ষা, সমাধান, রিপোর্ট, সেটিংস. Header has wordmark/title only plus context-specific action (help/export only where relevant). No duplicate Settings in header. Secondary screens use back arrow and title; bottom nav hidden for focused tests, file picker, inspection steps; preserve navigation state. Edge-to-edge safe insets; content never obscured by keyboard or gesture bar. Search belongs in Fix center, not global header. Large screens use rail / two-pane where appropriate; no landscape clipping.

| Screen | Content order / emphasis | Interaction & fallback |
|---|---|---|
| Onboarding | Wordmark → what it can/cannot do → language → start | No forced registration, no blanket permissions; skip |
| Home | Title → last check summary → primary scan CTA → issues to review → common actions → recent report | First launch says “এখনও পরীক্ষা করা হয়নি”; no dummy metrics |
| Scan running | Current test + completed/total + cancel | Real progress only; cancel preserves completed results as partial; no full-screen spinner forever |
| Scan result | Counts by status → highest-priority issues → measured facts and timestamp → re-test / details | Unknown separate; no score; show actual coverage |
| Tests hub | Featured guided inspection → grouped device/battery/storage/network/APK/hardware/security rows | Search optional; permissions on demand only |
| Battery | Charge value and charging state → temp/voltage/current if available → history → relevant fixes | “তথ্য পাওয়া যায়নি”, chart only after real samples |
| Storage | Used/free + volume name → selected files and filters → review selection | Never show fake category breakdown; preview before delete, system consent |
| Hardware | Checklist + expected time as optional estimate → selected test | Step wizard; instruction, actual stimulus, explicit pass/fail/skip; stop camera/audio immediately |
| Touch/display | Fullscreen test canvas, clear exit affordance | No lock-in; safe brightness; dead pixels user-verified |
| Network | Connection facts → explicit online test → result + endpoint/time → guide | Offline/captive portal/timeout distinct; no “internet booster” |
| APK inspector | Select APK → summary → signing/compatibility details → compare | Show signer vs cryptographic verification separately; never auto-install |
| Fix center | Search → common symptoms → categories | Human-written local guides, no pretend AI chat |
| Fix guide | Symptom → what checked → likely causes → steps → retest | Settings intent with fallback; user can mark resolved/not resolved |
| Inspection | New inspection → numbered checklist → report preview | Pause/resume; skipped ≠ passed; explicitly not certified |
| Reports | Recent reports list with date/type/status; filter | Empty state suggests first scan; preview, share, export, delete |
| Settings | Language, theme, accessibility, monitoring opt-in, privacy/data, about/licenses | Clear data confirmation; backup/restore; no hidden telemetry |

## 3. Copy, feedback and accessibility
Status labels: স্বাভাবিক / নজর দিন / সমস্যা পাওয়া গেছে / তথ্য পাওয়া যায়নি / অনুমতি নেই / পরীক্ষা হয়নি. Color plus icon plus label, never color alone. Say “চার্জিং কারেন্ট এই ফোনে পাওয়া যায়নি” not “AI is analyzing”. Avoid blame and unsupported urgency. Errors explain next step; snackbar only for transient confirmations; inline message for recoverable errors; destructive action requires confirmation. Loading uses real progress and reasonable cancel/timeout. No generic “Something went wrong” when a precise reason exists. TalkBack labels/state descriptions, logical focus order, 48dp targets, 4.5:1 normal-text contrast target, large-font layout (up to 200%), reduced motion, no required animation. Locale switching retains current task. Use system dialogs for permissions and file picking.

## 4. Design implementation contract
Create theme + tokens + reusable `PrimaryAction`, `StatusLabel`, `DiagnosticRow`, `SectionHeader`, `EmptyState`, `PermissionExplanation`, `ResultSummary`, `TestStep`, `ReportRow`. Use previews for normal/loading/empty/denied/unsupported/error/long BN and light/dark. Snapshot screens with fake providers only in debug/test; no demo values in release. Elevation 0–2dp, no shadows on every item. Motion 120–220ms when meaningful, honor animator scale; no infinite decorative animation. Verify at 320dp and 360–480dp, tablet, font scaling, landscape, TalkBack. Review screenshots at each batch; don't postpone design quality to final batch. `10_UI_REFERENCE.html` is a layout/copy reference, not final app or production code.
