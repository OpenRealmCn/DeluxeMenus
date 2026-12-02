package com.extendedclip.deluxemenus.menu;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.action.ClickHandler;
import com.extendedclip.deluxemenus.requirement.RequirementList;
import com.extendedclip.deluxemenus.utils.StringUtils;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import me.clip.placeholderapi.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class Menu extends Command {
   private static final Map<String, Menu> menus = new HashMap<>();
   private static final Set<MenuHolder> holders = new HashSet<>();
   private InventoryType type;
   private List<String> menuCommands;
   private final String menuName;
   private final String menuTitle;
   private final int size;
   private final Map<Integer, TreeMap<Integer, MenuItem>> items;
   private int updateInterval;
   private RequirementList openRequirements;
   private ClickHandler openHandler;
   private ClickHandler closeHandler;
   private boolean registersCommand;
   private static CommandMap commandMap = null;
   private List<String> args;
   private String argUsageMessage;

   public Menu(
      String menuName,
      String menuTitle,
      Map<Integer, TreeMap<Integer, MenuItem>> items,
      int size,
      List<String> menuCommands,
      boolean registerCommand,
      List<String> args
   ) {
      super(menuCommands.get(0));
      this.menuName = menuName;
      this.menuTitle = StringUtils.color(menuTitle);
      this.items = items;
      this.size = size;
      this.menuCommands = menuCommands;
      this.registersCommand = registerCommand;
      this.args = args;
      if (registerCommand) {
         if (menuCommands.size() > 1) {
            this.setAliases(menuCommands.subList(1, menuCommands.size()));
         }

         this.addCommand();
      }

      menus.put(this.menuName, this);
   }

   public Menu(String menuName, String menuTitle, Map<Integer, TreeMap<Integer, MenuItem>> items, int size) {
      super(menuName);
      this.menuName = menuName;
      this.menuTitle = StringUtils.color(menuTitle);
      this.items = items;
      this.size = size;
      menus.put(this.menuName, this);
   }

   private void addCommand() {
      if (commandMap == null) {
         try {
            Field f = Bukkit.getServer().getClass().getDeclaredField("commandMap");
            f.setAccessible(true);
            commandMap = (CommandMap)f.get(Bukkit.getServer());
         } catch (Exception e) {
            e.printStackTrace();
            return;
         }
      }

      boolean registered = commandMap.register("DeluxeMenus", this);
      if (registered) {
         DeluxeMenus.getInstance().getLogger().info("Registered command: " + this.getName() + " for menu: " + this.getMenuName());
      }
   }

   private void removeCommand() {
      if (commandMap != null && this.registersCommand()) {
         try {
            Field cMap = Bukkit.getServer().getClass().getDeclaredField("commandMap");
            cMap.setAccessible(true);
            Field knownCommands = SimpleCommandMap.class.getDeclaredField("knownCommands");
            knownCommands.setAccessible(true);
            ((Map)knownCommands.get((SimpleCommandMap)cMap.get(Bukkit.getServer()))).remove(this.getName());
            boolean unregistered = this.unregister((CommandMap)cMap.get(Bukkit.getServer()));
            this.unregister(commandMap);
            String msg = unregistered ? "Successfully unregistered command: " + this.getName() : "Failed to register command: " + this.getName();
            DeluxeMenus.getInstance().getLogger().info(msg);
         } catch (Exception ex) {
            ex.printStackTrace();
         }
      }
   }

   public boolean execute(CommandSender sender, String commandLabel, String[] typedArgs) {
      if (!(sender instanceof Player)) {
         Msg.msg(sender, new String[]{"Menus can only be opened by players!"});
         return true;
      }

      Map<String, String> argMap = null;
      if (this.args != null) {
         if (typedArgs.length < this.args.size()) {
            if (this.argUsageMessage != null) {
               Msg.msg(sender, new String[]{this.argUsageMessage});
            }

            return true;
         }

         argMap = new HashMap<>();
         int index = 0;

         for (String arg : this.args) {
            if (index + 1 == this.args.size()) {
               String last = String.join(" ", Arrays.asList(typedArgs).subList(index, typedArgs.length));
               argMap.put(arg, last);
            } else {
               argMap.put(arg, typedArgs[index]);
            }

            index++;
         }
      }

      Player player = (Player)sender;
      this.openMenu(player, argMap);
      return true;
   }

   public static void unload() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (inMenu(p)) {
            closeMenu(p, true);
         }
      }

      for (Menu menu : getAllMenus()) {
         menu.removeCommand();
      }

      menus.clear();
      holders.clear();
   }

   public static void unloadForShutdown() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         if (inMenu(player)) {
            closeMenuForShutdown(player);
         }
      }

      menus.clear();
   }

   private boolean hasOpenBypassPerm(Player viewer) {
      return viewer.isOp()
         || viewer.hasPermission("deluxemenus.openrequirement.bypass." + this.menuName)
         || viewer.hasPermission("deluxemenus.openrequirement.bypass.*");
   }

   private boolean handleOpenRequirements(MenuHolder holder) {
      if (this.openRequirements == null || this.openRequirements.getRequirements() == null) {
         return true;
      }

      if (holder.getViewer() != null && this.hasOpenBypassPerm(holder.getViewer())) {
         return true;
      }

      if (!this.openRequirements.evaluate(holder)) {
         if (this.openRequirements.getDenyHandler() != null) {
            this.openRequirements.getDenyHandler().onClick(holder);
         }

         return false;
      } else {
         return true;
      }
   }

   public void openMenu(Player viewer) {
      this.openMenu(viewer, null);
   }

   public void openMenu(Player viewer, Map<String, String> args) {
      if (this.menuTitle != null && this.items != null && this.items.size() > 0) {
         MenuHolder holder = new MenuHolder(viewer);
         holder.setTypedArgs(args);
         if (this.handleOpenRequirements(holder)) {
            Bukkit.getScheduler()
               .runTaskAsynchronously(
                  DeluxeMenus.getInstance(),
                  () -> {
                     Set<MenuItem> activeItems = new HashSet<>();

                     for (Entry<Integer, TreeMap<Integer, MenuItem>> entry : this.items.entrySet()) {
                        for (MenuItem item : entry.getValue().values()) {
                           if (!item.hasViewRequirement()) {
                              activeItems.add(item);
                              break;
                           }

                           if (item.getViewRequirements().evaluate(holder)) {
                              activeItems.add(item);
                              break;
                           }
                        }
                     }

                     if (!activeItems.isEmpty()) {
                        holder.setMenuName(this.menuName);
                        holder.setActiveItems(activeItems);
                        if (this.openHandler != null) {
                           this.openHandler.onClick(holder);
                        }

                        String title = holder.setPlaceholders(this.menuTitle);
                        Inventory inventory;
                        if (this.type != null) {
                           inventory = Bukkit.createInventory(holder, this.type, title);
                        } else {
                           inventory = Bukkit.createInventory(holder, this.size, title);
                        }

                        holder.setInventory(inventory);
                        boolean update = false;

                        for (MenuItem item : activeItems) {
                           ItemStack iStack = item.getItemStack(holder);
                           if (iStack != null) {
                              if (DeluxeMenus.getInstance().getNms().isAvailable()) {
                                 iStack = DeluxeMenus.getInstance().getNms().getAccessor().setTag(iStack, "DM");
                              }

                              int slot = item.getSlot();
                              if (slot >= this.size) {
                                 DeluxeMenus.getInstance()
                                    .getLogger()
                                    .warning("Item set to slot " + slot + " for menu: " + this.menuName + " exceeds the inventory size!");
                                 DeluxeMenus.getInstance().getLogger().warning("This item will not be added to the menu!");
                              } else {
                                 if (item.updatePlaceholders()) {
                                    update = true;
                                 }

                                 inventory.setItem(item.getSlot(), iStack);
                              }
                           }
                        }

                        boolean updatePlaceholders = update;
                        Bukkit.getScheduler().runTask(DeluxeMenus.getInstance(), () -> {
                           if (inMenu(holder.getViewer())) {
                              closeMenu(holder.getViewer(), false);
                           }

                           viewer.openInventory(inventory);
                           holders.add(holder);
                           if (updatePlaceholders) {
                              holder.startUpdatePlaceholdersTask();
                           }
                        });
                     }
                  }
               );
         }
      }
   }

   public String getMenuTitle() {
      return this.menuTitle;
   }

   public String getMenuName() {
      return this.menuName;
   }

   public List<String> getMenuCommands() {
      return this.menuCommands;
   }

   public Map<Integer, TreeMap<Integer, MenuItem>> getMenuItems() {
      return this.items;
   }

   public int getSize() {
      return this.size;
   }

   public int getUpdateInterval() {
      return this.updateInterval >= 1 ? this.updateInterval : 10;
   }

   public void setUpdateInterval(int updateInterval) {
      this.updateInterval = updateInterval;
   }

   public String getMenuCommandUsed(String command) {
      if (this.getMenuCommands() == null) {
         return null;
      }

      for (String c : this.getMenuCommands()) {
         if (command.equalsIgnoreCase(c)) {
            return c;
         }
      }

      return null;
   }

   public static int getLoadedMenuSize() {
      return menus.size();
   }

   public static Menu getMenu(Player p) {
      return getOpenMenu(p);
   }

   public static Collection<Menu> getAllMenus() {
      return !menus.isEmpty() ? menus.values() : null;
   }

   public static Menu getMenu(String menuName) {
      for (Entry<String, Menu> e : menus.entrySet()) {
         if (e.getKey().equalsIgnoreCase(menuName)) {
            return e.getValue();
         }
      }

      return null;
   }

   public static Menu getMenuByCommand(String command) {
      for (Menu m : menus.values()) {
         if (m.getMenuCommandUsed(command) != null) {
            return m;
         }
      }

      return null;
   }

   public static boolean isMenuCommand(String command) {
      return getMenuByCommand(command) != null;
   }

   public static boolean inMenu(Player p) {
      return holders.stream().anyMatch(h -> h.getViewerName().equals(p.getName()));
   }

   public static MenuHolder getMenuHolder(Player p) {
      return holders.stream().filter(h -> h.getViewerName().equals(p.getName())).findFirst().orElse(null);
   }

   public static Menu getOpenMenu(Player p) {
      MenuHolder h = getMenuHolder(p);
      return h == null ? null : h.getMenu();
   }

   public static void cleanInventory(Player p) {
      if (p != null) {
         if (DeluxeMenus.getInstance().getNms().isAvailable()) {
            for (ItemStack i : p.getInventory().getContents()) {
               if (i != null && DeluxeMenus.getInstance().getNms().getAccessor().hasTag(i, "DM")) {
                  p.getInventory().remove(i);
               }
            }
         }

         p.updateInventory();
      }
   }

   public static void closeMenu(Player p, boolean close, boolean executeCloseActions) {
      MenuHolder holder = getMenuHolder(p);
      if (holder != null) {
         holder.stopPlaceholderUpdate();
         if (executeCloseActions && holder.getMenu().getCloseHandler() != null) {
            holder.getMenu().getCloseHandler().onClick(holder);
         }

         if (close) {
            Bukkit.getScheduler().runTask(DeluxeMenus.getInstance(), () -> {
               p.closeInventory();
               cleanInventory(p);
            });
         }

         holders.remove(holder);
      }
   }

   public static void closeMenuForShutdown(Player p) {
      MenuHolder holder = getMenuHolder(p);
      if (holder != null) {
         holder.stopPlaceholderUpdate();
         p.closeInventory();
         cleanInventory(p);
      }
   }

   public static void closeMenu(Player p, boolean close) {
      closeMenu(p, close, false);
   }

   public RequirementList getOpenRequirements() {
      return this.openRequirements;
   }

   public void setOpenRequirements(RequirementList openRequirements) {
      this.openRequirements = openRequirements;
   }

   public InventoryType getInventoryType() {
      return this.type;
   }

   public void setInventoryType(InventoryType type) {
      this.type = type;
   }

   public ClickHandler getOpenHandler() {
      return this.openHandler;
   }

   public void setOpenHandler(ClickHandler openHandler) {
      this.openHandler = openHandler;
   }

   public ClickHandler getCloseHandler() {
      return this.closeHandler;
   }

   public void setCloseHandler(ClickHandler closeHandler) {
      this.closeHandler = closeHandler;
   }

   public boolean registersCommand() {
      return this.registersCommand;
   }

   public String getArgUsageMessage() {
      return this.argUsageMessage;
   }

   public void setArgUsageMessage(String argUsageMessage) {
      this.argUsageMessage = argUsageMessage;
   }
}
