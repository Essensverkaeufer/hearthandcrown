#!/usr/bin/env python3
"""Fail if any Java file outside client/ or */client/ imports client-only classes."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA_ROOT = ROOT / "src" / "main" / "java"
ALLOWLIST_PATH = Path(__file__).resolve().parent / "client_import_allowlist.txt"

FORBIDDEN_RE = re.compile(r"^\s*import\s+(?:static\s+)?(net\.minecraft\.client|com\.mojang\.blaze3d)\b")


def load_allowlist() -> set[str]:
    if not ALLOWLIST_PATH.exists():
        return set()
    entries = set()
    for line in ALLOWLIST_PATH.read_text(encoding="utf-8").splitlines():
        stripped = line.strip()
        if stripped and not stripped.startswith("#"):
            entries.add(stripped.replace("\\", "/"))
    return entries


def is_client_package(rel_posix: str) -> bool:
    parts = rel_posix.split("/")
    return "client" in parts[:-1]


def find_violations(java_root: Path, allowlist: set[str]) -> list[str]:
    violations: list[str] = []
    for path in sorted(java_root.rglob("*.java")):
        rel = path.relative_to(java_root).as_posix()
        if is_client_package(rel) or rel in allowlist:
            continue
        for lineno, line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
            if FORBIDDEN_RE.match(line):
                violations.append(f"{rel}:{lineno}: {line.strip()}")
    return violations


def main() -> int:
    allowlist = load_allowlist()
    violations = find_violations(JAVA_ROOT, allowlist)
    if violations:
        print("ERROR: Client-only imports found in common code:", file=sys.stderr)
        for v in violations:
            print(f"  {v}", file=sys.stderr)
        print(
            "Move the class under a client/ package or, if proven lazy/Dist.CLIENT, add it to tools/client_import_allowlist.txt.",
            file=sys.stderr,
        )
        return 1
    print("OK: No unapproved client imports in common code.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
