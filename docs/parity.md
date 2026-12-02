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
| Classes instruction-identical | 57 / 61 |
| Functional equivalence | identical (14-line probe report) |

`byte-identical` trails `instruction-identical` because a class whose instructions
match can still differ in its debug line table. Six classes are in exactly that
state, and aligning them is not mechanical:

```
Metrics$SingleLineChart    9 bytes   needs +62 lines in Metrics.java
Metrics$1                  7 bytes   needs +78 lines
UpdateChecker$1            5 bytes
UpdateChecker$1$1          3 bytes
ClickActionTask$1          1 byte
DeluxeMenusConfig$2        1 byte
```

The offset is not uniform, so it is not one blank-block insertion: `Metrics.java`
would need 78 extra lines spread through the file to put each nested class on the
line the original used. That means reconstructing the original line layout, which
the decompiled source does not preserve.

## Remaining 4 classes, 3 methods

```
DeluxeMenusConfig        2 of 16 methods   getRequirements, d
ClickActionTask          1 of 2  methods   run
Metrics                  0 of 13 methods  identical (line table only)
```

`loadMenuItems` now matches exactly (1761 = 1761 instructions). What made it
work was branch *order*, not just branch content: the baseline puts the
create-new-TreeMap arm first, and javac only emits `ifeq` + `ifnonnull` in that
order. Swapping the two arms changed the whole tail of the method.

`getRequirements` is down to two hunks:

- the meta branch needs a `goto` after its warning. A trailing `break` in the
  last case of a switch is optimised away by javac, so the source shape that
  produces the baseline's explicit jump is not yet found.
- the optional-count loop wants `iload / iinc / istore`; `required++` gives a
  bare `iinc`, and both `required = required + 1` and `required += 1` were tried
  without matching.

`d()` differs by three instructions: the baseline opens with
`aload_0 / getfield plugin / pop`, i.e. it reads a field and discards it. No
legal Java statement produces that shape on its own, so it is left alone.

`ClickActionTask.run` is down to one instruction: the baseline ends the method
with `goto <return>` while javac folds our trailing `break` straight into
`return`. Adding any statement after the switch changes the shape but not to the
baseline's. Left as-is; it is the switch epilogue only.

`Menu`, `PlayerListener`, `MenuHolder`, `MenuHolder$1`, `Metrics`,
`DeluxeMenusConfig.loadMenu` and `DeluxeMenusCommands` reached full instruction
parity. The remaining instruction diff is 4 methods in 2 classes; `Metrics` still
differs at the byte level only through its debug line table.

`ClickActionTask.run` is down to one instruction: the baseline ends the method
with `goto <return>` while javac folds our trailing `break` straight into
`return`. Adding any statement after the switch changes the shape but not to the
baseline's. Left as-is; it is the switch epilogue only.

`DeluxeMenusConfig.getRequirements` is the one to be careful with: it is a
24-case switch whose case targets move whenever any case body changes size, so
an instruction-index diff on it is mostly noise. Change one case, then re-run the
comparison and read the raw `javap` for that case rather than the unified diff.

Work on a large class is easier with the method-level view:

```bash
python tools/cmp_methods.py com.extendedclip.deluxemenus.config.DeluxeMenusConfig
```

It prints `N of M methods differ` and a per-method unified diff, which turns a
113-line wall into a short list.

### Use a targeted reverse, not `git checkout --`

`git checkout -- <file>` reverts *every* change in that file, not the last
experiment. One attempt to undo a single `slotPriorityMap` tweak wiped five
verified edits made earlier in the same round. Use `git diff` plus an explicit
reverse patch, or commit after each verified change so the good state is
recoverable with `git checkout -- <file>` without losing anything.

This is cheap to avoid and expensive to notice: the build still passed, the file
still looked plausible, and only the diff count revealed the loss.

### Guard flattening can change behaviour, not just bytes

Inverting a guard is only safe when the baseline actually returns there. Check the
branch target before rewriting:

- `if<cc> ... return` → the source returned early. Safe to invert.
- `if<cc> ... goto <method end>` → the source fell through to a shared exit. Inverting
  it to `return` changes what runs.

This was not a byte-level detail. Flattening `loadMenu`'s size check made a menu with
no `size:` entry return immediately, where the baseline logs "Using default size of 54"
and keeps loading with size 54. A whole class of menus would have silently failed to
load. The probe was printing instructions 470-495 of both classes side by side: equal
counts (765 = 765) with exactly one differing opcode, `goto 1258` vs `return`, and the
`goto` target was the method end rather than the branch's own exit.

So the same byte comparison that drives this work also guards against this mistake:
a lone `goto`/`return` mismatch is a warning sign about control flow, not just layout.

### The bug that cost several attempts

A script that flattens `if (cond) { A } else { B }` into `if (!cond) { ... } B`
must build its prefix with `norm[:start + 1]`, keeping the opening `if (...) {`
line. Slicing to `norm[:start]` drops that line, so the rebuilt method is one
brace short and every attempt reports `balance: 0 -> -1`. That reads like a
counting error and sends you tuning the brace arithmetic, but it is a missing
source line. Probe it by printing `norm[start - 1]` and `norm[start]` before
trusting any balance check.

A second, related trap: `} else {` has one `{` and one `}`, so a depth counter
started at 0 on that line returns immediately. Start the count at 1 and iterate
from `else_idx + 1`.

Two cautions when reading the tool's output:

- Switch-table case targets print as bare numbers. They shift whenever anything
  earlier changes size, so they are filtered out; a diff that is only numbers is
  not a real difference.
- Restrict a rewrite to the target method's line range. `DeluxeMenusConfig` has an
  identical `if (type != null) {` at line 372 (outside any loop) and again inside
  `getClickHandler`; a global text replace converts the wrong one and produces
  `continue outside loop`.

The recurring shape, in one line: **wherever the baseline emits `if<cc> ... return`
or `if<cc> ... goto <loop head>`, the source was an early return or `continue`; where
it emits a positive jump over the body, the source kept the nested `if`.** Read the
jump before rewriting the guard — `PlayerListener.onClick` needed the nested form for
its `instanceof` check and early returns for everything after it.

Three hard shapes remain:

- **Local slot numbering.** `Metrics` and `Menu.removeCommand` differ only in which
  slot a variable occupies (`astore_1` vs `astore_3`). The original declared more
  locals before the same statement; the bytecode does not say what they were.
- **Decompiler nesting that is faithful.** `PlayerListener.onClick` is the case where
  converting `if (x instanceof Player) { ...whole body... }` to an early return made
  the diff *worse* (14 → 20). The nesting is what the baseline does; only its sibling
  methods needed inverting. Verify before assuming a guard should be inverted.
- **Overload selection (confirmed cause).** `DeluxeMenusCommands` calls
  `PlaceholderAPI.setPlaceholders` and the baseline's constant pool says the target is
  `(OfflinePlayer, String)`, while ours says `(Player, String)`. Both are passed the
  same variable: the baseline calls `Player.getName()` on that slot elsewhere, so the
  argument really is a `Player`.

  The difference is the library, not the source. PlaceholderAPI 2.11.6 declares both
  `setPlaceholders(OfflinePlayer, String)` and `setPlaceholders(Player, String)`
  (verified with `javap`), so javac picks the more specific `Player` overload. The
  upstream jar was compiled against a version that only had the `OfflinePlayer` one.

  Matching it would mean pinning an older PlaceholderAPI for compilation. That was
  not done: the two overloads delegate to the same implementation, so runtime
  behaviour is unchanged, and pinning an older API to satisfy a constant-pool entry
  would make the build depend on a version nobody runs.

## Converting a guard safely

Nested guards cannot be flattened by hand reliably — five attempts broke the brace
nesting. `tools/one_guard.py` converts exactly one guard per run: it finds the guard
line, finds its matching close by brace depth, replaces the guard with an early exit,
and dedents the body. Running it once per guard means each step can be compiled and
checked on its own.

```bash
python tools/one_guard.py            # by default converts `if (!updating)`-style guards
```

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
