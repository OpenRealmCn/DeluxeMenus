package com.extendedclip.deluxemenus.action;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import java.util.concurrent.ThreadLocalRandom;

public class ClickAction {
   private ActionType type;
   private String executable;
   private String delay;
   private String chance;

   public ClickAction(ActionType type, String executable) {
      this.setType(type);
      this.setExecutable(executable);
      this.setDelay(null);
      this.setChance(null);
   }

   public ActionType getType() {
      return this.type;
   }

   public void setType(ActionType type) {
      this.type = type;
   }

   public String getExecutable() {
      return this.executable;
   }

   public void setExecutable(String executable) {
      this.executable = executable;
   }

   public void setDelay(String delay) {
      this.delay = delay;
   }

   public boolean hasDelay() {
      return this.delay != null;
   }

   public String getChance() {
      return this.chance;
   }

   public void setChance(String chance) {
      this.chance = chance;
   }

   public long getDelay(MenuHolder holder) {
      if (this.delay != null && !this.delay.isEmpty()) {
         String holdersDelay = holder.setPlaceholders(this.delay);
         long delay = 0L;

         try {
            return Long.parseLong(holdersDelay);
         } catch (NumberFormatException ex) {
            return 0L;
         }
      } else {
         return 0L;
      }
   }

   public boolean checkChance(MenuHolder holder) {
      if (this.chance == null) {
         return true;
      }

      String holdersChance = holder.setPlaceholders(this.chance);
      double chance = 0.0;

      try {
         chance = Double.parseDouble(holdersChance);
      } catch (NumberFormatException var7) {
      }

      if (chance >= 100.0) {
         return true;
      }

      double random = ThreadLocalRandom.current().nextDouble() * 100.0;
      random = Double.parseDouble(DeluxeMenus.getInstance().getDecimalFormat().format(random));
      return random <= chance;
   }
}
