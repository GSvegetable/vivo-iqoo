# Bundled Shizuku integration — engineering notes

Status: investigation / implementation planning. This document does NOT claim that Shizuku is bundled.

## User-visible target

Ship one TimerRoot Assistant APK. Do not require the user to install the separate Shizuku manager APK. On a non-root device, the user must still explicitly pair/authorize Wireless debugging and start the service through Android's supported ADB path. Bundling code must never be described as automatic privilege escalation.

## Upstream facts checked

- Upstream: https://github.com/RikkaApps/Shizuku
- API source: https://github.com/RikkaApps/Shizuku-API
- Upstream README says the project is built with recursive submodules and its manager build produces the server-enabled manager APK.
- The upstream project is a multi-module Android project (manager, server, starter, shell, common plus API-side modules); it is not just the published API dependency.
- The upstream manager application ID is `moe.shizuku.privileged.api`.
- Upstream starter source currently contains a hard-coded manager package name and server class path. A naive copy into TimerRoot Assistant would not start correctly.
- Upstream build currently uses newer Android Gradle Plugin / Kotlin / Java / SDK requirements than this app's current Java 17 / AGP 8.7.3 / compileSdk 35 baseline.
- Upstream license is Apache-2.0, with explicit restrictions on reusing the Shizuku name, application ID, manager permission namespace, and launcher assets. Preserve license and notices; do not reuse restricted branding.

## Required implementation work

1. Pin an exact upstream Shizuku commit and record it. Do not track a floating branch or download unverified prebuilt APKs.
2. Vendor or add pinned source references for the minimum required modules, including the server, starter, shell/rish payload, AIDL/shared code, API/provider, and required native build inputs. Include the upstream LICENSE and notices.
3. Design a TimerRoot Assistant-owned service identity and provider contract. Audit every upstream package-name constant, authority, permission, intent action, classpath, and server bootstrap path before changing any.
4. Integrate the manager/start flow into this app's existing activity/navigation. Do not create a second installed package.
5. Implement the supported Wireless debugging pairing/start flow. The user must see the pairing code/confirmation and explicitly authorize it. Do not invoke hidden exploits, silently install packages, or silently start privileged processes.
6. Keep the current diagnostic-only feature set as the default. No arbitrary shell input, kernel writes, partition flashing, boot modification, or unattended commands.
7. Add build-time checks proving the produced APK contains the intended server/starter payload and does not depend on `moe.shizuku.privileged.api` being installed.
8. Build in CI, inspect APK manifest/DEX/native ABI contents, and test on a real supported Android device before calling the feature complete.

## Acceptance criteria

- A clean device needs only the TimerRoot Assistant APK, not a second Shizuku manager APK.
- On a non-root device, first-time setup uses Android Wireless debugging pairing and explicit user action.
- The app reports whether the service is online and its actual UID; UID 2000 is labeled ADB Shell, never Root.
- Missing service, denied pairing, denied app authorization, unsupported ABI, and timeout all fail closed with recovery guidance.
- Existing 0.3.0 diagnostic behavior remains available.
- CI build succeeds; APK contents are audited; real-device validation is still a separate required step.

## Current known gap

The 0.3.0 implementation only consumes the published Shizuku API/provider and checks for the separately installed manager package. It is not a bundled implementation. Do not remove that dependency or its setup UI until the in-app server bootstrap has been implemented and tested end-to-end.
