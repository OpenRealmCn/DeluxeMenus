package com.extendedclip.deluxemenus.hooks;

import com.extendedclip.deluxemenus.DeluxeMenus;
import net.sothatsit.heads.api.HeadsAPI;
import org.bukkit.inventory.ItemStack;

public class HeadsHook implements ItemHook {
   @Override
   public ItemStack getItem(String... args) {
      if (args.length == 0) {
         return DeluxeMenus.getInstance().getHead().clone();
      }

      try {
         ItemStack sk = HeadsAPI.getHead(Integer.parseInt(args[0])).getItem();
         return sk != null ? sk : DeluxeMenus.getInstance().getHead().clone();
      } catch (Exception ex) {
         if (DeluxeMenus.isDebug()) {
            ex.printStackTrace();
         }

         return DeluxeMenus.getInstance().getHead().clone();
      }
   }
}
