#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
SHIZUKU="$REPO_ROOT/third_party/Shizuku"

python3 - "$SHIZUKU" <<'PY'
from pathlib import Path
import sys

root = Path(sys.argv[1])
replacements = {
    "server/src/main/java/rikka/shizuku/server/ServerConstants.java": [
        ("moe.shizuku.manager.permission.API_V23", "com.gongshui.timerrootassistant.permission.API_V23"),
        ("moe.shizuku.privileged.api", "com.gongshui.timerrootassistant"),
    ],
    "server/src/main/java/rikka/shizuku/server/BinderSender.java": [
        ("moe.shizuku.manager.permission.API_V23", "com.gongshui.timerrootassistant.permission.API_V23"),
        ("moe.shizuku.manager.permission.MANAGER", "com.gongshui.timerrootassistant.permission.MANAGER"),
    ],
    "api/provider/src/main/java/rikka/shizuku/ShizukuProvider.java": [
        ("moe.shizuku.manager.permission.API_V23", "com.gongshui.timerrootassistant.permission.API_V23"),
        ("moe.shizuku.privileged.api", "com.gongshui.timerrootassistant"),
    ],
    "api/provider/src/main/AndroidManifest.xml": [
        ("moe.shizuku.manager.permission.API_V23", "com.gongshui.timerrootassistant.permission.API_V23"),
    ],
    "starter/src/main/java/moe/shizuku/starter/ServiceStarter.java": [
        ('String packageName = "moe.shizuku.privileged.api";',
         'String packageName = "com.gongshui.timerrootassistant";'),
    ],
}

for relative, pairs in replacements.items():
    path = root / relative
    if not path.is_file():
        raise SystemExit(f"Required pinned upstream file is missing: {relative}")
    content = path.read_text(encoding="utf-8")
    for old, new in pairs:
        if old not in content:
            raise SystemExit(f"Expected upstream identity was not found in {relative}: {old}")
        content = content.replace(old, new)
    path.write_text(content, encoding="utf-8")

print("Applied app-specific package and permission identities to pinned Shizuku sources.")
PY
