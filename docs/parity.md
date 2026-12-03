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

```
python tools/parity_report.py               # four levels
python tools/cmp_code_bytes.py --detail     # raw instruction bytes per method
python tools/line_table_status.py --list    # per-class line tables
python tools/line_targets.py <fqcn>         # baseline line table as a spec
```

```
resources byte-identical      : 31 / 31
classes code-identical        : 58 / 61
classes instructions ok       : 59 / 61
classes line tables identical :  9 / 61
classes byte-identical        :  8 / 61
```

### Functional equivalence, measured on a real server

`.verify` loads each jar on Paper 1.16.5 in turn and has a small probe plugin
record what the plugin exposes. Both builds must report the same lines or
`compare` fails.

The probe records plugin metadata (version, main class, api-version, authors,
softdepend, commands, permissions, generated files, public API methods) and then
walks the loaded menus through reflection, recording each menu's size and each
item's slot, priority, material, amount, display name and lore. Reflection keeps
the probe identical for either jar.

That is 18 lines today, all matching, including the menu contents:

```
menu basicsmenu size=9 items=[0->[1:mat=STONEamt=1slot=0prio=1
    name=&aThis is a special stonelore=[&aTest1, &cTest2, &eTest3]]]
```

### Byte-identical output is not reproducible

This was tested rather than assumed, because it decides whether the goal is
reachable at all.

The last 52 classes differ from the baseline in constant-pool interning order
(their pools hold the same entries) and in debug tables. If that ordering came
from the compiler, matching the compiler would fix it. So the same small class
was built four ways:

```
javac 1.8.0_512 (in use here)   Methodref before Class
javac 1.8.0_265 (2020-era)      Methodref before Class
javac 11 with -source/-target 8 Methodref before Class
Eclipse ECJ 3.26                Methodref before Class
```

The baseline has `Class` before `Methodref` in those positions. None of the four
produces that order, so the upstream jar is not plain javac output — it very
likely went through a post-processing step whose configuration cannot be
recovered from the artifact.

One cause explains three separate anomalies:

- the constant-pool ordering,
- `onCommand`'s local-slot allocation (upstream keeps `menu` in slot 9 where this
  javac reuses 8 after `placeholder`'s scope ends), and
- `d()`'s `aload_0 / getfield / pop` prologue, which reads a field and discards
  it — not something a Java statement produces, but a plausible optimizer
  artifact.

So byte-identical output would need the original toolchain, not the original
source. Matching the source further cannot get there.

### What can still be improved, and what it is worth

Line tables are the one remaining thing that source layout controls. Nine of 61
match today; the rest are reachable with effort, one class at a time, because the
baseline's table is a complete per-offset specification once the code matches
(`tools/line_targets.py` prints it, `StringUtils` was done that way).

That work makes the diff smaller but cannot make it zero, for the reason above.
It also tends to improve the source while it is being done: `StringUtils` gained
comments explaining its two colour paths while its line numbers were aligned.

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
