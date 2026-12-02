package com.extendedclip.deluxemenus.hooks;

import com.extendedclip.deluxemenus.DeluxeMenus;
import me.arcaniax.hdb.api.HeadDatabaseAPI;
import org.bukkit.inventory.ItemStack;

public class HeadDatabaseHook implements ItemHook {
   private final HeadDatabaseAPI api = new HeadDatabaseAPI();

   @Override
   public ItemStack getItem(String... args) {
      if (args.length == 0) {
         return DeluxeMenus.getInstance().getHead().clone();
      }

      if (this.api == null) {
         return DeluxeMenus.getInstance().getHead().clone();
      }

      try {
         ItemStack sk = this.api.getItemHead(args[0]);
         return sk != null ? sk : DeluxeMenus.getInstance().getHead().clone();
      } catch (NullPointerException ex) {
         if (DeluxeMenus.isDebug()) {
            ex.printStackTrace();
         }

         return DeluxeMenus.getInstance().getHead().clone();
      }
   }
}
