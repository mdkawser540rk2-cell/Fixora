# Fixora — Project Blueprint 1.0
**তারিখ:** ৯ ডিসেম্বর ২০২৬ | **অবস্থা:** Design & engineering specification; production code নয়।

Fixora একটি native Android diagnostics, troubleshooting এবং used-phone inspection toolkit। লক্ষ্য: সমস্যার কারণ বোঝা, নিরাপদ সমাধানের ধাপ এবং পুনরায় পরীক্ষা। কোনো ভুয়া booster, cleaner, AI diagnosis বা repair claim থাকবে না। Backend, account, paid API, subscription এবং বাধ্যতামূলক internet ছাড়া মূল ফিচার চলবে।

## কীভাবে ব্যবহার করবেন
1. ZIP extract করে `FIXORA_MASTER_BLUEPRINT.html` Chrome বা অন্য browser-এ খুলুন। ইন্টারনেট ছাড়াও ডকুমেন্ট পড়া যাবে।
2. নতুন ChatGPT চ্যাটে এই মূল ZIP সংযুক্ত করুন। `09_NEW_CHAT_HANDOFF.md`-এর Batch 01 command পাঠান।
3. প্রতি ব্যাচে সর্বশেষ source ZIP বা repository commit এবং `HANDOFF.md` ব্যবহার করুন; প্রাথমিক blueprint অক্ষত রাখুন।
4. একটি ব্যাচ যাচাই না হলে পরের ব্যাচ শুরু করা যাবে না। অসম্পূর্ণ ফিচার production UI-তে চালু করা যাবে না।

## ফাইল ম্যাপ
| ফাইল | উদ্দেশ্য |
|---|---|
| 01_PRODUCT_SCOPE.md | সমস্যা, লক্ষ্য, non-goals, MVP ও বাজার যাচাই |
| 02_BRAND_UI_UX.md | প্রিমিয়াম ব্র্যান্ড, ডিজাইন টোকেন, screen-by-screen UX |
| 03_FEATURE_SPEC.md | ১২টি মডিউল, capability ও acceptance |
| 04_ARCHITECTURE_DATA.md | Android architecture, models, data, offline implementation |
| 05_SECURITY_PRIVACY.md | permissions, APK, export, signing, privacy |
| 06_ROADMAP.md | ৮টি বড় ব্যাচ, dependency ও release gates |
| 07_QA_RELEASE.md | বাস্তব পরীক্ষা, CI, Android-only release workflow |
| 08_SOURCES_COST.md | অফিসিয়াল রেফারেন্স, খরচ ও distribution caveat |
| 09_NEW_CHAT_HANDOFF.md | নতুন চ্যাটের command, per-batch handoff |
| 10_UI_REFERENCE.html | ব্র্যান্ডের চারটি illustrative screen, offline |
| design_tokens.json | machine-readable UI tokens |
| acceptance_matrix.csv | feature-level traceability ও test matrix |
| FIXORA_MASTER_BLUEPRINT.html | উপরের Markdown নথিগুলোর একত্রিত offline reader |

**সিদ্ধান্তের অবস্থান:** Fixora নাম, proposed palette ও package ID placeholder; নাম/ট্রেডমার্ক/প্যাকেজ availability যাচাই বা owner approval ছাড়া final নয়। MVP scope প্রথম ব্যাচে স্থির করতে হবে। কোনো কোড, APK বা GitHub push এই ডকুমেন্টের মাধ্যমে সম্পন্ন হয়নি।
