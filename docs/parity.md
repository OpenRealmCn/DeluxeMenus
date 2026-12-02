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
| Classes instruction-identical | 59 / 61 |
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

## Where the work stands

Instruction level: two classes still differ, one method each.

```
DeluxeMenusConfig.d()                    3 instructions (see below)
DeluxeMenusCommands.onCommand            one local slot, 8 here vs 9 upstream
```

Every other method in every class matches instruction for instruction, constant
pool included. Total diff at the class-text level is 9 lines.

Byte level: 8 of 61 classes are byte-identical. The rest differ only in debug
tables (LineNumberTable / LocalVariableTable), which come from the decompiled
source not reproducing the original blank-line and comment layout.

### `else` versus `continue`, the recurring shape

Four rounds of work kept finding the same difference in different methods:

```java
// what the decompiler produced     // what upstream had
if (cond) {                         if (cond) {
    warning(...);                       warning(...);
} else {                                continue;
    ...the rest of the loop body...  }
}                                   ...the rest of the loop body...
```

`continue` jumps straight back to the loop head; the else arm jumps past itself
first. javac emits different branch targets, so the bytecode differs even though
behaviour is identical. This was the cause of every remaining difference in
`onCommand`, `loadMenuItems`, `getRequirements`, `DeluxeMenusConfig$1.onClick`
and `Menu.lambda$openMenu$1`.

Flattening one of these is mechanical once the boundaries are known, but two
things go wrong easily:

- Find the guard's own close by counting braces from the *next* line with depth
  1. Starting at depth 0 on the `} else {` line returns it immediately, because
  that line has one brace of each.
- Scope the search. `DeluxeMenusConfig` has an identical
  `if (type == null) {` in an earlier method; a file-wide search matches that
  one and the rewrite lands in the wrong place. This is the same trap recorded
  further down under `getClickHandler`.

### What is left

`DeluxeMenusConfig.d()` opens with `aload_0 / getfield plugin / pop` — reading a
field and discarding it. No legal Java statement produces that: `x.y;` is only a
statement when `y` is a call, and every assignment form emits `astore`. Most
likely the decompiler dropped a sibling statement.

`DeluxeMenusCommands.onCommand` puts `Menu menu` in slot 8 where upstream uses 9,
meaning upstream had slot 8 still occupied at that point by something the
decompiled source does not declare. The instruction counts are equal (673 = 673)
and behaviour is unaffected; only the slot number differs.

### The PlaceholderAPI overload, solved

The last instruction-level difference outside `d()` was a Methodref:
`setPlaceholders(OfflinePlayer, String)` upstream versus
`setPlaceholders(Player, String)` here. Versions 2.11.5 through 2.12.3 all declare
both overloads, so the old API cannot be pulled in to force the choice.

The fix is a compile-time stub in the existing `stubs` source set that declares
only the `OfflinePlayer` forms, plus putting the stub output *first* on
compileJava's classpath so it shadows the real class. javac then resolves exactly
as the original build did. The stub is never packaged; the plugin links against
the real PlaceholderAPI at runtime.

That is worth doing rather than skipping: it is a real constant-pool difference
in the shipped jar, not a cosmetic one.

### `d()` is the last instruction-level gap

The baseline opens `d()` with `aload_0 / getfield plugin / pop`, reading a field
and discarding it. No legal Java statement produces that on its own — `x.y;` is
only a statement when `y` is a call, and every assignment form emits `astore`
rather than `pop`. Most likely the decompiler dropped a sibling statement.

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
