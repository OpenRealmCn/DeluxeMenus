package com.extendedclip.deluxemenus.requirement;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;

public class HasMoneyRequirement extends Requirement {
   private long amt;
   private final boolean invert;
   private final String placeholder;

   public HasMoneyRequirement(long amt, boolean invert, String placeholder) {
      this.amt = amt;
      this.invert = invert;
      this.placeholder = placeholder;
   }

   @Override
   public boolean evaluate(MenuHolder holder) {
      if (this.getInstance().getVault() == null) {
         return false;
      }

      long amount = this.amt;
      if (this.placeholder != null) {
         try {
            String expected = holder.setPlaceholders(this.placeholder);
            amount = Long.parseLong(expected);
         } catch (NumberFormatException ex) {
            if (DeluxeMenus.isDebug()) {
               ex.printStackTrace();
            }
         }
      }

      if (this.invert) {
         return !this.getInstance().getVault().hasEnough(holder.getViewer(), amount);
      }

      return this.getInstance().getVault().hasEnough(holder.getViewer(), amount);
   }
}
