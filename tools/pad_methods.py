"""Aligns each method's start line to the baseline, inserting blank lines.

`line_offsets.py` shows a per-method offset that grows as you go down the file:
the original sources had comments and blank lines the decompiler dropped. This
walks the methods in source order and inserts exactly enough blank lines before
each declaration to put it on the baseline's line.

Only the *start* line of each method is aligned; statements inside a method keep
their relative spacing, so a method whose body line numbers were already correct
stays correct. That is weaker than a full table match but it is safe to apply
automatically, and it removes most of the size difference in a class.

Usage:
    python tools/pad_methods.py <fqcn> <source-file> [--dry-run]
"""

import re
import subprocess
import sys
from pathlib import Path

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
BASE = r"D:\java\plugins\DeluxeMenus\baseline-extract"
OURS = r"D:\java\plugins\DeluxeMenus\build\classes\java\main"
LINE_RE = re.compile(r"^\s+line (\d+): (\d+)\s*$")


def first_line_per_method(classpath: str, fqcn: str) -> dict[str, int]:
    out = subprocess.run(
        [JAVAP, "-p", "-l", "-cp", classpath, fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout
    res: dict[str, int] = {}
    cur = None
    for raw in out.splitlines():
        s = raw.strip()
        if raw.startswith("  ") and not raw.startswith("   ") and "(" in s and s.endswith(";"):
            cur = s
            continue
        m = LINE_RE.match(raw)
        if m and cur is not None and cur not in res:
            res[cur] = int(m.group(1))
    return res


def main(fqcn: str, source: str, dry_run: bool) -> None:
    base = first_line_per_method(BASE, fqcn)
    ours = first_line_per_method(OURS, fqcn)

    # Map each method to the simplest unique fragment of its signature.
    norm = [l.rstrip("\r") for l in Path(source).read_text(encoding="utf-8").split("\n")]

    def find_decl(name: str) -> int | None:
        m = re.match(r"^[\w<>\[\].$\s]*?([\w$]+)\(", name)
        if not m:
            return None
        method = m.group(1)
        params = name[name.index("(") + 1:name.rindex(")")]
        arity = 0 if not params.strip() else params.count(",") + 1
        for i, line in enumerate(norm):
            if method + "(" not in line:
                continue
            if line.count(",") + 1 != arity and arity > 0:
                continue
            return i
        return None

    plan = []
    for name, bl in base.items():
        if name not in ours:
            continue
        idx = find_decl(name)
        if idx is None:
            continue
        plan.append((idx, bl, name))

    plan.sort()
    out: list[str] = []
    inserted = 0
    total = 0
    for idx, raw in enumerate(norm):
        for plan_idx, bl, name in plan:
            if plan_idx != idx:
                continue
            target = bl
            need = target - (idx + 1 + inserted)
            if need > 0:
                for _ in range(need):
                    out.append("")
                inserted += need
                total += need
            break
        out.append(raw)

    if dry_run:
        print(f"would insert {total} blank lines")
        return
    Path(source).write_text("\n".join(out), encoding="utf-8")
    print(f"inserted {total} blank lines")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        raise SystemExit("usage: pad_methods.py <fqcn> <source-file> [--dry-run]")
    main(sys.argv[1], sys.argv[2], "--dry-run" in sys.argv)
