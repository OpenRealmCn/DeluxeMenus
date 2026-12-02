"""Converts one positive guard into an early return.

Usage:
    python tools/flatten_guard.py "<file>" "<method signature fragment>" "<guard line>"

Brace matching counts braces per line, so the matching close is found reliably
regardless of nesting inside the guard. The guard is replaced by its negation
plus a `return;`, and the former body is dedented one level.
"""

import sys
from pathlib import Path

if len(sys.argv) < 4:
    raise SystemExit('usage: flatten_guard.py <file> <method-fragment> <guard-line>')

file_path, method_fragment, guard_text = sys.argv[1], sys.argv[2], sys.argv[3]
path = Path(file_path)
lines = path.read_text(encoding="utf-8").splitlines()

method_start = next((i for i, l in enumerate(lines) if method_fragment in l), None)
if method_start is None:
    raise SystemExit(f"method not found: {method_fragment}")

open_idx = next((i for i in range(method_start, len(lines)) if lines[i].strip() == guard_text), None)
if open_idx is None:
    raise SystemExit(f"guard not found in method: {guard_text}")

indent = len(lines[open_idx]) - len(lines[open_idx].lstrip(" "))

depth = 0
close_idx = None
for j in range(open_idx, len(lines)):
    depth += lines[j].count("{") - lines[j].count("}")
    if depth == 0:
        close_idx = j
        break
if close_idx is None:
    raise SystemExit("unbalanced guard")

# Build the negated condition: swap != / ==, drop or add a leading !.
inner = guard_text[len("if ("):-len(") {")]
inner = inner.strip()
if inner.startswith("!"):
    inverted = inner[1:].strip()
elif " != " in inner:
    inverted = inner.replace(" != ", " == ")
elif " == " in inner:
    inverted = inner.replace(" == ", " != ")
else:
    inverted = "!(" + inner + ")"

new = list(lines[:open_idx])
new.append(" " * indent + f"if ({inverted}) {{")
new.append(" " * (indent + 3) + "return;")
new.append(" " * indent + "}")

body = lines[open_idx + 1:close_idx]
while body and body[-1].strip() == "":
    body.pop()
if body:
    new.append("")
for raw in body:
    if raw.strip() == "":
        new.append("")
        continue
    cur = len(raw) - len(raw.lstrip(" "))
    new.append(" " * max(indent, cur - 3) + raw.lstrip())

new.extend(lines[close_idx + 1:])


def balance(seq):
    return sum(l.count("{") - l.count("}") for l in seq)


if balance(new) != balance(lines):
    raise SystemExit(f"brace balance changed: {balance(lines)} -> {balance(new)}")

path.write_text("\n".join(new), encoding="utf-8")
print(f"converted: guard at {open_idx + 1}, close {close_idx + 1}; {guard_text} -> if ({inverted})")
