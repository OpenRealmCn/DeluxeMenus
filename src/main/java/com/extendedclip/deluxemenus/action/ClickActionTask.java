package com.extendedclip.deluxemenus.action;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.Menu;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import com.extendedclip.deluxemenus.utils.StringUtils;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class ClickActionTask extends BukkitRunnable {
   private final String name;
   private final ActionType actionType;
   private final String executable;

   public ClickActionTask(String name, ActionType actionType, String executable) {
      this.name = name;
      this.actionType = actionType;
      this.executable = executable;
   }

   public void run() {
      Player player = Bukkit.getServer().getPlayerExact(this.name);
      if (player == null) {
         return;
      }

      switch (this.actionType) {
            case META:
               if (!DeluxeMenus.getInstance().getNms().hasPersistentMetaAPI() || DeluxeMenus.getInstance().getPersistentMetaHandler() == null) {
                  return;
               }

               DeluxeMenus.getInstance().getPersistentMetaHandler().setMeta(player, this.executable);
               break;
            case PLAYER:
               player.chat("/" + this.executable);
               break;
            case CHAT:
               player.chat(this.executable);
               break;
            case CONSOLE:
               Bukkit.dispatchCommand(Bukkit.getConsoleSender(), this.executable);
               break;
            case MESSAGE:
               player.sendMessage(StringUtils.color(this.executable));
               break;
            case PLAYER_COMMAND_EVENT:
               Bukkit.getPluginManager().callEvent(new PlayerCommandPreprocessEvent(player, "/" + this.executable));
               break;
            case CLOSE:
               Menu.closeMenu(player, true, false);
               break;
            case OPEN_GUI_MENU:
            case OPEN_MENU:
               Menu m = Menu.getMenu(this.executable);
               if (m != null) {
                  if (Menu.getMenuHolder(player) != null) {
                     m.openMenu(player, Menu.getMenuHolder(player).getTypedArgs());
                  } else {
                     m.openMenu(player);
                  }
               }
               break;
            case CONNECT:
               DeluxeMenus.getInstance().connect(player, this.executable);
               break;
            case JSON_MESSAGE:
               if (DeluxeMenus.getInstance().getNms() != null && DeluxeMenus.getInstance().getNms().getAccessor() != null) {
                  DeluxeMenus.getInstance().getNms().getAccessor().sendJson(player, this.executable);
               }
               break;
            case REFRESH:
               MenuHolder holder = Menu.getMenuHolder(player);
               if (holder != null) {
                  holder.refreshMenu();
               }
               break;
            case TAKE_MONEY:
               if (DeluxeMenus.getInstance().getVault() != null && DeluxeMenus.getInstance().getVault().hooked()) {
                  try {
                     DeluxeMenus.getInstance().getVault().takeMoney(player, Double.parseDouble(this.executable));
                  } catch (Exception exc) {
                     DeluxeMenus.getInstance().getLogger().warning("amount for take money requirement: " + this.executable + ", is not a valid number!");
                  }
               }
               break;
            case GIVE_MONEY:
               if (DeluxeMenus.getInstance().getVault() != null && DeluxeMenus.getInstance().getVault().hooked()) {
                  try {
                     DeluxeMenus.getInstance().getVault().giveMoney(player, Double.parseDouble(this.executable));
                  } catch (Exception exc) {
                     DeluxeMenus.getInstance().getLogger().warning("amount for give money requirement: " + this.executable + ", is not a valid number!");
                  }
               }
               break;
            case BROADCAST_SOUND:
            case PLAY_SOUND:
               Sound sound = null;
               int volume = 1;
               int pitch = 1;
               if (this.executable.contains(" ")) {
                  String[] parts = this.executable.split(" ");

                  try {
                     sound = Sound.valueOf(parts[0]);
                  } catch (Exception exc) {
                     return;
                  }

                  if (parts.length >= 2) {
                     if (parts.length == 3) {
                        try {
                           pitch = Integer.parseInt(parts[2]);
                        } catch (NumberFormatException ex) {
                           if (DeluxeMenus.isDebug()) {
                              ex.printStackTrace();
                           }
                        }
                     }

                     try {
                        volume = Integer.parseInt(parts[1]);
                     } catch (NumberFormatException ex) {
                        if (DeluxeMenus.isDebug()) {
                           ex.printStackTrace();
                        }
                     }
                  }
               } else {
                  try {
                     sound = Sound.valueOf(this.executable);
                  } catch (Exception ex) {
                     if (DeluxeMenus.isDebug()) {
                        ex.printStackTrace();
                     }
                  }
               }

               if (sound == null) {
                  return;
               }

               if (this.actionType == ActionType.BROADCAST_SOUND) {
                  player.getWorld().playSound(player.getLocation(), sound, volume, pitch);
               } else {
                  player.playSound(player.getLocation(), sound, volume, pitch);
               }
               break;
                  default:
                     break;
         }
      }
}
