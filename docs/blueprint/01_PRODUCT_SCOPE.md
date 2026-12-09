# 01 — Product requirements
## 1. উদ্দেশ্য ও positioning
Fixora: “Check your phone. Know what to do.” / “ফোন পরীক্ষা করুন, সমাধান জানুন।”
সমস্যা-কেন্দ্রিক flow: symptom → observable facts → possible causes → actionable steps → re-test → saved report। Technical facts এবং সম্ভাব্য ব্যাখ্যা আলাদা থাকবে। ফোনের স্বাস্থ্য সম্পর্কে মনগড়া ০–১০০ স্কোর বাদ; test coverage এবং warning count দেখানো হবে।

## 2. ব্যবহারকারী
- সাধারণ Android ব্যবহারকারী: চার্জ, ইন্টারনেট, নোটিফিকেশন, গরম হওয়া, স্টোরেজ বা APK install সমস্যা।
- পুরোনো ফোনের ক্রেতা/বিক্রেতা: guided functional inspection, shareable report; authenticity বা warranty certification নয়।
- ডেভেলপার/টেকনিশিয়ান: APK signature, version, compatibility, system facts; source code malware scanner নয়।

## 3. Release priorities
| Priority | Scope |
|---|---|
| P0 | Local scan, device facts, battery/storage/RAM, guided hardware, network facts, APK inspector, offline fix guides, used phone report, local history, BN/EN, privacy, export/restore |
| P1 | Selected-file duplicates, optional battery sampling and notifications, enhanced inspection, additional OEM guides, comparison reports; কেবল reliable implementation ও policy review হলে |
| Deferred | Cloud sync, user account, AI API, ad SDK, subscriptions, public speed-test backend, remote repair, continuous tracking, broad package/storage visibility |

## 4. Product principles
- No fake values: unsupported/unavailable/permission denied/skipped are distinct; zero is not a fallback.
- Never silently alter settings or delete files. System settings may be opened only after user action.
- No account, root, device admin, accessibility service, all-files access or persistent overlay in V1.
- Offline core; network tests explicitly opt-in with endpoint disclosure; if no internet, other modules still work.
- বাংলা default on first install unless system language choice design selects English; Settings থেকে স্বাধীনভাবে বদলানো যাবে। Locale-safe dates, digits, units and plural handling.
- Single primary action per screen; user control over reports, deletion, monitoring and sharing.

## 5. Market validation (before claiming demand)
কমপক্ষে ১০ জন সাধারণ ব্যবহারকারী ও ৫ জন used-phone buyer/technician-এর সমস্যা শুনুন। ৫টি common task দিয়ে usability test: scan, notification guide, APK compare, touch test, report share। লক্ষ্য ≥80% unassisted task success (pilot target, verified result নয়)। প্রতিযোগীর actual Play listing, recent reviews এবং permissions যাচাই; download/rank দাবি যাচাই ছাড়া নয়। Feedback opt-in; analytics SDK default off।

## 6. Success and scope guard
V1 release must demonstrate no crash in tested flows, all P0 acceptance gates, stable update with prior data, no sensitive identifiers in default report, readable UI at large text size and no invented health claims. No guaranteed revenue or download number. First publish free/no ads; later monetization separately approved.
