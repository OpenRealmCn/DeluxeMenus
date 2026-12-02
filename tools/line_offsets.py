"""Reports, per method, the line-number offset between the baseline and ours.

Byte-identical output needs matching LineNumberTable entries, which depend only
on where each statement sits in the source file. This prints the offset for
every method so the gaps can be fixed in source order rather than guessed at.
"""

import re
import subprocess
import sys

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
BASE = r"D:\java\plugins\DeluxeMenus\baseline-extract"
OURS = r"D:\java\plugins\DeluxeMenus\build\classes\java\main"

LINE_RE = re.compile(r"^\s+line (\d+): (\d+)$")


def method_line_tables(classpath: str, fqcn: str) -> dict[str, list[tuple[int, int]]]:
    out = subprocess.run(
        [JAVAP, "-p", "-l", "-cp", classpath, fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout

    methods: dict[str, list[tuple[int, int]]] = {}
    current = None
    for raw in out.splitlines():
        stripped = raw.strip()
        if raw.startswith("  ") and not raw.startswith("   ") and "(" in stripped and stripped.endswith(";"):
            current = stripped
            methods.setdefault(current, [])
            continue
        m = LINE_RE.match(raw)
        if m and current is not None:
            methods[current].append((int(m.group(1)), int(m.group(2))))
    return methods


def main(fqcn: str) -> None:
    base = method_line_tables(BASE, fqcn)
    ours = method_line_tables(OURS, fqcn)

    only = [k for k in ours if k not in base] + [k for k in base if k not in ours]
    if only:
        print("method sets differ:")
        for k in only:
            print("  ", k)
        return

    rows = []
    for name, entries in ours.items():
        if not entries:
            continue
        b = base[name]
        if not b:
            continue
        # Offset of the first line entry is the method's own start line.
        offset = b[0][0] - entries[0][0]
        same = entries == b
        rows.append((offset, same, name, entries[0][0], b[0][0]))

    differing = [r for r in rows if not r[1]]
    print(f"{len(differing)} of {len(rows)} methods have a different line table\n")
    if not differing:
        return
    print(f"{'offset':>7}  {'ours':>5} {'base':>5}  method")
    for offset, _, name, o, b in sorted(differing, key=lambda r: r[3]):
        print(f"{offset:>+7}  {o:>5} {b:>5}  {name[:78]}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit("usage: line_offsets.py <fqcn>")
    main(sys.argv[1])
