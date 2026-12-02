"""Aligns our source line numbers to the baseline's by inserting blank lines.

The instruction streams already match, so every LineNumberTable entry in the
baseline has a 1:1 partner in ours. Their bytecode offsets are therefore equal,
and the only thing that differs is which source line each statement sits on.

For each statement the required shift is `baseline_line - our_line`. Where that
shift grows, the original source had extra lines (comments or blanks) that the
decompiler dropped; inserting the same number of blank lines at that point
restores the layout. Blank lines are syntactically inert in Java, so this cannot
change behaviour.

Usage:
    python tools/align_lines.py <fqcn> <source-file> [--dry-run]
"""

import re
import subprocess
import sys
from pathlib import Path

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
BASE = r"D:\java\plugins\DeluxeMenus\baseline-extract"
OURS = r"D:\java\plugins\DeluxeMenus\build\classes\java\main"
LINE_RE = re.compile(r"^\s+line (\d+): (\d+)\s*$")


def method_tables(classpath: str, fqcn: str) -> dict[str, list[tuple[int, int]]]:
    out = subprocess.run(
        [JAVAP, "-p", "-l", "-cp", classpath, fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout
    res: dict[str, list[tuple[int, int]]] = {}
    cur = None
    for raw in out.splitlines():
        s = raw.strip()
        if raw.startswith("  ") and not raw.startswith("   ") and "(" in s and s.endswith(";"):
            cur = s
            res.setdefault(cur, [])
            continue
        m = LINE_RE.match(s)
        if m and cur is not None:
            res[cur].append((int(m.group(1)), int(m.group(2))))
    return res


def main(fqcn: str, source: str, dry_run: bool) -> None:
    base = method_tables(BASE, fqcn)
    ours = method_tables(OURS, fqcn)

    # Build the global set of (our_line -> baseline_line) constraints.
    wanted: dict[int, int] = {}
    conflicts: list[str] = []
    for name, bentries in base.items():
        oentries = ours.get(name)
        if not oentries:
            continue
        if [e[1] for e in bentries] != [e[1] for e in oentries]:
            conflicts.append(f"{name}: offsets differ, instructions are not identical")
            continue
        for (bl, _), (ol, _) in zip(bentries, oentries):
            if ol in wanted and wanted[ol] != bl:
                conflicts.append(f"line {ol} maps to both {wanted[ol]} and {bl} ({name})")
                continue
            wanted[ol] = bl

    if conflicts:
        print("cannot align by padding alone:")
        for c in conflicts[:12]:
            print("  ", c)
        if len(conflicts) > 12:
            print(f"   ... and {len(conflicts) - 12} more")
        return

    path = Path(source)
    lines = path.read_text(encoding="utf-8").split("\n")

    out: list[str] = []
    inserted = 0
    total = 0
    for idx, raw in enumerate(lines):
        original_line = idx + 1
        target = wanted.get(original_line)
        if target is not None:
            need = target - (original_line + inserted)
            if need > 0:
                for _ in range(need):
                    out.append("")
                inserted += need
                total += need
            elif need < 0:
                print(f"warning: line {original_line} would need {-need} lines removed")
        out.append(raw)

    if dry_run:
        print(f"would insert {total} blank lines")
        return

    path.write_text("\n".join(out), encoding="utf-8")
    print(f"inserted {total} blank lines into {path.name}")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        raise SystemExit("usage: align_lines.py <fqcn> <source-file> [--dry-run]")
    main(sys.argv[1], sys.argv[2], "--dry-run" in sys.argv)
