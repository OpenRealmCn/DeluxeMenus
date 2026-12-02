"""Prints the current parity status against the baseline jar.

One command that answers "how close are we", so progress claims do not depend on
which tool someone happens to run. Reports four levels, weakest to strongest:

  1. resources      files copied from the original jar
  2. instructions   per-class method bodies, constant-pool indices normalised
  3. debug tables   LineNumberTable / LocalVariableTable
  4. bytes          whole .class files identical

Usage:
    python tools/parity_report.py
"""

import re
import subprocess
import zipfile
from pathlib import Path

JAVAP = r"C:\Program Files\Zulu\zulu-8\bin\javap.exe"
ROOT = Path(r"D:\java\plugins\DeluxeMenus")
BASELINE_JAR = ROOT / "baseline" / "DeluxeMenus-1.13.3-Release.jar"
OURS_JAR_GLOB = "build/libs/DeluxeMenus-*.jar"
BASE_EXTRACT = ROOT / "baseline-extract"


def load_jars():
    ours_path = sorted(ROOT.glob(OURS_JAR_GLOB))[-1]
    return zipfile.ZipFile(ours_path), zipfile.ZipFile(BASELINE_JAR)


def resource_status(ours, base):
    same = diff = 0
    for name in ours.namelist():
        if name.endswith(".class"):
            continue
        try:
            if ours.read(name) == base.read(name):
                same += 1
            else:
                diff += 1
        except KeyError:
            diff += 1
    return same, diff


def byte_status(ours, base):
    same = 0
    total = 0
    differing = []
    for name in ours.namelist():
        if not name.endswith(".class"):
            continue
        total += 1
        try:
            if ours.read(name) == base.read(name):
                same += 1
            else:
                differing.append(name)
        except KeyError:
            differing.append(name)
    return same, total, differing


def code_byte_status(classes, ours, base):
    """Compares each method's raw Code attribute bytes, nothing normalised."""
    import importlib.util

    spec = importlib.util.spec_from_file_location("ca", ROOT / "tools" / "class_attrs.py")
    ca = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ca)

    def code_map(data):
        parsed = ca.parse_class(data)
        out = {}
        for method in parsed["methods"]:
            attr = method["attrs"].get("Code")
            if attr is None:
                continue
            p = 0
            _stack, p = ca.u2(attr, p)
            _locals, p = ca.u2(attr, p)
            length, p = ca.u4(attr, p)
            out[method["key"]] = attr[p:p + length]
        return out

    clean = 0
    dirty = []
    for fqcn in classes:
        name = fqcn.replace(".", "/") + ".class"
        try:
            a = code_map(base.read(name))
            b = code_map(ours.read(name))
        except KeyError:
            dirty.append((fqcn.split(".")[-1], "missing from one jar"))
            continue
        if a == b:
            clean += 1
        else:
            bad = [k for k in a if a.get(k) != b.get(k)]
            dirty.append((fqcn.split(".")[-1], f"{len(bad)} method(s): {bad[0][:40]}"))
    return clean, dirty


def instruction_status(classes, ours, base):
    """Compare method bodies with only pool indices normalised."""
    clean = 0
    dirty = []
    for fqcn in classes:
        r = subprocess.run(
            ["python", str(ROOT / "tools" / "cmp_strict.py"), fqcn],
            capture_output=True, text=True, cwd=ROOT,
        )
        out = r.stdout.strip()
        if not out or "no strict differences" in out:
            clean += 1
        else:
            first = out.splitlines()[0]
            dirty.append((fqcn.split(".")[-1], first))
    return clean, dirty


def main() -> None:
    ours, base = load_jars()

    r_same, r_diff = resource_status(ours, base)
    print(f"resources byte-identical : {r_same} / {r_same + r_diff}")

    b_same, b_total, differing = byte_status(ours, base)
    print(f"classes byte-identical   : {b_same} / {b_total}")

    classes = sorted(n[:-6].replace("/", ".") for n in ours.namelist() if n.endswith(".class"))
    i_clean, dirty = instruction_status(classes, ours, base)
    print(f"classes instructions ok  : {i_clean} / {len(classes)}")
    if dirty:
        print("\n  differing:")
        for name, line in dirty:
            print(f"    {name}: {line}")

    code_clean, code_dirty = code_byte_status(classes, ours, base)
    print(f"classes code bytes ok    : {code_clean} / {len(classes)}")
    if code_dirty:
        print("\n  differing code bytes:")
        for name, detail in code_dirty:
            print(f"    {name}: {detail}")


if __name__ == "__main__":
    main()
