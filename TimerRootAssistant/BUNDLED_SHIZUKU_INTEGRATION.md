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


## Pinned upstream snapshot and compatibility findings (2026-12-08)

The upstream branch was resolved to commit:

- Shizuku: `b844bc491f1790c72328e1a8e5b2349f8978f0ea`
- Repository: https://github.com/RikkaApps/Shizuku
- Shizuku-API submodule gitlink: `a27f6e4151ba7b39965ca47edb2bf0aeed7102e5` (repository: https://github.com/RikkaApps/Shizuku-API). This is the exact gitlink recorded by the pinned Shizuku tree; the API commit is signed and changes the server patch version to 6.

This is a moving upstream master snapshot, not a release tag. The exact commit above is the only source reference for this investigation; do not silently update it.

### Build compatibility blocker

The inspected upstream build currently specifies:
- Android Gradle Plugin 8.10.1
- Kotlin Android plugin 2.1.21
- compileSdk / buildTools 36
- NDK 29.0.13113456
- Java source/target 21
- CMake 3.31+
- native `adb` pairing library linked with BoringSSL and libc++

The existing TimerRoot Assistant build uses AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, Java 17 and Gradle 8.9. The current CI cannot simply add the upstream modules unchanged. The build toolchain needs a deliberate upgrade and a compatibility build before source integration.

### Relevant upstream paths verified

- `server/`: Shizuku server implementation.
- `starter/`: `app_process` bootstrap library.
- `manager/src/main/java/moe/shizuku/manager/adb/`: ADB pairing, connection, mDNS and protocol implementation.
- `manager/src/main/jni/adb_pairing.cpp`: native pairing implementation.
- `manager/src/main/jni/starter.cpp`: native server starter.
- `manager/src/main/jni/CMakeLists.txt`: builds `libshizuku.so` and `libadb.so`.
- `api/`: Git submodule `RikkaApps/Shizuku-API`, including AIDL, provider, shared, server-shared and API modules.

### Integration decision

Do not embed the upstream manager APK as an asset and ask Android to install it; that would violate the one-installed-APK requirement. The intended route is to reuse the upstream server/starter/pairing implementation as source/native components inside the TimerRoot Assistant application, then provide a small app-owned UI for the supported pairing/start workflow.

This is not yet implemented. The upstream pairing classes depend on additional manager utilities, resources and native libraries; the server startup path also expects a carefully configured classpath/provider contract. Copying only `AdbPairingClient.kt` or the starter class would be incomplete and unsafe.


### Toolchain preparation commit (2026-12-08)

The application build baseline has now been updated on the integration branch:
- AGP 8.10.1
- Kotlin Android plugin 2.1.21
- Gradle 8.14 in CI
- JDK 21 for the Gradle runtime
- compileSdk 36 / build-tools 36.0.0
- The app still compiles Java/Kotlin bytecode to JVM 17 and retains targetSdk 35; this avoids changing runtime/API behavior before the upstream source modules are integrated.

CI run: https://github.com/GSvegetable/vivo-iqoo/actions/runs/48061537767

This commit only prepares the build environment. It does not bundle Shizuku, and the CI result must be checked before this baseline is treated as verified.


### Verified build and upstream identity blockers (2026-12-08)

The toolchain-only integration branch build completed successfully:
- Workflow run: https://github.com/GSvegetable/vivo-iqoo/actions/runs/48061698196
- Artifact ID: 16167839560
- Artifact digest reported by GitHub: `sha256:f0dd1696beeffe5600ed7d3fe2886822c5424a3bfda056d762587fb9b17d2f17`
- Downloaded APK SHA-256: `f1b81c8974fda400732971dd2d2cdc2ea44b43813decd5fdbbccc7e9baa8edfc`
- This is a build verification APK only. It is not a bundled-Shizuku build and has not been installed or tested on a physical device.

Additional inspection of the pinned upstream source found hard-coded manager identity dependencies that prevent a naive module copy:
- `server/.../ServerConstants.java` hard-codes `moe.shizuku.privileged.api` as `MANAGER_APPLICATION_ID` and `moe.shizuku.manager.permission.API_V23` as the client permission.
- `server/.../ShizukuService.java` resolves the manager application info and exits when that manager package is absent. It also routes manager binder delivery separately.
- `server/.../BinderSender.java` checks the official manager and client permission names.
- `starter/.../ServiceStarter.java` sends the server Binder to the official manager's fixed ContentProvider authority and package.
- `manager/src/main/jni/starter.cpp` uses the official manager package name when resolving the APK path if no explicit path is passed.
- The upstream `:server` and `:starter` modules are Android library modules, but their transitive dependencies include hidden-API compatibility, server-shared, provider/AIDL, common/shared, rish and native libraries.
- The manager's wireless ADB pairing is not a self-contained Kotlin file: it depends on the ADB protocol client, key storage, Conscrypt, native SPAKE2/BoringSSL and the `libadb.so` JNI implementation.

Consequences for the port:
1. Give the bundled server a TimerRoot-owned manager identity and permission namespace; do not reuse the upstream manager application ID or protected permission names.
2. Implement the matching in-app Binder receiver/provider contract and update the starter/server handoff consistently.
3. Keep ADB pairing explicitly user-initiated, validate pairing input and connection state, and never execute an arbitrary command field.
4. Preserve upstream Apache-2.0 license and notices, and do not use Shizuku branding as the TimerRoot app identity.
5. Build and test each isolated module before enabling any launch action in the UI.

No privileged startup, server launch, native ADB code, exploit code, or system-writing operation has been added by this toolchain verification commit.


### API provider identity audit

Inspection of the pinned Shizuku-API submodule commit `a27f6e4151ba7b39965ca47edb2bf0aeed7102e5` confirms a second set of fixed identifiers:
- `provider/src/main/AndroidManifest.xml` declares the upstream `moe.shizuku.manager.permission.API_V23` uses-permission.
- `ShizukuProvider.java` exposes the upstream `PERMISSION` and `MANAGER_APPLICATION_ID` constants.
- The provider's authority is intentionally app-specific (`${applicationId}.shizuku`), but the server-side sender must use exactly the same application package and authority.
- `ShizukuProvider` is responsible for receiving the server Binder and calling `Shizuku.onBinderReceived(...)`; merely bundling the server classes without this matching provider handoff cannot make the API online.

This means the port must treat the server, provider, permission declarations and starter as one coordinated identity migration. Do not partially rename only the Java package or only the manifest authority.


### APK contents audit

The downloaded APK was inspected as a ZIP archive after the successful CI run:
- It contains the Shizuku client API/AIDL classes and `ShizukuProvider`.
- It does not contain native `libadb.so` / `libshizuku.so` libraries.
- It does not contain the upstream server entry point `rikka.shizuku.server.ShizukuService` or the starter entry point `moe.shizuku.starter.ServiceStarter`.
- Therefore this APK cannot pair/start an embedded Shizuku server by itself. The existing app remains an API client that expects an externally running Shizuku service.

Downloaded APK SHA-256: `f1b81c8974fda400732971dd2d2cdc2ea44b43813decd5fdbbccc7e9baa8edfc`.
