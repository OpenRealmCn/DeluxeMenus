"""Moves InputResultRequirement's inner switch into a helper method.

`evaluate` has two switches over the same enum: an outer one for the string
types and an inner numeric one inside `default`. javac fills the synthetic
$SwitchMap in the order it meets the switches, and ours comes out with the
numeric cases first while upstream has the string cases first — so the map
indices, and therefore both tableswitch ranges, differ.

Extracting the inner switch leaves `evaluate` with a single switch, which is the
only ordering javac can produce there. Whether that matches upstream is the
question this change answers.
"""

from pathlib import Path

PATH = r"D:\java\plugins\DeluxeMenus\src\main\java\com\extendedclip\deluxemenus\requirement\InputResultRequirement.java"


def main() -> None:
    path = Path(PATH)
    text = path.read_text(encoding="utf-8")
    old = """         default:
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
    new = """         default:
            return this.evaluateNumeric(parsedInput, parsedResult);
      }
   }

   private boolean evaluateNumeric(String parsedInput, String parsedResult) {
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
    if old not in text:
        raise SystemExit("pattern not found")
    path.write_text(text.replace(old, new, 1), encoding="utf-8")
    print("extracted evaluateNumeric")


if __name__ == "__main__":
    main()
