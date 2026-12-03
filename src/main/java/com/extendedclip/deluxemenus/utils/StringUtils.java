package com.extendedclip.deluxemenus.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.md_5.bungee.api.ChatColor;


public class StringUtils {

   private static final Pattern HEX_PATTERN = Pattern.compile("&(#[a-f0-9]{6})", 2);
   public static String color(String input) {
      // Hex codes are translated only where BungeeCord provides ChatColor.of.
      // On older versions the same codes are stripped instead, so a menu never
      // renders a raw &#rrggbb to a player.
      Matcher m = HEX_PATTERN.matcher(input);
      try {
         ChatColor.class.getDeclaredMethod("of", String.class);
         while (m.find()) {
            input = input.replace(m.group(), ChatColor.of(m.group(1)).toString());
         }
      } catch (Exception e) {
         while (m.find()) {
            input = input.replace(m.group(), "");
         }
      }

      return ChatColor.translateAlternateColorCodes('&', input);
   }
}
