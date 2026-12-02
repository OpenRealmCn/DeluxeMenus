"""Rewrites the two-ifs form into the nested if/else the baseline uses.

The baseline emits `ifeq` to the else-arm when hasViewRequirement is false, which
only the nested form produces.
"""

from pathlib import Path

path = Path(r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\menu\Menu.java")
text = path.read_text(encoding="utf-8")

I = " " * 20          # 20 spaces: indent of the inner `if`
I1 = " " * 23         # body

old = (
    f"{I}if (!item.hasViewRequirement()) {{\n"
    f"{I1}activeItems.add(item);\n"
    f"{I1}break;\n"
    f"{I}}}\n"
    f"\n"
    f"{I}if (item.getViewRequirements().evaluate(holder)) {{\n"
    f"{I1}activeItems.add(item);\n"
    f"{I1}break;\n"
    f"{I}}}\n"
)

new = (
    f"{I}if (item.hasViewRequirement()) {{\n"
    f"{I1}if (item.getViewRequirements().evaluate(holder)) {{\n"
    f"{I1}   activeItems.add(item);\n"
    f"{I1}   break;\n"
    f"{I1}}}\n"
    f"{I}}} else {{\n"
    f"{I1}activeItems.add(item);\n"
    f"{I1}break;\n"
    f"{I}}}\n"
)

if old not in text:
    # Try LF-only in case the file was normalised.
    old_lf = old.replace("\n", "\r\n")
    if old_lf in text:
        path.write_text(text.replace(old_lf, new.replace("\n", "\r\n"), 1), encoding="utf-8")
        print("rewritten (CRLF)")
        raise SystemExit
    raise SystemExit("pattern not found")

path.write_text(text.replace(old, new, 1), encoding="utf-8")
print("rewritten")
