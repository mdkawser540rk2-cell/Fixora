# 05 — Security, privacy and permissions
## 1. Permission policy
No blanket first-launch request. A contextual explanation precedes a system permission, and decline returns to a usable app. Review merged manifest every batch. No `QUERY_ALL_PACKAGES`, `MANAGE_EXTERNAL_STORAGE`, AccessibilityService, Device Admin, overlay, SMS, contacts, call logs, exact alarms or package installer permissions in V1.

| Permission / access | Reason / guard |
|---|---|
| ACCESS_NETWORK_STATE | Connection facts; no location lookup |
| INTERNET | Optional network probe only; no automatic outbound requests |
| CAMERA | Only user-started camera test; torch via supported APIs as needed |
| RECORD_AUDIO | Only explicit mic test; short private temporary file |
| VIBRATE | User-triggered vibration test |
| ACCESS_COARSE/FINE_LOCATION | Optional GPS test; request appropriately by API; don't retain coordinates |
| POST_NOTIFICATIONS | Optional alerts on API 33+; app works if denied |
| Bluetooth runtime access | Avoid active scans in P0; if implemented later, scope API-specific permission to explicit test |
| SAF / Photo Picker | User-selected APK, files, backups; no broad storage permission |

No access to other apps' notification content; notification troubleshooting remains guided. No per-app battery usage/installed package inventory assumption. Network status does not require tracking. No permanent hardware identifiers, no background microphone/location. Restrict app backup via explicit backup/data extraction rules and make user-controlled local backup the recovery path; test OEM behavior.

## 2. Threat model and mitigations
- Malicious APK/ZIP/JSON: input size, count, depth and time caps, bounded parsing; no untrusted execution, path traversal or arbitrary extraction, no WebView rendering untrusted HTML. Sanitize labels/filenames. Verify signature using tested library; hash is not signature.
- Data loss: atomic Room writes, migrations, backup preview, scoped deletion with confirmation, no destructive fallback.
- Unwanted disclosure: minimal local facts, redacted reports, explicit export, FileProvider read-only temporary URI, cleanup, no raw sensitive logs, no telemetry or ads in V1. Plain JSON/PDF export explicitly labeled not encrypted; optional encrypted backup only after audited design (AEAD AES-GCM + password KDF, salt/nonce and authenticated format, no hardcoded key; independent restore across devices).
- Dependency / build supply chain: minimal libraries, reputable sources, no dynamic versions, dependency and license checks, pinned actions to reviewed SHA, least-privilege `GITHUB_TOKEN`, no untrusted PR code with signing secrets, protect release branches.
- Release signing: permanent owner-controlled keystore, encrypted offline backup in two safe places; never commit or put credentials in ZIP/chat/log. CI secret protected by environment, release only via owner-approved tag/dispatch; verify signing fingerprint against owner record and prior APK. Do not generate new key for routine updates.
- Resource leaks: close streams, stop camera/mic, cancel workers, bounded retry; no foreground service unless future justified and policy checked.

## 3. Privacy copy (draft; validate before publication)
Fixora processes diagnostics locally. It does not require an account or upload your reports. Optional internet tests contact the displayed test destination and may expose the network's IP address to that destination. Camera/mic tests are only initiated by you; temporary recordings are cleaned up. Exporting and sharing sends selected data to the destination you choose. Local records can be deleted in Settings. No warranty, medical or certified repair claims. Publish actual privacy policy and Play Data safety answers based on audited final manifest and traffic behavior, not this draft.
