package com.extendedclip.deluxemenus.utils;

import com.extendedclip.deluxemenus.DeluxeMenus;
import java.util.Arrays;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class Expansion extends PlaceholderExpansion {
   private DeluxeMenus plugin;

   public Expansion(DeluxeMenus instance) {
      this.plugin = instance;
   }

   public boolean persist() {
      return true;
   }

   public String getIdentifier() {
      return this.plugin.getName().toLowerCase();
   }

   public String getAuthor() {
      return this.plugin.getDescription().getAuthors().toString();
   }

   public String getVersion() {
      return this.plugin.getDescription().getVersion();
   }

   public String onRequest(OfflinePlayer offlinePlayer, String identifier) {
      if (offlinePlayer == null || !offlinePlayer.isOnline()) {
         return null;
      }

      if (identifier.startsWith("meta_")) {
         if (!this.plugin.getNms().hasPersistentMetaAPI()) {
            return null;
         }

         identifier = PlaceholderAPI.setBracketPlaceholders(offlinePlayer, identifier);
         identifier = identifier.replace("meta_", "");
         if (!identifier.contains("_")) {
            return null;
         }

         String[] parts = identifier.split("_");
         if (parts.length < 3) {
            return null;
         }

         String defaultVal = String.join(" ", Arrays.asList(parts).subList(2, parts.length));
         return String.valueOf(this.plugin.getPersistentMetaHandler().getMeta((Player)offlinePlayer, parts[0], parts[1], defaultVal));
      }

      return null;
   }
}
