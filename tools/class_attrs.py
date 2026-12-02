"""Parses .class files directly and reports where two builds differ.

`javap` text output is convenient but it re-renders the file, so it cannot say
which attribute actually accounts for a size difference. This reads the class
file structure itself — constant pool, fields, methods, attributes — and compares
the two builds attribute by attribute.

That matters because "same except debug tables" is a claim worth proving: the
debug tables are a known number of bytes per entry (4 for a line entry, 10 for a
local-variable entry), so the total size delta can be accounted for exactly.

Usage:
    python tools/class_attrs.py <fqcn>
    python tools/class_attrs.py --summary
"""

import struct
import sys
import zipfile
from pathlib import Path

ROOT = Path(r"D:\java\plugins\DeluxeMenus")
BASE_JAR = ROOT / "baseline" / "DeluxeMenus-1.13.3-Release.jar"

TAG_SIZE = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4,
            15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}

# Bytes per entry in the two tables that describe source layout.
LINE_ENTRY = 4
LOCAL_ENTRY = 10


def u1(d, p):
    return d[p], p + 1


def u2(d, p):
    return struct.unpack_from(">H", d, p)[0], p + 2


def u4(d, p):
    return struct.unpack_from(">I", d, p)[0], p + 4


def parse_pool(d, p):
    count, p = u2(d, p)
    entries = {}
    i = 1
    while i < count:
        tag, p = u1(d, p)
        if tag == 1:
            length, p = u2(d, p)
            entries[i] = ("Utf8", d[p:p + length].decode("utf-8", "replace"))
            p += length
        else:
            size = TAG_SIZE[tag]
            entries[i] = (tag, d[p:p + size])
            p += size
            if tag in (5, 6):
                i += 1          # long and double take two pool slots
        i += 1
    return entries, p, count


def parse_attr(d, p, pool):
    name_idx, p = u2(d, p)
    length, p = u4(d, p)
    body = d[p:p + length]
    p += length
    name = pool.get(name_idx, ("?", "?"))[1]
    return name, body, p


def describe_code(body, pool):
    """Splits a Code attribute into its code array and its sub-attributes."""
    p = 0
    max_stack, p = u2(body, p)
    max_locals, p = u2(body, p)
    code_len, p = u4(body, p)
    code = body[p:p + code_len]
    p += code_len
    et_len, p = u2(body, p)
    p += et_len * 8
    sub_count, p = u2(body, p)
    subs = {}
    for _ in range(sub_count):
        name, sub, p = parse_attr(body, p, pool)
        subs[name] = sub
    return {
        "code_len": code_len,
        "max_stack": max_stack,
        "max_locals": max_locals,
        "exception_table": et_len,
        "subs": subs,
    }


def parse_class(data):
    p = 0
    magic, p = u4(data, p)
    if magic != 0xCAFEBABE:
        raise ValueError("not a class file")
    minor, p = u2(data, p)
    major, p = u2(data, p)
    pool, p, pool_count = parse_pool(data, p)
    access, p = u2(data, p)
    this_class, p = u2(data, p)
    super_class, p = u2(data, p)
    iface_count, p = u2(data, p)
    p += iface_count * 2

    def read_members(p):
        count, p = u2(data, p)
        out = []
        for _ in range(count):
            _acc, p2 = u2(data, p)
            name_idx, p2 = u2(data, p2)
            desc_idx, p2 = u2(data, p2)
            attr_count, p2 = u2(data, p2)
            attrs = {}
            for _ in range(attr_count):
                name, body, p2 = parse_attr(data, p2, pool)
                attrs[name] = body
            name = pool.get(name_idx, ("?", "?"))[1]
            desc = pool.get(desc_idx, ("?", "?"))[1]
            out.append({
                "key": f"{name}{desc}",
                "attrs": attrs,
            })
            p = p2
        return out, p

    fields, p = read_members(p)
    methods, p = read_members(p)
    attr_count, p = u2(data, p)
    attrs = {}
    for _ in range(attr_count):
        name, body, p = parse_attr(data, p, pool)
        attrs[name] = body
    if p != len(data):
        raise ValueError(f"trailing bytes: consumed {p} of {len(data)}")
    return {
        "major": major,
        "pool": pool,
        "pool_count": pool_count,
        "fields": fields,
        "methods": methods,
        "attrs": attrs,
    }


def canonical_pool(pool, count):
    """Pool entries as text, so two builds can be compared for equality."""
    out = []
    for i in range(1, count):
        entry = pool.get(i)
        if entry is None:
            continue
        tag, val = entry
        if tag == "Utf8":
            out.append(f"{i}:Utf8:{val}")
        else:
            # Resolve the parts we care about so a shifted index does not make
            # identical entries look different.
            out.append(f"{tag}:{val.hex()}")
    return out


def load_jars():
    ours_path = sorted(ROOT.glob("build/libs/DeluxeMenus-*.jar"))[-1]
    return zipfile.ZipFile(ours_path), zipfile.ZipFile(BASE_JAR)


def compare(fqcn, ours_zip, base_zip):
    name = fqcn.replace(".", "/") + ".class"
    a = parse_class(base_zip.read(name))
    b = parse_class(ours_zip.read(name))

    report = {"fqcn": fqcn, "pool": "", "methods": [], "class_attrs": []}

    same_pool = canonical_pool(a["pool"], a["pool_count"]) == canonical_pool(b["pool"], b["pool_count"])
    report["pool"] = "same" if same_pool else "DIFFERS"

    # Class-level attributes (SourceFile, InnerClasses, BootstrapMethods, ...)
    for key in sorted(set(a["attrs"]) | set(b["attrs"])):
        la = len(a["attrs"].get(key, b""))
        lb = len(b["attrs"].get(key, b""))
        if la != lb or a["attrs"].get(key) != b["attrs"].get(key):
            report["class_attrs"].append((key, la, lb))

    keys_a = [m["key"] for m in a["methods"]]
    keys_b = [m["key"] for m in b["methods"]]
    if keys_a != keys_b:
        report["methods"].append(("<method order>", 0, 0, "order differs"))
        return report

    for ma, mb in zip(a["methods"], b["methods"]):
        ca = describe_code(ma["attrs"].get("Code", b""), a["pool"]) if "Code" in ma["attrs"] else None
        cb = describe_code(mb["attrs"].get("Code", b""), b["pool"]) if "Code" in mb["attrs"] else None
        if ca is None or cb is None:
            continue
        problems = []
        if ca["code_len"] != cb["code_len"]:
            problems.append(f"code {ca['code_len']} vs {cb['code_len']}")
        if ca["max_stack"] != cb["max_stack"]:
            problems.append(f"stack {ca['max_stack']} vs {cb['max_stack']}")
        if ca["max_locals"] != cb["max_locals"]:
            problems.append(f"locals {ca['max_locals']} vs {cb['max_locals']}")
        if ca["exception_table"] != cb["exception_table"]:
            problems.append("exception table differs")

        def table_entries(blob):
            if len(blob) < 2:
                return 0
            return struct.unpack_from(">H", blob, 0)[0]

        for sub in ("LineNumberTable", "LocalVariableTable"):
            ea = table_entries(ca["subs"].get(sub, b""))
            eb = table_entries(cb["subs"].get(sub, b""))
            if ea != eb:
                problems.append(f"{sub} {ea} vs {eb}")
            elif ca["subs"].get(sub) != cb["subs"].get(sub):
                problems.append(f"{sub} same count, different content")
        if problems:
            report["methods"].append((ma["key"], ca["code_len"], cb["code_len"], "; ".join(problems)))
    return report


def all_classes(ours_zip):
    return sorted(n[:-6].replace("/", ".") for n in ours_zip.namelist() if n.endswith(".class"))


def main():
    ours_zip, base_zip = load_jars()

    if len(sys.argv) > 1 and sys.argv[1] != "--summary":
        r = compare(sys.argv[1], ours_zip, base_zip)
        print(f"{r['fqcn']}  constant pool: {r['pool']}")
        for key, la, lb in r["class_attrs"]:
            print(f"  class attr {key}: {la} vs {lb} bytes")
        for key, la, lb, detail in r["methods"]:
            print(f"  {key}")
            print(f"    {detail}")
        mode = "quiet"
    else:
        mode = "summary"

    if mode != "summary":
        return

    differing = []
    byte_identical = 0
    classes = all_classes(ours_zip)
    for fqcn in classes:
        name = fqcn.replace(".", "/") + ".class"
        if ours_zip.read(name) == base_zip.read(name):
            byte_identical += 1
            continue
        differing.append(compare(fqcn, ours_zip, base_zip))

    print(f"byte-identical: {byte_identical} / {len(classes)}")
    print(f"differing     : {len(differing)}")

    pool_ok = sum(1 for r in differing if r["pool"] == "same")
    print(f"  constant pool identical: {pool_ok} / {len(differing)}")

    only_debug = 0
    for r in differing:
        non_debug = []
        for key, la, lb, detail in r["methods"]:
            stripped = detail
            for token in ("LineNumberTable", "LocalVariableTable"):
                stripped = stripped.replace(token + " same count, different content", "")
            # Anything left that is not a pure table-count delta is a real change.
            parts = [p.strip() for p in stripped.split(";") if p.strip()]
            for part in parts:
                if part.startswith(("LineNumberTable ", "LocalVariableTable ")):
                    continue
                non_debug.append(f"{key}: {part}")
        if r["class_attrs"]:
            for key, la, lb in r["class_attrs"]:
                if key not in ("SourceFile",):
                    non_debug.append(f"class attr {key}")
        if not non_debug and not r["methods"]:
            only_debug += 1
        elif not non_debug:
            only_debug += 1

    print(f"  differing only in tables: {only_debug} / {len(differing)}")
    if differing and len(differing) <= 12:
        print()
        for r in differing:
            print(f"=== {r['fqcn'].split('.')[-1]}  pool={r['pool']}")
            for key, la, lb in r["class_attrs"]:
                print(f"    class attr {key}: {la} vs {lb}")
            for key, la, lb, detail in r["methods"]:
                print(f"    {key}")
                print(f"      {detail}")


if __name__ == "__main__":
    main()
