# 09 — New chat handoff
## প্রথম নতুন চ্যাটে ZIP attach করে নিচের command দিন

> Fixora V0.1.0 — Batch 01 Foundation & Premium Brand UI Development শুরু করুন। সংযুক্ত Fixora Project Blueprint ZIP সম্পূর্ণ পড়ুন, বিশেষত 00_README, 02_BRAND_UI_UX, 03_FEATURE_SPEC, 04_ARCHITECTURE_DATA, 06_ROADMAP, 07_QA_RELEASE, design_tokens.json ও 10_UI_REFERENCE.html। Kotlin + Jetpack Compose native Android project তৈরি করুন। প্রস্তাবিত মিনিমাম Android 8 (API 26) ও বর্তমান compatible stable SDK/Gradle/JDK যাচাই করুন। Fixora-এর প্রিমিয়াম human-designed UI তৈরি করুন: no AI vibe, gradients, glassmorphism, fake health score, decorative cards or dummy production data; clean hierarchy, restrained teal brand, BN/EN, light/dark, accessible UI, five bottom tabs ও header-এ duplicate settings নয়। Offline-first, no account, no backend, no paid API, no root, least permissions। Room/DataStore, navigation, provider interfaces, real empty/unsupported states, secure CI scaffold ও initial tests তৈরি করুন। কেবল Batch 01 scope বাস্তবায়ন করুন; পরবর্তী মডিউল production-ready বলে দেখাবেন না। Build/lint/test সম্ভব হলে চালান, evidence দিন; না হলে NOT RUN ও reproducible commands দিন। Source ZIP, README, version/changelog, UI screenshots (সম্ভব হলে), test report, এবং পরবর্তী batch-এর জন্য HANDOFF.md দিন। বিদ্যমান Android ফোন থেকেই পরিচালনার নির্দেশনা বাংলায় দিন। কোনো paid service বা production signing secret তৈরি/প্রকাশ করবেন না। Package ID final করার আগে owner confirmation/availability note দিন।

## পরবর্তী ব্যাচের সংক্ষিপ্ত command
> Fixora-এর সংযুক্ত সর্বশেষ Source ZIP/commit ও HANDOFF.md এবং মূল Blueprint পড়ুন। পূর্ববর্তী ব্যাচের প্রমাণ যাচাই করে 06_ROADMAP-এর নির্ধারিত পরবর্তী বড় ব্যাচ শুরু করুন। বিদ্যমান ফিচার, data migrations, package ID, signing identity ও UI brand অক্ষত রাখুন। Acceptance matrix অনুযায়ী regression/security/UI audit চালান। FAIL/NOT RUN আলাদা করে দেখান। পরবর্তী Source ZIP ও handoff দিন। কোনো অসম্পূর্ণ কাজকে PASS বলবেন না।

## প্রতিটি source ZIP-এ HANDOFF.md template
```
Project: Fixora
Version / Batch:
Base version / commit:
Current commit / source ZIP SHA-256:
Toolchain versions / applicationId:
Implemented feature IDs:
Acceptance tests: PASS / FAIL / NOT RUN + evidence
Actual hardware / emulator coverage:
UI changes and screenshot paths:
Schema version and migrations:
Dependency / permission changes:
APK build type / versionCode / cert SHA-256 (if applicable):
Known issues / deferred scope:
Owner decisions needed:
Next batch and prerequisites:
```

## Non-negotiable coding instructions
Never rebuild from memory alone; inspect current files. No hidden limits, fabricated metrics or placeholder functionality. Keep batch size large but testable. No unnecessary new feature. If a tool cannot access repository or execute Android CI, explicitly disclose and provide reproducible source and commands. Permanent signing key stays with owner; never send key in chat. Final production only after actual release gates. New chat does not automatically begin coding; owner must upload and send command.
