# TimerRoot Assistant 0.4.0-dev3

Development preview of the single-APK Shizuku integration.

Implemented:
- Shizuku Server, Starter, API and Provider sources are bundled in the TimerRoot APK.
- Shizuku package and permission identity is adapted to the TimerRoot application ID.
- The app owns the Shizuku permission confirmation UI.
- Wireless debugging pairing uses the pinned upstream ADB pairing client and native SPAKE2/BoringSSL implementation.
- Pairing accepts a six-digit code and port, connects only to 127.0.0.1, uses 10-second socket timeouts, and stores the encrypted ADB key in app-private storage protected by Android Keystore.
- A fixed-purpose ADB TLS bootstrap client verifies the remote shell identity is UID 2000 before invoking the bundled Shizuku starter executable with the installed APK path.
- The startup UI requires an explicit confirmation. The helper exposes no arbitrary shell-command input.
- CI checks the APK for both arm64 libadb.so and libshizuku.so plus the pairing client class.

Important limitations:
- The ADB startup path intentionally supports UID 2000 only. It does not attempt UID 0, exploits, or root escalation.
- Starting Shizuku may stop an existing process named shizuku_server so the bundled server can replace it. The user is told this before confirmation.
- No partition writes, kernel writes, boot modifications, flashing, or automatic reboot are included.
- No physical-device end-to-end test has been performed yet. CI success proves compilation and archive contents only; it does not prove the OEM-specific ADB pairing/startup path works on a real phone.

Pinned sources:
- Shizuku: b844bc491f1790c72328e1a8e5b2349f8978f0ea
- Shizuku-API: a27f6e4151ba7b39965ca47edb2bf0aeed7102e5

Retain the upstream Apache-2.0 license and notices and the API submodule license when distributing.
