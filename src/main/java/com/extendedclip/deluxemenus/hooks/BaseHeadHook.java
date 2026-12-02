package com.extendedclip.deluxemenus.hooks;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

public class BaseHeadHook implements ItemHook {
   private final Map<String, ItemStack> cache = new HashMap<>();

   @Override
   public ItemStack getItem(String... args) {
      if (args.length == 0) {
         return DeluxeMenus.getInstance().getHead().clone();
      }

      if (this.cache.containsKey(args[0])) {
         return this.cache.get(args[0]).clone();
      }

      try {
         ItemStack item = DeluxeMenus.getInstance().getHead().clone();
         SkullMeta meta = (SkullMeta)item.getItemMeta();
         GameProfile profile = this.getGameProfile(args[0]);
         Field profileField = meta.getClass().getDeclaredField("profile");
         profileField.setAccessible(true);
         profileField.set(meta, profile);
         item.setItemMeta(meta);
         this.cache.put(args[0], item);
         return item.clone();
      } catch (IllegalAccessException | NoSuchFieldException ex) {
         if (DeluxeMenus.isDebug()) {
            ex.printStackTrace();
         }

         return DeluxeMenus.getInstance().getHead().clone();
      }
   }

   public GameProfile getGameProfile(String input) {
      GameProfile profile = new GameProfile(UUID.randomUUID(), null);
      profile.getProperties().put("textures", new Property("textures", input));
      return profile;
   }
}
