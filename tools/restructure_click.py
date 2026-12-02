"""Restructures PlayerListener.onClick's click dispatch to match the baseline.

Decompiled shape:

    if (item.getClickHandler() != null) {
        ...click handling...
    } else {
        if (shift-left) { ... } else if (shift-right) { ... } ...
    }

Baseline shape (from bytecode: `return` at 158 then the shift checks at 159):

    if (item.getClickHandler() != null) {
        ...click handling...
        return;
    }
    if (shift-left) { ... } else if (shift-right) { ... } ...

The per-branch `return` is what makes each handler call end in `return` rather
than sharing one `goto` exit.
"""

from pathlib import Path

path = Path(r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\listener\PlayerListener.java")
lines = path.read_text(encoding="utf-8").split("\n")
norm = [l.rstrip("\r") for l in lines]

start = next(i for i, l in enumerate(norm) if l.strip() == "if (item.getClickHandler() != null) {")
indent = len(norm[start]) - len(norm[start].lstrip(" "))

# Find the `} else {` that separates the click branch from the shift chain.
else_idx = next(
    i for i in range(start + 1, len(norm))
    if norm[i] == " " * indent + "} else {"
)

# The shift chain's closing brace: the last line before the outer block closes.
depth = 0
outer_close = None
for j in range(else_idx, len(norm)):
    depth += norm[j].count("{") - norm[j].count("}")
    if depth == 0:
        outer_close = j
        break
if outer_close is None:
    raise SystemExit("unbalanced")

click_body = norm[start + 1:else_idx]
shift_body = norm[else_idx + 1:outer_close]

new = list(norm[:start])
new.extend(click_body)
new.append(" " * (indent + 3) + "return;")
new.append(" " * indent + "}")

# Shift chain: drop one nesting level.
# Its first line is `if (event.isShiftClick() ...` at indent+3.
first = shift_body[0]
cur = len(first) - len(first.lstrip(" "))
shift_indent = indent
for raw in shift_body:
    if raw.strip() == "":
        new.append("")
        continue
    c = len(raw) - len(raw.lstrip(" "))
    new.append(" " * max(shift_indent, c - 3) + raw.lstrip())

new.extend(norm[outer_close + 1:])


def balance(seq):
    return sum(l.count("{") - l.count("}") for l in seq)


if balance(new) != balance(norm):
    raise SystemExit(f"balance {balance(norm)} -> {balance(new)} ({len(norm)} -> {len(new)} lines)")

path.write_text("\n".join(new), encoding="utf-8")
print(f"restructured click dispatch at {start+1}; lines {len(norm)} -> {len(new)}")
