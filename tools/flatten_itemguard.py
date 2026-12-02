"""Flattens loadMenuItems' outer item guard into an early continue.

Shape now:

    for (String key : itemKeys) {
        String currentPath = ...;
        if (!c.contains(currentPath + "material")) {
            warning(...);
            warning(...);
        } else {
            ...306 lines...
        }
    }

Shape upstream (its bytecode jumps back to the loop head after the warnings):

    for (String key : itemKeys) {
        String currentPath = ...;
        if (!c.contains(currentPath + "material")) {
            warning(...);
            warning(...);
            continue;
        }
        ...306 lines, one level shallower...
    }

Only the framing changes; the inner text is dedented, never rewritten.
"""

from pathlib import Path

PATH = r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\config\DeluxeMenusConfig.java"


def main() -> None:
    path = Path(PATH)
    norm = [l.rstrip("\r") for l in path.read_text(encoding="utf-8").split("\n")]

    method = next(i for i, l in enumerate(norm)
                  if "private Map<Integer, TreeMap<Integer, MenuItem>> loadMenuItems" in l)
    guard = next(i for i in range(method, len(norm))
                 if norm[i].strip() == 'if (!c.contains(currentPath + "material")) {')
    else_line = next(i for i in range(guard, len(norm)) if norm[i].strip() == "} else {")
    indent = len(norm[guard]) - len(norm[guard].lstrip(" "))
    assert indent == len(norm[else_line]) - len(norm[else_line].lstrip(" "))

    depth = 1
    close = None
    for j in range(else_line + 1, len(norm)):
        depth += norm[j].count("{") - norm[j].count("}")
        if depth == 0:
            close = j
            break
    if close is None:
        raise SystemExit("unbalanced else")

    warn = norm[guard + 1:else_line]
    body = norm[else_line + 1:close]
    print(f"guard {guard+1}, else {else_line+1}..{close+1}, body {len(body)} lines")

    new = list(norm[:guard])
    new.append(norm[guard])
    new.extend(warn)
    new.append(" " * (indent + 3) + "continue;")
    new.append(" " * indent + "}")
    for raw in body:
        if raw.strip() == "":
            new.append("")
            continue
        cur = len(raw) - len(raw.lstrip(" "))
        new.append(" " * max(indent, cur - 3) + raw.lstrip())
    new.extend(norm[close + 1:])

    b1 = sum(l.count("{") - l.count("}") for l in norm)
    b2 = sum(l.count("{") - l.count("}") for l in new)
    print("balance:", b1, "->", b2)
    if b1 != b2:
        raise SystemExit("balance mismatch")
    path.write_text("\n".join(new), encoding="utf-8")
    print("flattened the item guard")


if __name__ == "__main__":
    main()
