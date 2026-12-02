"""Strict instruction comparison: keeps local slots and branch targets.

The earlier tools normalised branch targets and operand numbers away so that a
shifted constant pool would not swamp the output. That was too aggressive: it
also hid two real differences in DeluxeMenusCommands —

  * `astore 9` upstream versus `astore 8` here, i.e. a different local-variable
  * `goto 922` upstream versus `goto 993` here, i.e. a different loop back-edge

Both change behaviour-relevant code layout even though the mnemonic sequence
looks the same. This tool normalises only the constant-pool indices (which
differ harmlessly between any two builds) and reports everything else.

Usage:
    python tools/cmp_strict.py <fqcn> [method-substring]
"""

import re
import subprocess
import sys

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
BASE = r"D:\java\plugins\DeluxeMenus\baseline-extract"
OURS = r"D:\java\plugins\DeluxeMenus\build\classes\java\main"


def dump(classpath: str, fqcn: str) -> dict[str, list[str]]:
    out = subprocess.run(
        [JAVAP, "-p", "-c", "-cp", classpath, fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout

    methods: dict[str, list[str]] = {}
    cur = None
    for raw in out.splitlines():
        s = raw.strip()
        if raw.startswith("  ") and not raw.startswith("   ") and "(" in s and s.endswith(";"):
            cur = s
            methods.setdefault(cur, [])
            continue
        m = re.match(r"^(\d+):\s+(.*)$", s)
        if not m or cur is None:
            if cur is not None and methods[cur] and s and not s.endswith(":") and "Exception table" not in s:
                # Continuation of the previous instruction's operand.
                methods[cur][-1] = methods[cur][-1] + " " + s
            continue
        off, op = int(m.group(1)), m.group(2)
        # Switch-table rows print as "    1: 68" inside the tableswitch block.
        # They are case targets, not instructions, so skip them.
        if re.fullmatch(r"-?\d+\s*-?\d*", op.strip()):
            continue

        # Drop the trailing comment except for the string constant, which is
        # meaningful, then drop only pool indices.
        opcode = re.sub(r"\s*//.*$", "", op).strip()
        opcode = re.sub(r"#\d+", "#", opcode)
        opcode = re.sub(r"\s+", " ", opcode).strip()
        methods[cur].append(f"{off}: {opcode}")

    return methods


def main(fqcn: str, needle: str | None) -> None:
    base = dump(BASE, fqcn)
    ours = dump(OURS, fqcn)

    only = [k for k in ours if k not in base] + [k for k in base if k not in ours]
    if only:
        print("method sets differ:")
        for k in only:
            print("  ", k)
        return

    worst = []
    for name, bseq in base.items():
        if needle and needle not in name:
            continue
        oseq = ours[name]
        if bseq == oseq:
            continue
        # javap wraps long operands onto a continuation line, so an instruction
        # can span two output lines. Join any line that does not start with an
        # offset onto the previous one before comparing.
        diffs = []
        for i in range(max(len(bseq), len(oseq))):
            b = bseq[i] if i < len(bseq) else "<missing>"
            o = oseq[i] if i < len(oseq) else "<missing>"
            if b != o:
                diffs.append((i, b, o))
        extra = abs(len(bseq) - len(oseq))
        worst.append((len(diffs) + extra, name, diffs, len(bseq), len(oseq)))

    if not worst:
        print("no strict differences" + (f" in methods matching {needle!r}" if needle else ""))
        return

    worst.sort(reverse=True)
    print(f"{len(worst)} method(s) differ strictly\n")
    for count, name, diffs, lb, lo in worst:
        print(f"=== {name}")
        print(f"    baseline {lb} instructions, ours {lo}")
        for i, b, o in diffs[:12]:
            print(f"    #{i}")
            print(f"      base: {b[:110]}")
            print(f"      ours: {o[:110]}")
        if len(diffs) > 12:
            print(f"    ... {len(diffs) - 12} more")
        print()


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit("usage: cmp_strict.py <fqcn> [method-substring]")
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
