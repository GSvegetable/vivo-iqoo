#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
REPO_ROOT="$(cd "$PROJECT_DIR/.." && pwd)"
SHIZUKU="$REPO_ROOT/third_party/Shizuku"
DEST="$PROJECT_DIR/adbpairing/src/main"
EXPECTED_SHIZUKU="b844bc491f1790c72328e1a8e5b2349f8978f0ea"
EXPECTED_API="a27f6e4151ba7b39965ca47edb2bf0aeed7102e5"
actual_shizuku="$(git -C "$SHIZUKU" rev-parse HEAD)"
actual_api="$(git -C "$SHIZUKU/api" rev-parse HEAD)"
[[ "$actual_shizuku" == "$EXPECTED_SHIZUKU" ]] || { echo "Unexpected Shizuku revision: $actual_shizuku" >&2; exit 1; }
[[ "$actual_api" == "$EXPECTED_API" ]] || { echo "Unexpected Shizuku API revision: $actual_api" >&2; exit 1; }
mkdir -p "$DEST/java/com/gongshui/timerrootassistant/adb" "$DEST/cpp"
UPSTREAM="$SHIZUKU/manager/src/main"
cp "$UPSTREAM/java/moe/shizuku/manager/adb/AdbPairingClient.kt" "$DEST/java/com/gongshui/timerrootassistant/adb/"
cp "$UPSTREAM/java/moe/shizuku/manager/adb/AdbKey.kt" "$DEST/java/com/gongshui/timerrootassistant/adb/"
cp "$UPSTREAM/java/moe/shizuku/manager/adb/AdbException.kt" "$DEST/java/com/gongshui/timerrootassistant/adb/"
cp "$UPSTREAM/java/moe/shizuku/manager/adb/AdbClient.kt" "$DEST/java/com/gongshui/timerrootassistant/adb/"
cp "$UPSTREAM/java/moe/shizuku/manager/adb/AdbMessage.kt" "$DEST/java/com/gongshui/timerrootassistant/adb/"
cp "$UPSTREAM/java/moe/shizuku/manager/adb/AdbProtocol.kt" "$DEST/java/com/gongshui/timerrootassistant/adb/"
cp "$UPSTREAM/jni/adb_pairing.cpp" "$DEST/cpp/"
cp "$UPSTREAM/jni/adb_pairing.h" "$DEST/cpp/"
cp "$UPSTREAM/jni/logging.h" "$DEST/cpp/"
cp "$UPSTREAM/jni/misc.cpp" "$DEST/cpp/"
cp "$UPSTREAM/jni/misc.h" "$DEST/cpp/"
cp "$UPSTREAM/jni/starter.cpp" "$DEST/cpp/"
cp "$UPSTREAM/jni/selinux.cpp" "$DEST/cpp/"
cp "$UPSTREAM/jni/selinux.h" "$DEST/cpp/"
cp "$UPSTREAM/jni/cgroup.cpp" "$DEST/cpp/"
cp "$UPSTREAM/jni/cgroup.h" "$DEST/cpp/"
python3 - "$DEST" <<'PY'
from pathlib import Path
import sys
root = Path(sys.argv[1])
java = root / "java/com/gongshui/timerrootassistant/adb"
for name in ("AdbPairingClient.kt", "AdbKey.kt", "AdbException.kt", "AdbClient.kt", "AdbMessage.kt", "AdbProtocol.kt"):
    path = java / name
    source = path.read_text(encoding="utf-8").replace(
        "package moe.shizuku.manager.adb",
        "package com.gongshui.timerrootassistant.adb")
    if name == "AdbKey.kt":
        source = source.replace("import rikka.core.ktx.unsafeLazy\n", "")
        source = source.replace("by unsafeLazy", "by lazy(LazyThreadSafetyMode.NONE)")
        source = source.replace("        Log.d(TAG, privateKey.toString())\n", "")
    if name in ("AdbMessage.kt", "AdbProtocol.kt"):
        pass
    if name == "AdbClient.kt":
        source = source.replace("import android.util.Log\\n", "import android.util.Log\\nimport android.os.Build\\n")
        source = source.replace("import moe.shizuku.manager.ktx.logd\\n", "")
        source = source.replace("import rikka.core.util.BuildUtils\\n", "")
        source = source.replace("import java.net.Socket\\n", "import java.net.Socket\\nimport java.net.InetSocketAddress\\nimport java.io.IOException\\n")
        source = source.replace("class AdbClient(", "internal class AdbClient(")
        source = source.replace("fun shellCommand(command: String,", "internal fun shellCommand(command: String,")
        source = source.replace("if (!BuildUtils.atLeast29)", "if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)")
        source = source.replace(
            "        socket = Socket(host, port)\\n        socket.tcpNoDelay = true\\n",
            """        socket = Socket().apply {
            tcpNoDelay = true
            connect(InetSocketAddress(host, port), 10_000)
            soTimeout = 10_000
        }
""")
        source = source.replace("            tlsSocket.startHandshake()\\n",
                                "            tlsSocket.soTimeout = 10_000\\n            tlsSocket.startHandshake()\\n")
        source = source.replace(
            """        val data: ByteArray?
        if (dataLength >= 0) {
            data = ByteArray(dataLength)
            inputStream.readFully(data, 0, dataLength)
        } else {
            data = null
        }
""",
            """        if (dataLength !in 0..A_MAXDATA) {
            throw IOException("ADB packet length is outside the protocol limit")
        }
        val data = ByteArray(dataLength)
        if (dataLength > 0) {
            inputStream.readFully(data, 0, dataLength)
        }
""")
    if name == "AdbPairingClient.kt":
        source = source.replace("import java.net.Socket\n",
                                "import java.net.Socket\nimport java.net.InetSocketAddress\n")
        source = source.replace(
            "    private var state: State = State.Ready\n",
            """    private var state: State = State.Ready

    init {
        require(port in 1..65535) { "Pairing port is out of range" }
        require(pairCode.matches(Regex("[0-9]{6}"))) { "Pairing code must contain six digits" }
    }
""")
        source = source.replace(
            "        socket = Socket(host, port)\n        socket.tcpNoDelay = true\n",
            """        socket = Socket()
        socket.tcpNoDelay = true
        socket.connect(InetSocketAddress(host, port), 10_000)
        socket.soTimeout = 10_000
""")
        source = source.replace("        sslSocket.startHandshake()\n",
                                "        sslSocket.soTimeout = 10_000\n        sslSocket.startHandshake()\n")
        source = source.replace("\n        @JvmStatic\n        external fun available(): Boolean\n", "\n")
        source = source.replace("        fun start(): Boolean {\n",
                                "        fun start(): Boolean {\n            check(state == State.Ready) { \"Pairing client can only be started once\" }\n")
    path.write_text(source, encoding="utf-8")
starter = root / "cpp/starter.cpp"
starter_source = starter.read_text(encoding="utf-8")
old_package = '#define PACKAGE_NAME "moe.shizuku.privileged.api"'
new_package = '#define PACKAGE_NAME "com.gongshui.timerrootassistant"'
if old_package not in starter_source:
    raise SystemExit("Pinned starter package identity changed unexpectedly")
starter.write_text(starter_source.replace(old_package, new_package), encoding="utf-8")
cpp = root / "cpp/adb_pairing.cpp"
source = cpp.read_text(encoding="utf-8")
old = 'env->FindClass("moe/shizuku/manager/adb/PairingContext")'
new = 'env->FindClass("com/gongshui/timerrootassistant/adb/PairingContext")'
if old not in source:
    raise SystemExit("Pinned JNI PairingContext binding changed unexpectedly")
cpp.write_text(source.replace(old, new), encoding="utf-8")
print("Prepared pinned upstream ADB pairing sources.")
PY
