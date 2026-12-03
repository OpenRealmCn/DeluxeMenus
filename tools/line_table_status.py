"""Counts how many classes have a matching LineNumberTable at every offset.

Line tables are worth counting separately from whole-file bytes: a class can have
an identical line table, identical code and a structurally identical
LocalVariableTable and still not be byte-identical, because the constant pool
interns entries in a compiler-specific order.

Usage:
    python tools/line_table_status.py [--list]
"""

import importlib.util
import sys
from pathlib import Path

ROOT = Path(r"D:\java\plugins\DeluxeMenus")


def load_parser():
    spec = importlib.util.spec_from_file_location("ca", ROOT / "tools" / "class_attrs.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


ca = load_parser()


def line_table(code_attr):
    """Returns [(offset, line)] for a Code attribute's LineNumberTable."""
    _stack, p = ca.u2(code_attr, 0)
    _locals, p = ca.u2(code_attr, p)
    code_len = ca.u4(code_attr, 4)[0]
    p = 8 + code_len
    et_len, p = ca.u2(code_attr, p)
    p += et_len * 8
    sub_count, p = ca.u2(code_attr, p)
    for _ in range(sub_count):
        _name, p = ca.u2(code_attr, p)
        length, p = ca.u4(code_attr, p)
        body = code_attr[p:p + length]
        p += length
        if len(body) < 2:
            continue
        count = int.from_bytes(body[:2], "big")
        if len(body) != 2 + count * 4:
            continue
        entries = []
        for i in range(count):
            off = int.from_bytes(body[2 + i * 4:4 + i * 4], "big")
            line = int.from_bytes(body[4 + i * 4:6 + i * 4], "big")
            if off <= code_len and 0 < line < 100000:
                entries.append((off, line))
        if entries:
            return entries
    return []


def tables(data):
    parsed = ca.parse_class(data)
    out = {}
    for method in parsed["methods"]:
        code = method["attrs"].get("Code")
        if code is None:
            continue
        out[method["key"]] = line_table(code)
    return out


def main() -> None:
    show = "--list" in sys.argv
    ours_zip, base_zip = ca.load_jars()

    identical = []
    differing = []
    for fqcn in ca.all_classes(ours_zip):
        name = fqcn.replace(".", "/") + ".class"
        a = tables(base_zip.read(name))
        b = tables(ours_zip.read(name))
        if a == b:
            identical.append(fqcn)
        else:
            bad = [k for k in a if a.get(k) != b.get(k)]
            differing.append((fqcn, bad))

    total = len(identical) + len(differing)
    print(f"classes with identical LineNumberTable: {len(identical)} / {total}")
    if differing:
        print(f"classes differing: {len(differing)}")
        if show:
            for fqcn, bad in differing:
                print(f"  {fqcn.split('.')[-1]}: {len(bad)} method(s), e.g. {bad[0][:48]}")


if __name__ == "__main__":
    main()
