package com.extendedclip.deluxemenus.nms;

import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public interface NmsAccessor {
   void sendJson(Player var1, String var2);

   boolean hasTag(ItemStack var1, String var2);

   boolean removeTag(ItemStack var1, String var2);

   ItemStack setTag(ItemStack var1, String var2);

   ItemStack setTag(ItemStack var1, String var2, String var3);

   ItemStack setTag(ItemStack var1, String var2, Integer var3);

   String getTags(ItemStack var1);

   ItemStack setEggType(ItemStack var1, EntityType var2);
}
