# Byte-level parity progress

Goal: the built jar should match the upstream `DeluxeMenus-1.13.3-Release.jar` byte
for byte.

## Key finding: byte equality IS reachable

`HasItemRequirement.class` is now **byte-identical** to the baseline (0 differing
bytes out of 1233). The class started out differing in 6 bytes, all of them inside
the `LineNumberTable`.

So the obstacle is not the compiler. Two things have to line up:

1. **Instruction stream** — same branch shapes. `tools/cmp-class.ps1` checks this.
2. **Source line numbers** — the debug line table is emitted from the source, so the
   reconstructed file must put each statement on the same line the original did.

For `HasItemRequirement` that meant one extra blank line after the imports (the
original file starts one line later) and no blank line before the final `return`.

Word of warning: the source comes from a decompiler, so line numbers drift
everywhere. Every class needs the same two-part alignment. It is mechanical, but it
cannot be batched blindly.

## Where it stands

| Metric | Value |
| --- | --- |
| Jar entries identical | 92 / 92 |
| Resources byte-identical | 31 / 31 |
| Classes byte-identical | 8 / 61 |
| Classes instruction-identical | 52 / 61 |
| Functional equivalence | identical (14-line probe report) |

`byte-identical` trails `instruction-identical` because a class whose instructions
match can still differ in its debug line table. Aligning that is a separate,
mechanical step (see Method).

## Remaining 8 classes

```
DeluxeMenusConfig            118   many scattered guards
Menu                          14
PlayerListener                14   nested onClick guards are faithful
Metrics                       19   local slot numbering differs
MenuHolder$1                  11
DeluxeMenusCommands           10   PlaceholderAPI overload picks a wider type
MenuHolder                    10   index loop was decompiled as for-each
ClickActionTask                3   switch default branch
```

Three hard shapes remain:

- **Local slot numbering.** `Metrics` differs only in which slot a variable occupies
  (`aload 5` vs `aload 8`). The original declared its locals in a different order;
  matching it means reordering declarations, and the bytecode alone does not say
  where each one started.
- **Decompiler nesting that is faithful.** `PlayerListener.onClick` is the case where
  converting `if (x instanceof Player) { ...whole body... }` to an early return made
  the diff *worse* (14 → 20). The nesting is what the baseline does; only its sibling
  methods needed inverting. Verify before assuming a guard should be inverted.
- **Overload selection.** `DeluxeMenusCommands` calls
  `PlaceholderAPI.setPlaceholders` with a static type of `OfflinePlayer`, while the
  decompiled source passes a `Player`, so javac picks the `Player` overload and the
  call site differs. Restoring it needs the original intermediate variable, not just
  a cast at the call.

## Method

```bash
./gradlew jar
powershell -ExecutionPolicy Bypass -File tools/cmp-class.ps1 -All      # instruction-level
```

Then for each remaining class:

1. Read the instruction diff. Ask what source shape produces the baseline's branch
   layout (see the table below).
2. Rebuild, rerun the single-class check until it says `ALL IDENTICAL`.
3. Compare the raw bytes; if only the line table differs, align source line numbers
   by adding or removing blank lines until the byte count reaches zero.

```powershell
# byte-level check for one class
$jdk8 = 'C:\Program Files\Zulu\zulu-8\bin\javap.exe'
& $jdk8 -l -p -cp build\classes\java\main <fqcn>   # our line table
& $jdk8 -l -p -cp $env:TEMP\dmbase <fqcn>          # baseline line table
```

## Source shapes that were verified to match

| Baseline bytecode says | Source shape |
| --- | --- |
| jumps straight to catch/return on guard failure | `if (bad) return x;` then the body |
| whole body sits inside one guard | `if (ok) { ...body... } return x;` |
| one shared `ireturn` after both branches | separate `if/return` pairs, not a ternary |
| `lstore`/`lload` around a value | assign to a local, then `return` the local |
| `ifne` on the success path | invert the guard: `if (!ok) return false;` |

## Remaining, by diff size

```
DeluxeMenusConfig            118
HasMetaRequirement            36
PersistentMetaHandler         27
PlayerListener                23
Menu                          23
Metrics                       19
MenuHolder$1                  11
DeluxeMenusCommands           10
MenuHolder                    10
... 11 more, each <= 6
```
