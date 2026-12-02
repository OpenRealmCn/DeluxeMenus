package com.extendedclip.deluxemenus.utils;

import org.bukkit.Bukkit;
import org.bukkit.Location;

public class LocationUtils {
   public static String serializeLocation(Location loc) {
      return loc.getWorld().getName() + "," + loc.getX() + "," + loc.getY() + "," + loc.getZ();
   }

   public static Location deserializeLocation(String loc) {
      if (loc != null && loc.contains(",")) {
         String[] data = loc.split(",");
         return data.length != 4
            ? null
            : new Location(Bukkit.getServer().getWorld(data[0]), Double.parseDouble(data[1]), Double.parseDouble(data[2]), Double.parseDouble(data[3]));
      } else {
         return null;
      }
   }
}
