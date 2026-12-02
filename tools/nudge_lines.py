"""Iteratively nudges blank lines so our LineNumberTable matches the baseline's.

The instruction streams already match, so the nth line-table entry of each
method corresponds to the nth instruction offset on both sides. What differs is
only the source line each entry names. This walks the entries in order and, at
each mismatch, inserts or removes blank lines to close the gap it can.

It stops when a mismatch cannot be fixed by blank lines alone -- that happens
where the baseline records more entries than ours, which means its source had a
statement boundary the decompiled file does not.

Usage:
    python tools/nudge_lines.py <fqcn> <source-file> [--rounds N]
"""

import re
import subprocess
import sys
from pathlib import Path

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
BASE = r"D:\java\plugins\DeluxeMenus\baseline-extract"
OURS = r"D:\java\plugins\DeluxeMenus\build\classes\java\main"
GRADLE = r"D:\java\plugins\DeluxeMenus\gradlew.bat"
LINE_RE = re.compile(r"^\s+line (\d+): (\d+)\s*$")


def tables(classpath: str, fqcn: str) -> dict[str, list[tuple[int, int]]]:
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
        m = LINE_RE.match(raw)
        if m and cur is not None:
            res[cur].append((int(m.group(1)), int(m.group(2))))
    return res


def rebuild() -> bool:
    r = subprocess.run([GRADLE, "jar", "--console=plain", "-q"],
                       cwd=r"D:\java\plugins\DeluxeMenus", capture_output=True, text=True)
    return r.returncode == 0


def first_mismatch(fqcn: str):
    base = tables(BASE, fqcn)
    ours = tables(OURS, fqcn)
    for name, bentries in base.items():
        oentries = ours.get(name)
        if not oentries:
            continue
        boff = [e[1] for e in bentries]
        ooff = [e[1] for e in oentries]
        if set(boff) != set(ooff):
            # Different entry counts are fine as long as every offset we do emit
            # exists upstream; those are the ones nudge_lines can fix.
            extra = sorted(set(ooff) - set(boff))
            if extra:
                return ("offsets", name, f"ours has offsets the baseline lacks: {extra[:5]}")
            missing = sorted(set(boff) - set(ooff))
            if missing:
                return ("missing", name, f"baseline has offsets we lack: {missing[:5]}")
        # Pair by offset so differing entry counts do not misalign the walk.
        pairs = [(b[0], o[0]) for b in bentries for o in oentries if b[1] == o[1]]
        for bl, ol in pairs:
            if bl != ol:
                idx = next(i for i, (b, o) in enumerate(zip(bentries, oentries)) if o[1] == ol)
                return ("line", name, (idx, ol, bl))
        for i, (bl, _) in enumerate(bentries):
            ol = oentries[i][0]
            if bl != ol:
                return ("line", name, (i, ol, bl))
    return None


def main(fqcn: str, source: str, rounds: int) -> None:
    path = Path(source)
    for rnd in range(1, rounds + 1):
        mis = first_mismatch(fqcn)
        if mis is None:
            print(f"round {rnd}: line tables match")
            return
        kind, name, detail = mis
        if kind == "offsets":
            print(f"round {rnd}: instruction offsets differ in {name}; cannot nudge")
            return

        idx, ol, bl = detail
        delta = bl - ol
        norm = [l.rstrip("\r") for l in path.read_text(encoding="utf-8").split("\n")]
        # The entry names source line `ol`; we want it to name `bl`.
        # Inserting blank lines before that source line pushes it down.
        anchor = ol - 1
        if not (0 <= anchor < len(norm)):
            print(f"round {rnd}: line {ol} out of range")
            return

        if delta > 0:
            for _ in range(delta):
                norm.insert(anchor, "")
            action = f"inserted {delta} blank(s) before line {ol}"
        else:
            # Remove blank lines just above the anchor if any.
            removed = 0
            j = anchor - 1
            while removed < -delta and j >= 0 and norm[j] == "":
                del norm[j]
                removed += 1
                j -= 1
            if removed < -delta:
                print(f"round {rnd}: need to remove {-delta} line(s) before {ol} "
                      f"but only {removed} blank(s) available; stopping")
                return
            action = f"removed {removed} blank(s) before line {ol}"

        path.write_text("\n".join(norm), encoding="utf-8")
        if not rebuild():
            print(f"round {rnd}: build failed after {action}")
            return
        print(f"round {rnd}: {action} (entry {idx} in {name[:50]})")

    print("round limit reached")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        raise SystemExit("usage: nudge_lines.py <fqcn> <source-file> [--rounds N]")
    rounds = 40
    if "--rounds" in sys.argv:
        rounds = int(sys.argv[sys.argv.index("--rounds") + 1])
    main(sys.argv[1], sys.argv[2], rounds)
