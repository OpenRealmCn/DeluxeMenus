"""Converts the `if (!MenuHolder.this.updating)` guard to an early return."""

import sys
from pathlib import Path

path = Path(r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\menu\MenuHolder.java")
lines = path.read_text(encoding="utf-8").splitlines()

target = "if (!MenuHolder.this.updating) {"
open_idx = next((i for i, l in enumerate(lines) if l.strip() == target), None)
if open_idx is None:
    raise SystemExit("guard not found")

indent = len(lines[open_idx]) - len(lines[open_idx].lstrip(" "))

depth = 0
close_idx = None
for j in range(open_idx, len(lines)):
    depth += lines[j].count("{") - lines[j].count("}")
    if depth == 0:
        close_idx = j
        break

new_lines = list(lines[:open_idx])
new_lines.append(" " * indent + "if (MenuHolder.this.updating) {")
new_lines.append(" " * (indent + 3) + "return;")
new_lines.append(" " * indent + "}")
new_lines.append("")

for j in range(open_idx + 1, close_idx):
    raw = lines[j]
    if raw.strip() == "":
        new_lines.append("")
        continue
    cur = len(raw) - len(raw.lstrip(" "))
    new_lines.append(" " * max(indent, cur - 3) + raw.lstrip())

new_lines.extend(lines[close_idx + 1:])
path.write_text("\n".join(new_lines), encoding="utf-8")
print(f"converted at {open_idx + 1} (close {close_idx + 1}); lines {len(lines)} -> {len(new_lines)}")
