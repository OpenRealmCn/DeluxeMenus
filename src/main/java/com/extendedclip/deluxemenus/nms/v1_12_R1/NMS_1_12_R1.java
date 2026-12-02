package com.extendedclip.deluxemenus.nms.v1_12_R1;

import com.extendedclip.deluxemenus.nms.NmsAccessor;
import net.minecraft.server.v1_12_R1.IChatBaseComponent;
import net.minecraft.server.v1_12_R1.NBTTagByte;
import net.minecraft.server.v1_12_R1.NBTTagCompound;
import net.minecraft.server.v1_12_R1.NBTTagInt;
import net.minecraft.server.v1_12_R1.NBTTagString;
import net.minecraft.server.v1_12_R1.PacketPlayOutChat;
import net.minecraft.server.v1_12_R1.IChatBaseComponent.ChatSerializer;
import org.bukkit.ChatColor;
import org.bukkit.craftbukkit.v1_12_R1.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_12_R1.inventory.CraftItemStack;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class NMS_1_12_R1 implements NmsAccessor {
   @Override
   public void sendJson(Player p, String json) {
      try {
         IChatBaseComponent icbc = ChatSerializer.a(ChatColor.translateAlternateColorCodes('&', json));
         PacketPlayOutChat chat = new PacketPlayOutChat(icbc);
         ((CraftPlayer)p).getHandle().playerConnection.sendPacket(chat);
      } catch (Exception e) {
         System.out.println("[DeluxeMenus] There was an error sending the following JSON to: " + p != null ? p.getName() : "unknown player");
         System.out.println("[DeluxeMenus] Message: " + json != null ? json : "null");
         System.out.println("[DeluxeMenus] Reason: " + e.getMessage() != null ? e.getMessage() : "unknown error");
      }
   }

   @Override
   public boolean hasTag(ItemStack i, String key) {
      if (i != null && key != null) {
         try {
            net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
            return s.hasTag() && s.getTag().hasKey(key);
         } catch (Exception ex) {
            return false;
         }
      } else {
         return false;
      }
   }

   @Override
   public boolean removeTag(ItemStack i, String key) {
      if (i != null && key != null) {
         try {
            net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
            if (s.hasTag() && s.getTag().hasKey(key)) {
               s.getTag().remove(key);
               return true;
            } else {
               return false;
            }
         } catch (Exception ex) {
            return false;
         }
      } else {
         return false;
      }
   }

   @Override
   public ItemStack setTag(ItemStack i, String key) {
      if (i != null && key != null) {
         try {
            net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
            NBTTagCompound tag = s.hasTag() ? (s.getTag() == null ? new NBTTagCompound() : s.getTag()) : new NBTTagCompound();
            tag.set(key, new NBTTagByte((byte)1));
            s.setTag(tag);
            return CraftItemStack.asBukkitCopy(s);
         } catch (Exception ex) {
            return i;
         }
      } else {
         return i;
      }
   }

   @Override
   public ItemStack setTag(ItemStack i, String key, String value) {
      if (i != null && key != null) {
         try {
            net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
            NBTTagCompound tag = s.hasTag() ? (s.getTag() == null ? new NBTTagCompound() : s.getTag()) : new NBTTagCompound();
            tag.set(key, new NBTTagString(value));
            s.setTag(tag);
            return CraftItemStack.asBukkitCopy(s);
         } catch (Exception ex) {
            return i;
         }
      } else {
         return i;
      }
   }

   @Override
   public ItemStack setTag(ItemStack i, String key, Integer value) {
      if (i != null && key != null) {
         try {
            net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
            NBTTagCompound tag = s.hasTag() ? (s.getTag() == null ? new NBTTagCompound() : s.getTag()) : new NBTTagCompound();
            tag.set(key, new NBTTagInt(value));
            s.setTag(tag);
            return CraftItemStack.asBukkitCopy(s);
         } catch (Exception ex) {
            return i;
         }
      } else {
         return i;
      }
   }

   @Override
   public ItemStack setEggType(ItemStack i, EntityType e) {
      if (i != null && e != null) {
         try {
            net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
            NBTTagCompound id = new NBTTagCompound();
            id.setString("id", e.name());
            NBTTagCompound tag = s.hasTag() ? (s.getTag() == null ? new NBTTagCompound() : s.getTag()) : new NBTTagCompound();
            tag.set("EntityTag", id);
            s.setTag(tag);
            return CraftItemStack.asBukkitCopy(s);
         } catch (Exception ex) {
            return i;
         }
      } else {
         return i;
      }
   }

   @Override
   public String getTags(ItemStack i) {
      net.minecraft.server.v1_12_R1.ItemStack s = CraftItemStack.asNMSCopy(i);
      return s.getTag().toString();
   }
}
