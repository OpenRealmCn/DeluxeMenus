"""Flattens getRequirements' two nested guards into early continues.

Shape now:

    for (String key : ...) {
        this.d(...);
        String rPath = ...;
        if (!c.contains(rPath + ".type")) {
            warning(...);
        } else {
            RequirementType type = RequirementType.getType(...);
            if (type == null) {
                warning(...);
            } else {
                ...body indented two extra levels...
            }
        }
    }

Shape upstream (its bytecode does `goto <loop head>` after each warning):

    for (String key : ...) {
        this.d(...);
        String rPath = ...;
        if (!c.contains(rPath + ".type")) {
            warning(...);
            continue;
        }
        RequirementType type = RequirementType.getType(...);
        if (type == null) {
            warning(...);
            continue;
        }
        ...body, two levels shallower...
    }

Only this outer framing changes; the body text is dedented, never rewritten,
which matters because it holds a 24-case switch.
"""

from pathlib import Path

PATH = r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\config\DeluxeMenusConfig.java"


def close_of(norm, open_idx):
    depth = 0
    for j in range(open_idx, len(norm)):
        depth += norm[j].count("{") - norm[j].count("}")
        if depth == 0:
            return j
    raise SystemExit(f"unbalanced from {open_idx + 1}")


def main() -> None:
    path = Path(PATH)
    norm = [l.rstrip("\r") for l in path.read_text(encoding="utf-8").split("\n")]

    outer = next(i for i, l in enumerate(norm) if l.strip() == 'if (!c.contains(rPath + ".type")) {')
    outer_else = next(i for i in range(outer, len(norm)) if norm[i].strip() == "} else {")
    # Search from the outer guard: an identical `if (type == null)` exists in an
    # earlier method, and matching it there is what broke the first attempt.
    inner = next(i for i in range(outer, len(norm)) if norm[i].strip() == "if (type == null) {")
    inner_else = next(i for i in range(inner, len(norm)) if norm[i].strip() == "} else {")
    inner_close = close_of(norm, inner)
    outer_close = close_of(norm, outer)

    assert outer < outer_else < inner < inner_else < inner_close < outer_close, "unexpected nesting"
    indent = len(norm[outer]) - len(norm[outer].lstrip(" "))
    print(f"outer {outer+1} else {outer_else+1} inner {inner+1} inner_else {inner_else+1} "
          f"inner_close {inner_close+1} outer_close {outer_close+1}")

    body = norm[inner_else + 1:inner_close]
    warn_outer = norm[outer + 1:outer_else]
    warn_inner = norm[inner + 1:inner_else]
    type_decl = norm[outer_else + 1:inner]

    assert len(type_decl) == 1 and "RequirementType type" in type_decl[0], type_decl

    new = list(norm[:outer])
    # Guard 1
    new.append(" " * indent + 'if (!c.contains(rPath + ".type")) {')
    for raw in warn_outer:
        new.append(raw)
    new.append(" " * (indent + 3) + "continue;")
    new.append(" " * indent + "}")
    new.append("")
    # Type lookup, now at loop-body level
    new.append(" " * indent + type_decl[0].strip())
    # Guard 2
    new.append(" " * indent + "if (type == null) {")
    for raw in warn_inner:
        new.append(raw)
    new.append(" " * (indent + 3) + "continue;")
    new.append(" " * indent + "}")
    new.append("")
    # Body: two levels shallower (6 spaces).
    for raw in body:
        if raw.strip() == "":
            new.append("")
            continue
        cur = len(raw) - len(raw.lstrip(" "))
        new.append(" " * max(indent, cur - 6) + raw.lstrip())

    new.extend(norm[outer_close + 1:])

    b1 = sum(l.count("{") - l.count("}") for l in norm)
    b2 = sum(l.count("{") - l.count("}") for l in new)
    print("balance:", b1, "->", b2)
    if b1 != b2:
        raise SystemExit("balance mismatch")

    path.write_text("\n".join(new), encoding="utf-8")
    print("flattened getRequirements' guards")


if __name__ == "__main__":
    main()
