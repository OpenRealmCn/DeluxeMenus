package com.extendedclip.deluxemenus.listener;

import com.extendedclip.deluxemenus.DeluxeMenus;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;

public class NewerPlayerListener implements Listener {
   private final DeluxeMenus plugin;

   public NewerPlayerListener(DeluxeMenus plugin) {
      this.plugin = plugin;
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
   }

   @EventHandler
   public void onPickup(EntityPickupItemEvent e) {
      if (DeluxeMenus.getInstance().getNms().isAvailable() && DeluxeMenus.getInstance().getNms().getAccessor().hasTag(e.getItem().getItemStack(), "DM")) {
         e.getItem().remove();
      }
   }
}
