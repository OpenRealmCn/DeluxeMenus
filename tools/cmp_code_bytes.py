"""Compares the instruction bytes of every method, with nothing normalised.

`cmp_nodebug.py` works on javap text, which re-renders operands and can hide a
difference. `class_attrs.py` compares table counts. This goes to the strongest
possible check: parse both class files, pull out each Code attribute's raw
instruction array, and compare those bytes directly.

If a method's code array matches, its instructions match — no interpretation
involved. What can still differ outside the code array (LineNumberTable,
LocalVariableTable, pool ordering, attribute order) is source metadata.

Usage:
    python tools/cmp_code_bytes.py            # summary
    python tools/cmp_code_bytes.py --detail   # list every differing method
"""

import importlib.util
import struct
import sys
from pathlib import Path

ROOT = Path(r"D:\java\plugins\DeluxeMenus")


def load_parser():
    spec = importlib.util.spec_from_file_location("ca", ROOT / "tools" / "class_attrs.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


ca = load_parser()


def code_bytes(data, pool):
    """Returns {method key: raw instruction bytes}."""
    parsed = ca.parse_class(data)
    out = {}
    for method in parsed["methods"]:
        code_attr = method["attrs"].get("Code")
        if code_attr is None:
            continue
        p = 0
        _max_stack, p = ca.u2(code_attr, p)
        _max_locals, p = ca.u2(code_attr, p)
        code_len, p = ca.u4(code_attr, p)
        out[method["key"]] = code_attr[p:p + code_len]
    return out


def main() -> None:
    detail = "--detail" in sys.argv
    ours_zip, base_zip = ca.load_jars()

    identical = []
    differing = []

    for fqcn in ca.all_classes(ours_zip):
        name = fqcn.replace(".", "/") + ".class"
        a = code_bytes(base_zip.read(name), None)
        b = code_bytes(ours_zip.read(name), None)

        if a.keys() != b.keys():
            differing.append((fqcn, ["method set differs"]))
            continue

        bad = []
        for key in a:
            if a[key] != b[key]:
                bad.append(f"{key} ({len(a[key])} vs {len(b[key])} bytes)")

        if bad:
            differing.append((fqcn, bad))
        else:
            identical.append(fqcn)

    total = len(identical) + len(differing)
    print(f"classes with identical instruction bytes: {len(identical)} / {total}")
    if differing:
        print(f"classes differing: {len(differing)}")
        if detail:
            print()
            for fqcn, bad in differing:
                print(f"=== {fqcn.split('.')[-1]}")
                for item in bad[:8]:
                    print(f"    {item}")
                if len(bad) > 8:
                    print(f"    ... and {len(bad) - 8} more")
        else:
            for fqcn, _ in differing:
                print(f"  {fqcn.split('.')[-1]}")


if __name__ == "__main__":
    main()
