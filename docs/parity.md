# Byte-level parity progress

Goal: the built jar should match the upstream `DeluxeMenus-1.13.3-Release.jar` byte
for byte.

## Where it stands

| Metric | Value |
| --- | --- |
| Jar entries identical | 92 / 92 |
| Resources byte-identical | 31 / 31 (all yml + manifest) |
| Classes bytecode-identical | 36 / 61 |
| Remaining differing classes | 25 |
| Remaining diff lines (normalised) | 1228 |
| Functional equivalence | identical (14-line probe report) |

`./gradlew compareJar` reports the same numbers and fails while any class differs.

## Why the class files cannot all match trivially

`src/` was recovered by decompiling the upstream jar. Decompiled source is not the
original source: javac orders the constant pool from details a decompiler drops, and
it chooses branch layouts based on how conditions are written. Two consequences:

1. **Raw bytes differ even for identical logic.** Constant-pool ordering alone makes
   most class files differ byte-wise. This is not fixable and not worth chasing.
2. **Instruction streams genuinely differ where the decompiler changed the shape.**
   The common case: the original returned early when a guard failed; the decompiler
   reconstructed it as `if (ok) { ... } else { return x; }` or a ternary. javac emits a
   different branch layout for each, so the instruction streams diverge.

Only (2) is worth fixing, and `tools/cmp-class.ps1` exists to find exactly those.

## What has been fixed

Every case below was verified to bring the class to zero diff lines:

| Class | Fix |
| --- | --- |
| 7 × `NMS_*.java` | `if (a && b) { success } else { return x; }` → early return on failure; `removeTag` inverted guard |
| `ClickAction` | `getDelay` early return, keeping the dead `long delay = 0L` (the original has it) |
| `LocationUtils` | `deserializeLocation` ternary → early return |
| `DeluxeMenusConfig` | two guards converted (582 → 570 lines) |

## How to continue

```bash
./gradlew jar
powershell -ExecutionPolicy Bypass -File tools/cmp-class.ps1 -All   # find what differs
powershell -ExecutionPolicy Bypass -File tools/cmp-class.ps1 -Classes <fqcn>
```

For each differing class, look at the instruction diff and ask what source shape
produces the baseline's branch layout:

- baseline jumps to the catch/return on guard failure → early return
- baseline evaluates both sides with one target → keep as `&&` expression
- baseline has a `lstore`/`lload` pair around a value → the original assigned to a
  local before returning it

Then rerun `cmp-class.ps1` for that single class until it reports `ALL IDENTICAL`.
Do not batch edits without re-checking: a wrong guess changes behaviour.

## Remaining classes, by diff size

```
DeluxeMenusConfig            570
PlayerListener               107
HasMetaRequirement            88
Menu                          65
ClickActionTask               56
DeluxeMenusCommands           56
PersistentMetaHandler         47
MenuHolder$1                  33
MenuHolder                    32
RequirementList               25
Metrics                       21
... 14 more, each <= 17
```

## Guardrails in place

- `checkBytecodeVersion` fails the build if any class targets above Java 8.
- `cmp-class.ps1` reports `ALL IDENTICAL` only when the normalised instruction
  streams are equal, so a false pass is not possible.
- The functional probe (`.verify/`) still asserts the plugin loads and reports
  identical state to the upstream jar; it passes.
