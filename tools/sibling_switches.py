"""Restructures InputResultRequirement.evaluate into two sibling switches.

Current shape has the numeric switch nested inside the outer switch's `default:`
arm. javac fills the synthetic $SwitchMap in the order it visits switches, and
for a nested one it visits the inner first — so ours gets the numeric cases at
indices 1-5 and upstream has the string cases at 1-6.

A third experiment pins this down: two sibling switches fill in source order
(outer first, inner second), a nested one fills inner first. The baseline's
bytecode has `ireturn` at 157 immediately followed by the second switch at 158,
which is the sibling shape.

So the source becomes:

    switch (this.type) {
        case STRING_*: return ...;
        default: break;
    }

    int in, res;
    try {
        ...
    } catch (NumberFormatException ex) {
        ...
        return false;
    }

    switch (this.type) {
        case GREATER_THAN: ...
        default: return false;
    }
"""

from pathlib import Path

PATH = r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\requirement\InputResultRequirement.java"

OLD = """         default:
            int in;
            int res;
            try {
               in = Integer.parseInt(parsedInput);
               res = Integer.parseInt(parsedResult);
            } catch (NumberFormatException ex) {
               if (DeluxeMenus.isDebug()) {
                  ex.printStackTrace();
               }

               return false;
            }

            switch (this.type) {
               case GREATER_THAN:
                  return in > res;
               case GREATER_THAN_EQUAL_TO:
                  return in >= res;
               case EQUAL_TO:
                  return in == res;
               case LESS_THAN_EQUAL_TO:
                  return in <= res;
               case LESS_THAN:
                  return in < res;
               default:
                  return false;
            }
      }
   }
}"""

NEW = """         default:
            break;
      }

      int in;
      int res;
      try {
         in = Integer.parseInt(parsedInput);
         res = Integer.parseInt(parsedResult);
      } catch (NumberFormatException ex) {
         if (DeluxeMenus.isDebug()) {
            ex.printStackTrace();
         }

         return false;
      }

      switch (this.type) {
         case GREATER_THAN:
            return in > res;
         case GREATER_THAN_EQUAL_TO:
            return in >= res;
         case EQUAL_TO:
            return in == res;
         case LESS_THAN_EQUAL_TO:
            return in <= res;
         case LESS_THAN:
            return in < res;
         default:
            return false;
      }
   }
}"""


def main() -> None:
    path = Path(PATH)
    text = path.read_text(encoding="utf-8")
    if OLD not in text:
        raise SystemExit("pattern not found")
    path.write_text(text.replace(OLD, NEW, 1), encoding="utf-8")
    print("flattened evaluate into two sibling switches")


if __name__ == "__main__":
    main()
