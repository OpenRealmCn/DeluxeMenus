"""Converts two nested guards in getClickHandler into continue statements.

Both guards live inside `for (String command : commands)`. Guards with identical
text exist elsewhere in the file (line 372 has the same `if (type != null) {`),
so the rewrite is restricted to the line range of getClickHandler.
"""

from pathlib import Path

path = Path(r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\config\DeluxeMenusConfig.java")
lines = path.read_text(encoding="utf-8").splitlines()

# Restrict to getClickHandler's body.
start = next(i for i, l in enumerate(lines) if "private ClickHandler getClickHandler" in l)
end = next(i for i in range(start + 1, len(lines)) if lines[i].strip() == "}" and lines[i].startswith("   }"))


def matching_close(open_idx: int) -> int:
    depth = 0
    for j in range(open_idx, len(lines)):
        depth += lines[j].count("{") - lines[j].count("}")
        if depth == 0:
            return j
    raise SystemExit("unbalanced")


def convert(guard_text: str, inverted: str, exit_stmt: str, lo: int, hi: int) -> tuple[int, int]:
    global lines
    open_idx = next(i for i in range(lo, hi) if lines[i].strip() == guard_text)
    indent = len(lines[open_idx]) - len(lines[open_idx].lstrip(" "))
    close_idx = matching_close(open_idx)

    new = list(lines[:open_idx])
    new.append(" " * indent + inverted + " {")
    new.append(" " * (indent + 3) + exit_stmt)
    new.append(" " * indent + "}")

    for raw in lines[open_idx + 1:close_idx]:
        if raw.strip() == "":
            new.append("")
            continue
        cur = len(raw) - len(raw.lstrip(" "))
        new.append(" " * max(indent, cur - 3) + raw.lstrip())

    new.extend(lines[close_idx + 1:])
    lines = new
    print(f"converted line {open_idx + 1}: {guard_text}")
    return lo, hi - (close_idx - open_idx) + 2


# Inner guard first (it is nested inside the outer one, so handle it before the
# outer guard's line numbers shift).
lo, hi = start, end
lo, hi = convert("if (type != null) {", "if (type == null)", "continue;", lo, hi)
convert("if (command != null && !command.isEmpty()) {", "if (command == null || command.isEmpty())", "continue;", lo, hi)

path.write_text("\n".join(lines), encoding="utf-8")
print("done")
