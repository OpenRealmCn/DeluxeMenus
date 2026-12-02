package com.extendedclip.deluxemenus.persistentmeta;

import com.extendedclip.deluxemenus.DeluxeMenus;
import java.util.Arrays;
import org.bukkit.NamespacedKey;


import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

public class PersistentMetaHandler {
   public PersistentDataType getSupportedType(String name) {
      switch (name) {
         case "DOUBLE":
            return PersistentDataType.DOUBLE;
         case "INTEGER":
         case "LONG":
            return PersistentDataType.LONG;
         case "STRING":
         case "BOOLEAN":
            return PersistentDataType.STRING;
         default:
            return null;
      }
   }

   private NamespacedKey getKey(String key) {
      NamespacedKey nsk = null;
      if (key.contains(":")) {
         nsk = new NamespacedKey(key.split(":")[0], key.split(":")[1]);
      } else {
         nsk = new NamespacedKey(DeluxeMenus.getInstance(), key);
      }

      return nsk;
   }

   public String getMeta(Player player, String key, String typeName, String def) {
      if (key == null) {
         return def;
      }

      NamespacedKey namespacedKey = this.getKey(key);
      if (namespacedKey == null) {
         return def;
      }

      PersistentDataType type = this.getSupportedType(typeName);
      return type == null ? def : String.valueOf(player.getPersistentDataContainer().getOrDefault(namespacedKey, type, def));
   }

   public boolean setMeta(Player player, String input) {
      String[] args = input.split(" ");
      if (args.length < 4) {
         return false;
      }

      PersistentMetaHandler.DataAction action = PersistentMetaHandler.DataAction.from(args[0]);
      if (action == null) {
         return false;
      }

      PersistentDataType persistentDataType = this.getSupportedType(args[2]);
      if (persistentDataType == null) {
         return false;
      }

      NamespacedKey nsk = this.getKey(args[1]);
      if (nsk == null) {
         return false;
      }

      String value = String.join(" ", Arrays.asList(args).subList(3, args.length));
      if (value.toString().equalsIgnoreCase("null")) {
         player.getPersistentDataContainer().remove(nsk);
         return true;
      }

      switch (action) {
         case SET:
            if (persistentDataType == PersistentDataType.STRING) {
               player.getPersistentDataContainer().set(nsk, persistentDataType, value);
            } else if (persistentDataType == PersistentDataType.DOUBLE) {
               player.getPersistentDataContainer().set(nsk, persistentDataType, Double.parseDouble(value));
            } else {
               if (persistentDataType != PersistentDataType.LONG) {
                  return false;
               }

               player.getPersistentDataContainer().set(nsk, persistentDataType, Long.parseLong(value));
            }

            return true;
         case REMOVE:
            player.getPersistentDataContainer().remove(nsk);
            return true;
         case SWITCH:
            boolean isTrue = ((String)player.getPersistentDataContainer().getOrDefault(nsk, persistentDataType, value.toString())).equalsIgnoreCase("TRUE");
            player.getPersistentDataContainer().set(nsk, persistentDataType, String.valueOf(!isTrue));
            return true;
         case ADD:
            if (persistentDataType == PersistentDataType.STRING) {
               return false;
            } else {
               Object current = player.getPersistentDataContainer().getOrDefault(nsk, persistentDataType, 0);
               if (persistentDataType == PersistentDataType.DOUBLE) {
                  double toAdd = Double.parseDouble(current.toString()) + Double.parseDouble(value);
                  player.getPersistentDataContainer().set(nsk, persistentDataType, toAdd);
                  return true;
               }

               long lToAdd = Long.parseLong(current.toString()) + Long.parseLong(value);
               player.getPersistentDataContainer().set(nsk, persistentDataType, lToAdd);
               return true;
            }
         case SUBTRACT:
            if (persistentDataType == PersistentDataType.STRING) {
               return false;
            } else {
               Object sCurrent = player.getPersistentDataContainer().getOrDefault(nsk, persistentDataType, 0);
               if (persistentDataType == PersistentDataType.DOUBLE) {
                  double toSet = (Double)sCurrent - Double.parseDouble(value);
                  player.getPersistentDataContainer().set(nsk, persistentDataType, toSet);
                  return true;
               } else {
                  long lToSub = Long.parseLong(sCurrent.toString()) - Long.parseLong(value);
                  player.getPersistentDataContainer().set(nsk, persistentDataType, lToSub);
               }
            }
         default:
            return true;
      }
   }

   public enum DataAction {
      SET,
      REMOVE,
      ADD,
      SUBTRACT,
      SWITCH;

      public static PersistentMetaHandler.DataAction from(String string) {
         for (PersistentMetaHandler.DataAction type : values()) {
            if (string.equalsIgnoreCase(type.name())) {
               return type;
            }
         }

         return null;
      }
   }
}