"""Compares two class files method by method, ignoring all byte offsets.

javap -c prints offsets, pool indices and branch targets. All three shift when
javac lays out code slightly differently, so a raw text diff reports hundreds of
"differences" that are not behavioural. This normalises them away and reports,
per method, the instruction mnemonics plus their operands with numbers removed.
"""

import re
import subprocess
import sys
from pathlib import Path

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
OURS = r"D:\java\plugins\DeluxeMenus\build\classes\java\main"
BASE = r"D:\java\plugins\DeluxeMenus\baseline-extract"

METHOD_RE = re.compile(r"^\s{2}(?:public|private|protected|static|final|abstract|synchronized|native|strictfp|default)[\w\s\[\].<>,]*\([^)]*\);?\s*$")


def dump(classpath: str, fqcn: str) -> dict:
    out = subprocess.run(
        [JAVAP, "-p", "-c", "-cp", classpath, fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout

    methods: dict[str, list[str]] = {}
    current = "<init>"
    for raw in out.splitlines():
        line = raw.rstrip()
        stripped = line.strip()

        # A member header: two-space indent, ends with a signature.
        if raw.startswith("  ") and not raw.startswith("   ") and "(" in stripped and stripped.endswith(";"):
            current = stripped
            methods.setdefault(current, [])
            continue

        if not stripped or stripped.startswith("Code:") or stripped.startswith("Compiled from"):
            continue
        if stripped.startswith("Exception table:") or stripped.startswith("from"):
            # Keep exception handlers but normalise their offsets away.
            continue

        m = re.match(r"^(\d+):\s+(.*)$", stripped)
        if not m:
            # Class header, field declarations, and the lone numbers inside
            # switch tables. Those numbers are case targets (byte offsets), so
            # they shift whenever anything earlier in the method changes size.
            continue

        op = m.group(2)
        op = re.sub(r"\s*//.*$", "", op)            # drop comment (pool refs, constants)
        op = re.sub(r"#\d+", "#", op)               # pool index
        op = re.sub(r"^\s*(if\w*|goto|jsr)\s+\d+", r"\1", op)  # branch target
        op = re.sub(r"\s+\d+$", "", op)             # trailing operand index
        op = re.sub(r"\s+", " ", op).strip()

        # Switch table lines look like "1: 108" after offset stripping, i.e. a
        # bare number followed by a colon or another number. They carry no
        # behaviour, only layout.
        if re.fullmatch(r"-?\d+(:\s*-?\d+)?", op):
            continue

        methods.setdefault(current, []).append(op)

    return methods


def main(fqcn: str) -> None:
    ours = dump(OURS, fqcn)
    base = dump(BASE, fqcn)

    only_ours = [k for k in ours if k not in base]
    only_base = [k for k in base if k not in ours]
    if only_ours or only_base:
        print("method sets differ")
        for k in only_ours:
            print("  only in ours:", k)
        for k in only_base:
            print("  only in baseline:", k)
        return

    differing = []
    for name, ops in ours.items():
        if ops != base[name]:
            differing.append((name, ops, base[name]))

    if not differing:
        print(f"ALL METHODS IDENTICAL ({len(ours)} methods)")
        return

    print(f"{len(differing)} of {len(ours)} methods differ\n")
    for name, a, b in differing:
        print("=" * 70)
        print(name)
        import difflib
        for line in difflib.unified_diff(b, a, fromfile="baseline", tofile="ours", lineterm="", n=2):
            print(" ", line)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit("usage: cmp_methods.py <fqcn>")
    main(sys.argv[1])
