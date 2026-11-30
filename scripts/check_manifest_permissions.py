#!/usr/bin/env python3
"""
Naje Android Manifest Permission Guard (P08-09).

Fails if any AndroidManifest.xml requests forbidden dangerous permissions
without an explicit written owner decision:
  - SMS: READ_SMS, SEND_SMS, RECEIVE_SMS, RECEIVE_MMS, RECEIVE_WAP_PUSH
  - Calls / Call log: CALL_PHONE, READ_CALL_LOG, WRITE_CALL_LOG,
    PROCESS_OUTGOING_CALLS, ANSWER_PHONE_CALLS, READ_PHONE_NUMBERS, READ_PHONE_STATE
  - Contacts / Location (Bot lane policy): READ_CONTACTS, WRITE_CONTACTS,
    ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION

Normal permission USE_BIOMETRIC (vault lock only) is explicitly allowed.

Usage:
  python3 scripts/check_manifest_permissions.py
  python3 scripts/check_manifest_permissions.py --manifest path/to/AndroidManifest.xml
  python3 scripts/check_manifest_permissions.py --self-test
"""

from __future__ import annotations

import argparse
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

OWNER_DECISION_PERMISSIONS = {
    "android.permission.READ_SMS",
    "android.permission.SEND_SMS",
    "android.permission.RECEIVE_SMS",
    "android.permission.RECEIVE_MMS",
    "android.permission.RECEIVE_WAP_PUSH",
    "android.permission.CALL_PHONE",
    "android.permission.READ_CALL_LOG",
    "android.permission.WRITE_CALL_LOG",
    "android.permission.PROCESS_OUTGOING_CALLS",
    "android.permission.ANSWER_PHONE_CALLS",
    "android.permission.READ_PHONE_NUMBERS",
    "android.permission.READ_PHONE_STATE",
}

BOT_LANE_BLOCKED_PERMISSIONS = {
    "android.permission.READ_CONTACTS",
    "android.permission.WRITE_CONTACTS",
    "android.permission.ACCESS_FINE_LOCATION",
    "android.permission.ACCESS_COARSE_LOCATION",
    "android.permission.ACCESS_BACKGROUND_LOCATION",
}

ALL_FORBIDDEN_PERMISSIONS = OWNER_DECISION_PERMISSIONS | BOT_LANE_BLOCKED_PERMISSIONS


def extract_permissions(manifest_path: Path) -> list[str]:
    tree = ET.parse(manifest_path)
    root = tree.getroot()
    perms: list[str] = []
    for tag in ("uses-permission", "uses-permission-sdk-23"):
        for elem in root.findall(tag):
            name = elem.attrib.get(f"{ANDROID_NS}name") or elem.attrib.get("android:name")
            if name:
                perms.append(name.strip())
    return perms


def check_manifests(paths: list[Path]) -> list[str]:
    violations: list[str] = []
    for path in paths:
        if not path.is_file():
            violations.append(f"Manifest not found: {path}")
            continue
        for perm in extract_permissions(path):
            if perm in OWNER_DECISION_PERMISSIONS:
                violations.append(
                    f"{path}: forbidden permission {perm} (owner written decision required — P08-09)"
                )
            elif perm in BOT_LANE_BLOCKED_PERMISSIONS:
                violations.append(
                    f"{path}: forbidden dangerous permission {perm} (blocked by Bot lane privacy policy)"
                )
    return violations


def discover_manifests(repo_root: Path) -> list[Path]:
    src_dir = repo_root / "app" / "src"
    if not src_dir.is_dir():
        return []
    return sorted(src_dir.glob("*/AndroidManifest.xml"))


def run_self_test(repo_root: Path) -> int:
    real_manifests = discover_manifests(repo_root)
    if not real_manifests:
        print("SELF-TEST FAIL: no AndroidManifest.xml discovered under app/src", file=sys.stderr)
        return 1
    real_violations = check_manifests(real_manifests)
    if real_violations:
        print("SELF-TEST FAIL: real manifest failed check:", file=sys.stderr)
        for v in real_violations:
            print(f"  - {v}", file=sys.stderr)
        return 1

    required_blocked = [
        "android.permission.READ_SMS",
        "android.permission.SEND_SMS",
        "android.permission.CALL_PHONE",
        "android.permission.READ_CALL_LOG",
    ]
    with tempfile.TemporaryDirectory(prefix="naje-perm-guard-") as tmp:
        for perm in required_blocked:
            synthetic = Path(tmp) / f"Manifest_{perm.split('.')[-1]}.xml"
            synthetic.write_text(
                '<manifest xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '  <uses-permission android:name="android.permission.INTERNET"/>\n'
                f'  <uses-permission android:name="{perm}"/>\n'
                "</manifest>\n",
                encoding="utf-8",
            )
            found = check_manifests([synthetic])
            if not found:
                print(f"SELF-TEST FAIL: guard did not reject {perm}", file=sys.stderr)
                return 1

        biometric_ok = Path(tmp) / "Manifest_BIOMETRIC.xml"
        biometric_ok.write_text(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '  <uses-permission android:name="android.permission.USE_BIOMETRIC"/>\n'
            "</manifest>\n",
            encoding="utf-8",
        )
        if check_manifests([biometric_ok]):
            print("SELF-TEST FAIL: guard unexpectedly rejected USE_BIOMETRIC", file=sys.stderr)
            return 1

    print(
        f"SELF-TEST OK: verified {len(real_manifests)} repo manifest(s), rejected "
        f"{', '.join(p.split('.')[-1] for p in required_blocked)}, allowed USE_BIOMETRIC."
    )
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Naje Android manifest permission guard (P08-09).")
    parser.add_argument("--manifest", action="append", help="Specific AndroidManifest.xml path(s) to check.")
    parser.add_argument("--self-test", action="store_true", help="Run positive and negative guard self-tests.")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent

    if args.self_test:
        return run_self_test(repo_root)

    manifests = [Path(p) for p in args.manifest] if args.manifest else discover_manifests(repo_root)
    if not manifests:
        print("ERROR: No AndroidManifest.xml files found to check.", file=sys.stderr)
        return 1

    violations = check_manifests(manifests)
    if violations:
        print("Manifest permission guard FAILED (P08-09):", file=sys.stderr)
        for v in violations:
            print(f"  - {v}", file=sys.stderr)
        return 1

    print(f"Manifest permission guard PASSED ({len(manifests)} manifest(s) checked).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
