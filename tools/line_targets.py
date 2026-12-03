"""Turns a class's line-table difference into a list of concrete line targets.

Because the instruction bytes of almost every method match exactly, bytecode
offsets are 1:1 between the two builds. That means the baseline's LineNumberTable
is a complete, unambiguous specification: for each offset, which source line the
statement starting there must sit on.

This prints that specification next to what we currently emit, so the fix is
mechanical — pad blank lines to move a statement down, join lines to pull it up,
or split an expression across lines where the baseline records a mid-expression
break.

Usage:
    python tools/line_targets.py <fqcn> [method-substring]
"""

import importlib.util
import subprocess
import sys
from pathlib import Path

ROOT = Path(r"D:\java\plugins\DeluxeMenus")
JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
BASE = ROOT / "baseline-extract"
OURS = ROOT / "build" / "classes" / "java" / "main"


def load_parser():
    spec = importlib.util.spec_from_file_location("ca", ROOT / "tools" / "class_attrs.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


ca = load_parser()


def line_table_from_code(code_attr):
    """Parses the LineNumberTable inside a Code attribute."""
    p = 0
    _stack, p = ca.u2(code_attr, p)
    _locals, p = ca.u2(code_attr, p)
    _len, p = ca.u4(code_attr, p)
    # Skip straight to the sub-attributes.
    code_len = ca.u4(code_attr, 4)[0]
    p = 4 + 4 + code_len
    et_len, p = ca.u2(code_attr, p)
    p += et_len * 8
    sub_count, p = ca.u2(code_attr, p)
    for _ in range(sub_count):
        name_idx, p = ca.u2(code_attr, p)
        length, p = ca.u4(code_attr, p)
        body = code_attr[p:p + length]
        p += length
        # We do not have the pool here; identify by shape instead: the line table
        # is the sub-attribute made of 4-byte (offset, line) pairs whose first
        # field is an offset smaller than the code length.
        if len(body) >= 2:
            count = int.from_bytes(body[:2], "big")
            if len(body) == 2 + count * 4:
                entries = []
                for i in range(count):
                    off = int.from_bytes(body[2 + i * 4:4 + i * 4], "big")
                    line = int.from_bytes(body[4 + i * 4:6 + i * 4], "big")
                    if off <= code_len and 0 < line < 100000:
                        entries.append((off, line))
                if entries:
                    return entries
    return []


def method_line_tables(classpath, fqcn):
    data = (Path(classpath) / (fqcn.replace(".", "/") + ".class")).read_bytes()
    parsed = ca.parse_class(data)
    out = {}
    for method in parsed["methods"]:
        code = method["attrs"].get("Code")
        if code is None:
            continue
        out[method["key"]] = line_table_from_code(code)
    return out


def javap_lines(classpath, fqcn, method_key):
    """Human-readable instructions for one method, for context."""
    out = subprocess.run(
        [JAVAP, "-p", "-c", "-cp", str(classpath), fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout
    lines = out.splitlines()
    name = method_key.split("(")[0]
    start = None
    for i, l in enumerate(lines):
        if l.startswith("  ") and not l.startswith("   ") and name + "(" in l and l.strip().endswith(";"):
            start = i
            break
    if start is None:
        return {}
    result = {}
    for l in lines[start:]:
        s = l.strip()
        if ":" in s:
            head, _, rest = s.partition(":")
            if head.isdigit():
                result[int(head)] = rest.strip()
    return result


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("usage: line_targets.py <fqcn> [method-substring]")
    fqcn = sys.argv[1]
    needle = sys.argv[2] if len(sys.argv) > 2 else None

    base = method_line_tables(BASE, fqcn)
    ours = method_line_tables(OURS, fqcn)

    for key in base:
        if needle and needle not in key:
            continue
        b = base[key]
        o = dict(ours.get(key, []))
        if b == ours.get(key):
            print(f"{key}: already matches\n")
            continue

        print(f"=== {key}")
        print(f"    baseline {len(b)} entries, ours {len(ours.get(key, []))}")
        mismatches = []
        for off, line in b:
            current = o.get(off)
            if current != line:
                mismatches.append((off, line, current))
        if not mismatches:
            print("    same entries, different order")
            continue

        instrs = javap_lines(BASE, fqcn, key)
        for off, target, current in mismatches[:24]:
            where = "missing" if current is None else f"line {current}"
            print(f"    offset {off:>5}: needs line {target:>4}, we have {where}")
            text = instrs.get(off)
            if text:
                print(f"        {text[:96]}")
        if len(mismatches) > 24:
            print(f"    ... and {len(mismatches) - 24} more")
        print()


if __name__ == "__main__":
    main()
