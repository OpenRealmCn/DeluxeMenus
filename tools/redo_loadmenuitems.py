"""Reapplies the four loadMenuItems changes that were verified this round.

They were lost when a `git checkout --` meant to undo a single experiment
reverted the whole file. Each block is asserted before replacing, so if the
structure moved the script fails loudly instead of corrupting the file.
"""

import sys
from pathlib import Path

PATH = r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\config\DeluxeMenusConfig.java"


def collapse_guard(norm, guard_text, inverted, extra_lines):
    """Rewrite `if (cond) { body } else { <tail> }` as an early exit + flat body."""
    i_if = next((i for i, l in enumerate(norm) if l.strip() == guard_text), None)
    if i_if is None:
        return None, f"guard not found: {guard_text}"
    indent = len(norm[i_if]) - len(norm[i_if].lstrip(" "))
    i_else = next((i for i in range(i_if + 1, len(norm)) if norm[i] == " " * indent + "} else {"), None)
    if i_else is None:
        return None, f"else not found for: {guard_text}"
    depth = 1
    i_end = None
    for j in range(i_else + 1, len(norm)):
        depth += norm[j].count("{") - norm[j].count("}")
        if depth == 0:
            i_end = j
            break
    if i_end is None:
        return None, f"unbalanced: {guard_text}"

    tail = [l.strip() for l in norm[i_else + 1:i_end] if l.strip()]
    if tail != extra_lines:
        return None, f"unexpected else body {tail} for: {guard_text}"

    body = norm[i_if + 1:i_else]
    new = norm[:i_if]
    new.append(" " * indent + f"if ({inverted}) {{")
    for line in extra_lines:
        new.append(" " * (indent + 3) + line)
    new.append(" " * indent + "}")
    new.append("")
    for raw in body:
        if raw.strip() == "":
            new.append("")
            continue
        cur = len(raw) - len(raw.lstrip(" "))
        new.append(" " * max(indent, cur - 3) + raw.lstrip())
    new.extend(norm[i_end + 1:])
    return new, None


def main() -> None:
    path = Path(PATH)
    norm = [l.rstrip("\r") for l in path.read_text(encoding="utf-8").split("\n")]

    # 1. itemsPath guard
    norm2, err = collapse_guard(
        norm,
        "if (c.contains(itemsPath) && c.isConfigurationSection(itemsPath)) {",
        "!c.contains(itemsPath) || !c.isConfigurationSection(itemsPath)",
        ["return null;"],
    )
    if err:
        sys.exit(err)
    norm = norm2
    print("1/4 itemsPath guard")

    # 2. itemKeys guard
    norm2, err = collapse_guard(
        norm,
        "if (itemKeys != null && !itemKeys.isEmpty()) {",
        "itemKeys == null || itemKeys.isEmpty()",
        ["return null;"],
    )
    if err:
        sys.exit(err)
    norm = norm2
    print("2/4 itemKeys guard")

    text = "\n".join(norm)

    # 3. hand branch: check main_hand/off_hand first
    old = """            } else if (!mat.equalsIgnoreCase("main_hand") && !mat.equalsIgnoreCase("off_hand")) {
               Material m = Material.getMaterial(mat.toUpperCase());
               if (m == null) {
                  this.plugin.getLogger().warning("Material for item: " + key + " in menu: " + name + " is not a valid material name / id!");
                  this.plugin.getLogger().warning("Skipping item: " + key);
                  continue;
               }

               menuItem.setMaterial(m);
            } else {
               menuItem.setHandItem(mat);
            }"""
    new = """            } else if (mat.equalsIgnoreCase("main_hand") || mat.equalsIgnoreCase("off_hand")) {
               menuItem.setHandItem(mat);
            } else {
               Material m = Material.getMaterial(mat.toUpperCase());
               if (m == null) {
                  this.plugin.getLogger().warning("Material for item: " + key + " in menu: " + name + " is not a valid material name / id!");
                  this.plugin.getLogger().warning("Skipping item: " + key);
                  continue;
               }

               menuItem.setMaterial(m);
            }"""
    if old not in text:
        old2, new2 = old.replace("\n", "\r\n"), new.replace("\n", "\r\n")
        if old2 not in text:
            sys.exit("hand branch not found")
        text = text.replace(old2, new2, 1)
    else:
        text = text.replace(old, new, 1)
    print("3/4 hand branch")

    # 4. hoist the slot list into a local
    old4 = """            if (c.contains(currentPath + "slots") && c.isList(currentPath + "slots")) {
               for (String slot : c.getStringList(currentPath + "slots")) {"""
    new4 = """            if (c.contains(currentPath + "slots") && c.isList(currentPath + "slots")) {
               List<String> slotList = c.getStringList(currentPath + "slots");
               for (String slot : slotList) {"""
    if old4 not in text:
        old4, new4 = old4.replace("\n", "\r\n"), new4.replace("\n", "\r\n")
        if old4 not in text:
            sys.exit("slot loop not found")
    text = text.replace(old4, new4, 1)
    print("4/4 slot list hoist")

    path.write_text(text, encoding="utf-8")
    print("reapplied")


if __name__ == "__main__":
    main()
