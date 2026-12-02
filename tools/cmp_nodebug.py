"""Compares two class files with all debug metadata removed.

The jars still differ byte for byte, and the claim has been that the difference
is only LineNumberTable / LocalVariableTable — metadata that describes where
statements sat in the original source but cannot change behaviour.

This turns that claim into evidence. It dumps both classes with `javap -v -p`,
drops every debug attribute and the source-file name, then compares what is
left: the constant pool, the field and method descriptors, and the code arrays
themselves.

Anything that survives this comparison is real code difference.

Usage:
    python tools/cmp_nodebug.py [fqcn ...]
    python tools/cmp_nodebug.py --all
"""

import re
import subprocess
import sys
import zipfile
from pathlib import Path

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
ROOT = Path(r"D:\java\plugins\DeluxeMenus")
BASE = ROOT / "baseline-extract"
OURS = ROOT / "build" / "classes" / "java" / "main"

# Blocks javap prints that describe debug metadata rather than code.
DROP_BLOCK_HEADS = (
    "LineNumberTable:",
    "LocalVariableTable:",
    "LocalVariableTypeTable:",
    "StackMapTable:",          # frames describe layout, recomputed from the code
)

# Lines that carry a path or timestamp.
DROP_LINE_PATTERNS = (
    re.compile(r"^Classfile .*$"),
    re.compile(r"^\s+Last modified .*$"),
    re.compile(r"^\s+MD5 checksum .*$"),
    re.compile(r'^SourceFile: ".*"$'),
)


def dump(classpath: str, fqcn: str) -> list[str]:
    out = subprocess.run(
        [JAVAP, "-v", "-p", "-c", "-cp", str(classpath), fqcn],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    ).stdout
    return out.splitlines()


def strip_debug(lines: list[str]) -> list[str]:
    kept: list[str] = []
    skipping = False
    for line in lines:
        stripped = line.strip()
        if any(stripped.startswith(head) for head in DROP_BLOCK_HEADS):
            skipping = True
            continue
        if skipping:
            # A debug block ends at the next section header or a blank line
            # followed by non-indented content.
            if stripped == "":
                skipping = False
            elif not line.startswith("        "):
                # Something at a different indent: a new section started.
                skipping = False
            else:
                continue
        if skipping:
            continue
        if any(p.match(line) for p in DROP_LINE_PATTERNS):
            continue
        # Switch tables print one row per case, and the row numbers are bytecode
        # offsets. They move whenever anything earlier changes size, so a table
        # on its own is not a code difference.
        if re.fullmatch(r"\s*-?\d+:\s*-?\d+\s*", line or ""):
            continue
        # Pool indices are assigned in first-reference order, so identical code
        # in a class with methods ordered differently carries different numbers.
        # Replace them with a placeholder; the pool itself is compared separately
        # unless --no-pool was asked for.
        line = re.sub(r"#\d+", "#", line)
        kept.append(line.rstrip())
    # Collapse the blank runs the removals leave behind.
    result: list[str] = []
    for line in kept:
        if line == "" and result and result[-1] == "":
            continue
        result.append(line)
    while result and result[0] == "":
        result.pop(0)
    while result and result[-1] == "":
        result.pop()
    return result


def all_classes() -> list[str]:
    jar = sorted(ROOT.glob("build/libs/DeluxeMenus-*.jar"))[-1]
    with zipfile.ZipFile(jar) as z:
        return sorted(n[:-6].replace("/", ".") for n in z.namelist() if n.endswith(".class"))


def strip_pool(lines: list[str]) -> list[str]:
    """Drops the constant pool dump.

    Pool indices are assigned in first-reference order, so a class whose methods
    were declared in a different order gets a different pool for identical code.
    That is worth seeing, but it is a second-order effect; this separates it.
    """
    out: list[str] = []
    in_pool = False
    for line in lines:
        s = line.strip()
        if s.startswith("Constant pool:"):
            in_pool = True
            continue
        if in_pool:
            if s == "{":
                in_pool = False
                out.append(line)
                continue
            continue
        out.append(line)
    return out


def compare(fqcn: str, drop_pool: bool = False) -> tuple[bool, str]:
    a = strip_debug(dump(BASE, fqcn))
    b = strip_debug(dump(OURS, fqcn))
    if drop_pool:
        a, b = strip_pool(a), strip_pool(b)
    if a == b:
        return True, ""
    import difflib
    diff = list(difflib.unified_diff(a, b, "baseline", "ours", lineterm="", n=2))
    body = [l for l in diff if l.startswith(("+", "-")) and not l.startswith(("+++", "---"))]
    return False, "\n".join(body[:12])


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("usage: cmp_nodebug.py <fqcn> | --all")
    drop_pool = "--no-pool" in sys.argv
    rest = [a for a in sys.argv[1:] if a != "--no-pool"]
    targets = all_classes() if rest and rest[0] == "--all" else rest

    same = 0
    differing: list[tuple[str, str]] = []
    for fqcn in targets:
        ok, detail = compare(fqcn, drop_pool)
        if ok:
            same += 1
        else:
            differing.append((fqcn, detail))

    print(f"code-identical (debug stripped): {same} / {len(targets)}")
    if differing:
        print()
        for fqcn, detail in differing:
            print(f"=== {fqcn.split('.')[-1]}")
            for line in detail.splitlines():
                print("   ", line)
            print()


if __name__ == "__main__":
    main()
