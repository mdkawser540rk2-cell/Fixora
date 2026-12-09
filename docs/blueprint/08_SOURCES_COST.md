# 08 — Official references and cost assumptions
## Verified documentation pointers (reviewed 9 Dec 2026)
- Android BatteryManager: https://developer.android.com/reference/android/os/BatteryManager — available properties and device/API limits.
- Shared documents / SAF: https://developer.android.com/training/data-storage/shared/documents-files — user-selected files.
- Shared media: https://developer.android.com/training/data-storage/shared/media — scoped storage and deletion behavior.
- Permission minimization: https://developer.android.com/privacy-and-security/minimize-permission-requests — least privilege.
- WorkManager requests: https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work — periodic min interval 15 min, inexact work.
- Background restrictions: https://developer.android.com/develop/background-work/background-tasks/bg-work-restrictions — no guaranteed persistent monitoring.
- Compose accessibility: https://developer.android.com/codelabs/jetpack-compose-accessibility — 48dp target and accessible UI.
- Play target API policy: https://support.google.com/googleplay/android-developer/answer/11926878 — recheck release target.
- Play account: https://support.google.com/googleplay/android-developer/answer/6112435/ — registration terms.
- Android developer verification: https://support.google.com/android-developer-console/answer/16561738 — distribution restrictions and limited-distribution option; regional rollout changes.

## Additional implementation references to validate in respective batch
- https://developer.android.com/training/package-visibility — installed package access.
- https://developer.android.com/reference/android/content/pm/PackageManager — package archive metadata.
- https://developer.android.com/tools/apksigner — signature verification for release pipeline.
- https://developer.android.com/training/data-storage/room/migrating-db-versions — database migrations.
- https://developer.android.com/privacy-and-security/keystore — local cryptographic key handling.
- https://developer.android.com/develop/connectivity/network-ops/reading-network-state — network capability facts.
- https://developer.android.com/develop/ui/compose — UI guidance.
- https://docs.github.com/en/billing/managing-billing-for-your-products/managing-billing-for-github-actions — current Actions quotas and billing.

## Cost boundary
Kotlin, Android SDK, Gradle, Room, Compose, local storage, GitHub repository and Actions within applicable free quota, direct APK development/testing on existing hardware: no mandatory paid software or backend. No domain, cloud database, AI API or paid hosting. Internet/device/electricity/labor/testing hardware not counted. Optional external network tests consume user data; no unlimited third-party bandwidth assumption. Free CI quota and artifact retention are finite; avoid paid runners. Google Play developer registration normally US$25 one time; not included in ৳0 development. Public distribution outside Play is subject to changing Android developer verification rules; free limited distribution may be constrained (official documentation currently describes up to 50 devices); confirm region, eligibility and terms at release. No promise of free unrestricted publication. Do not pay or create external services without owner approval.

## Open decisions
Name/trademark/package availability, target SDK/toolchain compatibility, APK verifier Android runtime support, OEM-specific hardware data, PDF Bengali rendering, actual free CI quota and distribution route must be verified in their respective batch. No claim of completed runtime tests or legal clearance.
