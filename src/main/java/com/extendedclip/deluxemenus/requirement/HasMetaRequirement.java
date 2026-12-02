package com.extendedclip.deluxemenus.requirement;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import org.bukkit.entity.Player;


public class HasMetaRequirement extends Requirement {
   private final String key;
   private final String value;
   private final String type;
   private final boolean invert;

   public HasMetaRequirement(String key, String type, String value, boolean invert) {
      this.key = key;
      this.type = type.toUpperCase();
      this.value = value;
      this.invert = invert;
   }

   @Override
   public boolean evaluate(MenuHolder holder) {
      Player player = holder.getViewer();
      if (player == null) {
         return false;
      }

      String parsedKey = holder.setPlaceholders(this.key);
      String metaVal = DeluxeMenus.getInstance().getPersistentMetaHandler().getMeta(player, parsedKey, this.type, null);
      if (metaVal == null) {
         return this.invert ? true : false;
      }

      String expected = holder.setPlaceholders(this.value);
      metaVal = holder.setPlaceholders(metaVal);
      switch (this.type) {
         case "STRING":
         case "BOOLEAN":
            return this.invert ? !metaVal.equalsIgnoreCase(expected) : metaVal.equalsIgnoreCase(expected);
         case "INTEGER":
         case "LONG":
            try {
               long netaNum = Long.parseLong(metaVal);
               long toCheck = Long.parseLong(expected);
               boolean pass = netaNum >= toCheck;
               return this.invert ? !pass : pass;
            } catch (Exception var14) {
            }
         case "DOUBLE":
            try {
               double netaNum = Double.parseDouble(metaVal);
               double toCheck = Double.parseDouble(expected);
               boolean pass = netaNum >= toCheck;
               return this.invert ? !pass : pass;
            } catch (Exception var13) {
            }
         default:
            return this.invert ? true : false;
      }
   }
}
