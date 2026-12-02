package com.extendedclip.deluxemenus.requirement;

import com.extendedclip.deluxemenus.menu.MenuHolder;

import org.bukkit.inventory.ItemStack;

public class HasItemRequirement extends Requirement {
   private final ItemStack item;
   private final boolean invert;

   public HasItemRequirement(ItemStack item, boolean invert) {
      this.item = item;
      this.invert = invert;
   }

   @Override
   public boolean evaluate(MenuHolder holder) {
      if (this.invert) {
         return !holder.getViewer().getInventory().containsAtLeast(this.item, this.item.getAmount());
      }
      return holder.getViewer().getInventory().containsAtLeast(this.item, this.item.getAmount());
   }
}
