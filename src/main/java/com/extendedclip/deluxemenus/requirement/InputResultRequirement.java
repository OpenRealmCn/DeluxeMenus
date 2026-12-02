package com.extendedclip.deluxemenus.requirement;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;

public class InputResultRequirement extends Requirement {
   private final String input;
   private final String result;
   private final RequirementType type;

   public InputResultRequirement(RequirementType type, String input, String result) {
      this.input = input;
      this.result = result;
      this.type = type;
   }

   @Override
   public boolean evaluate(MenuHolder holder) {
      String parsedInput = holder.setPlaceholders(this.input);
      String parsedResult = holder.setPlaceholders(this.result);
      switch (this.type) {
         case STRING_CONTAINS:
            return parsedInput.contains(parsedResult);
         case STRING_EQUALS:
            return parsedInput.equals(parsedResult);
         case STRING_EQUALS_IGNORECASE:
            return parsedInput.equalsIgnoreCase(parsedResult);
         case STRING_DOES_NOT_CONTAIN:
            return !parsedInput.contains(parsedResult);
         case STRING_DOES_NOT_EQUAL:
            return !parsedInput.equals(parsedResult);
         case STRING_DOES_NOT_EQUAL_IGNORECASE:
            return !parsedInput.equalsIgnoreCase(parsedResult);
         default:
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
}
