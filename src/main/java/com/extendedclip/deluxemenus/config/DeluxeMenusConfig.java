package com.extendedclip.deluxemenus.config;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.action.ActionType;
import com.extendedclip.deluxemenus.action.ClickAction;
import com.extendedclip.deluxemenus.action.ClickActionTask;
import com.extendedclip.deluxemenus.action.ClickHandler;
import com.extendedclip.deluxemenus.menu.Menu;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import com.extendedclip.deluxemenus.menu.MenuItem;
import com.extendedclip.deluxemenus.requirement.HasItemRequirement;
import com.extendedclip.deluxemenus.requirement.HasMetaRequirement;
import com.extendedclip.deluxemenus.requirement.HasMoneyRequirement;
import com.extendedclip.deluxemenus.requirement.HasPermissionRequirement;
import com.extendedclip.deluxemenus.requirement.InputResultRequirement;
import com.extendedclip.deluxemenus.requirement.IsNearRequirement;
import com.extendedclip.deluxemenus.requirement.JavascriptRequirement;
import com.extendedclip.deluxemenus.requirement.RegexMatchesRequirement;
import com.extendedclip.deluxemenus.requirement.Requirement;
import com.extendedclip.deluxemenus.requirement.RequirementList;
import com.extendedclip.deluxemenus.requirement.RequirementType;
import com.extendedclip.deluxemenus.utils.LocationUtils;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class DeluxeMenusConfig {
   public static final java.util.regex.Pattern DELAY_MATCHER = java.util.regex.Pattern.compile("([<])([delay=]+)([^<>]+)([>])");
   public static final java.util.regex.Pattern CHANCE_MATCHER = java.util.regex.Pattern.compile("([<])([chance=]+)([^<>]+)([>])");
   public static final java.util.regex.Pattern PLACEHOLDER_PATTERN = java.util.regex.Pattern.compile("%((?<identifier>[a-zA-Z0-9]+)_)(?<parameters>[^%]+)%");
   private final File menuDirectory;
   private final DeluxeMenus plugin;
   private final List<String> exampleMenus = Arrays.asList("basics_menu", "advanced_menu", "requirements_menu");

   public DeluxeMenusConfig(DeluxeMenus plugin) {
      this.plugin = plugin;
      this.menuDirectory = new File(this.plugin.getDataFolder() + File.separator + "gui_menus");

      try {
         if (!this.menuDirectory.exists()) {
            this.menuDirectory.mkdirs();
            this.plugin.getLogger().warning("Directory did not exist for loading menus from individual files!");
            this.plugin.getLogger().info("Creating directory: plugins" + File.separator + "DeluxeMenus" + File.separator + "gui_menus");
         }
      } catch (SecurityException e) {
         this.plugin.getLogger().severe("Could not create directory: plugins" + File.separator + "DeluxeMenus" + File.separator + "gui_menus");
      }
   }

   public static boolean containsPlaceholders(String text) {
      return PLACEHOLDER_PATTERN.matcher(text).find();
   }

   public boolean loadDefConfig() {
      if (this.checkConfig(null, "config.yml", true) == null) {
         return false;
      }

      FileConfiguration c = this.plugin.getConfig();
      c.options()
         .header(
            "DeluxeMenus "
               + this.plugin.getDescription().getVersion()
               + " main configuration file\n\nA full wiki on how to use this plugin can be found at:\nhttps://github.com/help-chat/DeluxeMenus/wiki\n"
         );
      c.addDefault("debug", false);
      c.addDefault("check_updates", true);
      c.options().copyDefaults(true);
      if (!c.contains("gui_menus")) {
         this.createMenuExamples(c);
      } else {
         this.plugin.saveConfig();
         this.plugin.reloadConfig();
      }

      return true;
   }

   private void createMenuExamples(FileConfiguration c) {
      for (String name : this.exampleMenus) {
         File menuFile = new File(this.menuDirectory.getPath(), name + ".yml");

         try {
            menuFile.createNewFile();
         } catch (IOException e) {
            e.printStackTrace();
            continue;
         }

         this.saveResourceToFile(name + ".yml", menuFile);
         c.set("gui_menus." + name + ".file", menuFile.getName());
      }

      this.plugin.saveConfig();
      this.plugin.reloadConfig();
   }

   private boolean saveResourceToFile(String resource, File file) {
      try {
         InputStream is = this.plugin.getResource(resource);
         byte[] buffer = new byte[is.available()];
         is.read(buffer);
         OutputStream os = new FileOutputStream(file);
         os.write(buffer);
         return true;
      } catch (NullPointerException | IOException ex) {
         ex.printStackTrace();
         this.plugin.getLogger().severe("Failed to save default settings for:" + file.getName() + " from resource:" + resource);
         return false;
      }
   }

   public FileConfiguration checkConfig(String folder, String fileName, boolean create) {
      File dir;
      if (folder != null) {
         dir = new File(this.plugin.getDataFolder() + File.separator + folder + File.separator);
      } else {
         dir = new File(this.plugin.getDataFolder() + File.separator);
      }

      try {
         if (!dir.exists()) {
            return null;
         }
      } catch (SecurityException e) {
         return null;
      }

      File configFile = new File(dir.getPath(), fileName);
      if (create) {
         try {
            configFile.createNewFile();
         } catch (IOException e) {
            e.printStackTrace();
            return null;
         }
      }

      if (!configFile.exists()) {
         return null;
      }

      return this.checkConfig(configFile);
   }

   private FileConfiguration checkConfig(File f) {
      FileConfiguration config = new YamlConfiguration();

      try {
         config.load(f);
         return config;
      } catch (IOException e) {
         e.printStackTrace();
         return null;
      } catch (InvalidConfigurationException e) {
         this.plugin.getLogger().warning("Detected invalid configuration in file: " + f.getName());
         e.printStackTrace();
         return null;
      }
   }

   public int loadGUIMenus() {
      if (this.checkConfig(null, "config.yml", false) == null) {
         return 0;
      }

      FileConfiguration c = this.plugin.getConfig();
      if (!c.contains("gui_menus")) {
         return 0;
      }

      if (!c.isConfigurationSection("gui_menus")) {
         return 0;
      }

      Set<String> keys = c.getConfigurationSection("gui_menus").getKeys(false);
      if (keys != null && !keys.isEmpty()) {
         for (String key : keys) {
            if (c.contains("gui_menus." + key + ".file")) {
               this.loadMenuFromFile(key);
            } else {
               this.loadMenu(c, key, true);
            }
         }

         return Menu.getLoadedMenuSize();
      } else {
         return 0;
      }
   }

   public boolean loadMenuFromFile(String menuName) {
      String fileName = this.plugin.getConfig().getString("gui_menus." + menuName + ".file");
      if (!fileName.endsWith(".yml")) {
         this.plugin.getLogger().warning("Filename specified for menu: " + menuName + " is not a .yml file!");
         this.plugin.getLogger().info("Make sure that the file name to load this menu from is specified as a .yml file!");
         this.plugin.getLogger().info("Skipping loading of menu: " + menuName);
         return false;
      }

      File f = new File(this.menuDirectory.getPath(), fileName);
      if (!f.exists()) {
         this.plugin.getLogger().warning(f.getName() + " does not exist!");

         try {
            f.createNewFile();
            if (!this.saveResourceToFile("default_menu.yml", f)) {
               this.plugin.getLogger().warning("Failed to create a default menu file for menu: " + menuName);
               this.plugin.getLogger().info("Skipping loading menu: " + menuName);
            }

            this.plugin.getLogger().info(f.getName() + " created! Add your menu options to this file and use /dm reload to load it!");
         } catch (IOException e) {
            this.plugin
               .getLogger()
               .severe("Could not create menu file: plugins" + File.separator + "DeluxeMenus" + File.separator + "gui_menus" + File.separator + fileName);
         }
      }

      FileConfiguration cfg = this.checkConfig(f);
      if (cfg == null) {
         this.plugin.getLogger().warning("Menu: " + menuName + " in file: " + fileName + " not loaded.");
      }

      if (cfg.getKeys(false) == null || cfg.getKeys(false).isEmpty()) {
         this.plugin.getLogger().info("Menu config: " + f.getName() + " is empty! Creating default config example...");
         this.saveResourceToFile("default_menu.yml", f);
         return false;
      }

      this.loadMenu(cfg, menuName, false);
      return Menu.getMenu(menuName) != null;
   }

   public void loadMenu(FileConfiguration c, String key, boolean mainConfig) {
      String pre = "gui_menus." + key + ".";
      if (!mainConfig) {
         pre = "";
      }

      if (!c.contains(pre + "menu_title")) {
         this.plugin.getLogger().warning("Menu title for menu: " + key + " is not present!");
         this.plugin.getLogger().warning("Skipping menu: " + key);
      } else {
         String title = null;
         if (c.isString(pre + "menu_title")) {
            title = c.getString(pre + "menu_title");
         } else if (c.isList(pre + "menu_title")) {
            title = (String)c.getStringList(pre + "menu_title").get(0);
         }

         if (title != null && !title.isEmpty()) {
            InventoryType type = null;
            if (c.contains(pre + "inventory_type")) {
               try {
                  type = InventoryType.valueOf(c.getString(pre + "inventory_type"));
               } catch (Exception ex) {
                  this.plugin.getLogger().warning("Inventory type for menu: " + key + " is invalid!");
                  this.plugin.getLogger().warning("Valid Inventory types: " + InventoryType.values().toString());
               }
            }

            if (c.isString(pre + "menu_title")) {
               title = c.getString(pre + "menu_title");
            } else if (c.isList(pre + "menu_title")) {
               title = (String)c.getStringList(pre + "menu_title").get(0);
            }

            List<String> openCommands = new ArrayList<>();
            if (c.contains(pre + "open_command")) {
               if (c.isString(pre + "open_command")) {
                  String cmd = c.getString(pre + "open_command");
                  if (cmd == null || cmd.isEmpty()) {
                     this.plugin.getLogger().warning("open_command specified for menu: " + key + " is empty!");
                     this.plugin.getLogger().warning("Skipping menu: " + key);
                     return;
                  }

                  if (Menu.isMenuCommand(cmd)) {
                     this.plugin.getLogger().warning("open_command specified for menu: " + key + " already exists for another menu!");
                     this.plugin.getLogger().warning("Skipping menu: " + key);
                     return;
                  }

                  openCommands.add(cmd.toLowerCase());
               } else if (c.isList(pre + "open_command")) {
                  List<String> cmds = c.getStringList(pre + "open_command");
                  if (cmds == null || cmds.isEmpty()) {
                     this.plugin.getLogger().warning("open_command list specified for menu: " + key + " is empty!");
                     this.plugin.getLogger().warning("Skipping menu: " + key);
                     return;
                  }

                  for (String cmd : cmds) {
                     if (Menu.isMenuCommand(cmd)) {
                        this.plugin.getLogger().warning("command: " + cmd + " specified for menu: " + key + " already exists for another menu!");
                        this.plugin.getLogger().warning("Skipping command: " + cmd + " in menu: " + key);
                     } else {
                        openCommands.add(cmd.toLowerCase());
                     }
                  }
               }
            }

            int size = 54;
            if (!c.contains(pre + "size")) {
               this.plugin.getLogger().warning("Menu size for menu: " + key + " is not present!");
               this.plugin.getLogger().warning("Using default size of 54");
            } else {
               size = c.getInt(pre + "size");
               if (size < 9) {
                  size = 54;
               }

               if (size > 54) {
                  size = 54;
               } else {
                  int remainder = size % 9;
                  if (remainder > 0) {
                     size++;
                  }

                  size = Math.min(size, 54);
               }
            }

            RequirementList orl = null;
            if (c.contains(pre + "open_requirement")) {
               orl = this.getRequirements(c, pre + "open_requirement");
            }

            Map<Integer, TreeMap<Integer, MenuItem>> items = this.loadMenuItems(c, key, mainConfig);
            if (items != null && !items.isEmpty()) {
               Menu menu;
               if (openCommands.isEmpty()) {
                  menu = new Menu(key, title, items, size);
               } else {
                  boolean registerCommand = c.getBoolean(pre + "register_command", false);
                  List<String> args = null;
                  if (c.contains(pre + "args") && c.isList(pre + "args")) {
                     args = c.getStringList(pre + "args");
                  }

                  menu = new Menu(key, title, items, size, openCommands, registerCommand, args);
                  menu.setArgUsageMessage(c.getString(pre + "args_usage_message", null));
               }

               if (type != null) {
                  menu.setInventoryType(type);
               }

               if (orl != null && orl.getRequirements() != null) {
                  menu.setOpenRequirements(orl);
               }

               if (c.contains(pre + "open_commands")) {
                  ClickHandler openHandler = this.getClickHandler(c, pre + "open_commands");
                  if (openHandler != null) {
                     menu.setOpenHandler(openHandler);
                  }
               }

               if (c.contains(pre + "close_commands")) {
                  ClickHandler closeHandler = this.getClickHandler(c, pre + "close_commands");
                  if (closeHandler != null) {
                     menu.setCloseHandler(closeHandler);
                  }
               }

               int updateInterval = 10;
               if (c.contains(pre + "update_interval")) {
                  int update = c.getInt(pre + "update_interval");
                  if (update >= 1) {
                     updateInterval = update;
                  }
               }

               menu.setUpdateInterval(updateInterval);
            } else {
               this.plugin.getLogger().warning("Failed to load menu items for menu: " + key);
               this.plugin.getLogger().warning("Skipping menu: " + key);
            }
         } else {
            this.plugin.getLogger().warning("Menu title for menu: " + key + " is invalid!");
            this.plugin.getLogger().warning("Skipping menu: " + key);
         }
      }
   }

   private Map<Integer, TreeMap<Integer, MenuItem>> loadMenuItems(FileConfiguration c, String name, boolean mainConfig) {
      String itemsPath = "gui_menus." + name + ".items";
      if (!mainConfig) {
         itemsPath = "items";
      }

      if (c.contains(itemsPath) && c.isConfigurationSection(itemsPath)) {
         Set<String> itemKeys = c.getConfigurationSection(itemsPath).getKeys(false);
         if (itemKeys != null && !itemKeys.isEmpty()) {
            Map<Integer, TreeMap<Integer, MenuItem>> menuItems = new HashMap<>();

            for (String key : itemKeys) {
               String currentPath = itemsPath + "." + key + ".";
               if (!c.contains(currentPath + "material")) {
                  this.plugin.getLogger().warning("Material for item: " + key + " in menu: " + name + " is not present!");
                  this.plugin.getLogger().warning("Skipping item: " + key);
               } else {
                  MenuItem menuItem = new MenuItem();
                  String mat = c.getString(currentPath + "material");
                  if (mat.startsWith("placeholder-")) {
                     String[] parts = mat.split("-");
                     if (parts.length < 2) {
                        this.plugin.getLogger().warning("Placeholder for material in item: " + key + " in menu " + name + " is not the valid format!");
                        this.plugin.getLogger().warning("Valid format: placeholder-<placeholder>");
                        this.plugin.getLogger().warning("Skipping item: " + key);
                        continue;
                     }

                     if (containsPlaceholders(parts[1])) {
                        menuItem.setPlaceholderMaterial(parts[1]);
                     }
                  } else if (mat.startsWith("heads-")) {
                     String[] parts = mat.split("-");
                     if (parts.length < 2) {
                        this.plugin.getLogger().warning("Heads head for item: " + key + " in menu: " + name + " is not the valid format!");
                        this.plugin.getLogger().warning("Valid format: heads-<headId>");
                        this.plugin.getLogger().warning("Skipping item: " + key);
                        continue;
                     }

                     menuItem.setHeadOwner(parts[1]);
                     menuItem.setIsHead(true);
                     menuItem.setIsHeadsHead(true);
                  } else if (mat.startsWith("hdb-")) {
                     String[] parts = mat.split("-");
                     if (parts.length != 2) {
                        this.plugin.getLogger().warning("HeadDatabase head for item: " + key + " in menu: " + name + " is not the valid format!");
                        this.plugin.getLogger().warning("Valid format: hdb-<headId>");
                        this.plugin.getLogger().warning("Skipping item: " + key);
                        continue;
                     }

                     menuItem.setHeadOwner(parts[1]);
                     menuItem.setIsHead(true);
                     menuItem.setHeadDbHead(true);
                  } else if (mat.startsWith("basehead-")) {
                     String[] parts = mat.split("-");
                     if (parts.length != 2) {
                        this.plugin.getLogger().warning("basehead for item: " + key + " in menu: " + name + " is not the valid format!");
                        this.plugin.getLogger().warning("Valid format: basehead-<base64>");
                        this.plugin.getLogger().warning("Skipping item: " + key);
                        continue;
                     }

                     menuItem.setHeadOwner(parts[1]);
                     menuItem.setIsHead(true);
                     menuItem.setBaseHead(true);
                  } else if (mat.startsWith("head")) {
                     String[] parts = mat.split("-");
                     if (!mat.contains("-") || parts.length != 2) {
                        this.plugin.getLogger().warning("Player head for item: " + key + " in menu: " + name + " is not the valid format!");
                        this.plugin.getLogger().warning("Valid format: head-<playername/%player_name%>");
                        this.plugin.getLogger().warning("Skipping item: " + key);
                        continue;
                     }

                     menuItem.setHeadOwner(parts[1]);
                     menuItem.setIsHead(true);
                  } else if (!mat.equalsIgnoreCase("main_hand") && !mat.equalsIgnoreCase("off_hand")) {
                     Material m = Material.getMaterial(mat.toUpperCase());
                     if (m == null) {
                        this.plugin.getLogger().warning("Material for item: " + key + " in menu: " + name + " is not a valid material name / id!");
                        this.plugin.getLogger().warning("Skipping item: " + key);
                        continue;
                     }

                     menuItem.setMaterial(m);
                  } else {
                     menuItem.setHandItem(mat);
                  }

                  menuItem.setSlot(c.getInt(currentPath + "slot", 0));
                  menuItem.setAmount(c.getInt(currentPath + "amount", 1));
                  menuItem.setDynamicAmount(c.getString(currentPath + "dynamic_amount", null));
                  menuItem.setDisplayName(c.getString(currentPath + "display_name"));
                  if (c.isList(currentPath + "lore")) {
                     menuItem.setLore(c.getStringList(currentPath + "lore"));
                  }

                  menuItem.setRGB(c.getString(currentPath + "rgb", null));
                  menuItem.setUnbreakable(c.getBoolean(currentPath + "unbreakable", false));
                  menuItem.setUpdatePlaceholders(c.getBoolean(currentPath + "update", false));
                  menuItem.setHideAttributes(c.getBoolean(currentPath + "hide_attributes", false));
                  menuItem.setHideUnbreakable(c.getBoolean(currentPath + "hide_unbreakable", false));
                  menuItem.setHideEnchants(c.getBoolean(currentPath + "hide_enchantments", false));
                  menuItem.setHidePotionEffects(c.getBoolean(currentPath + "hide_effects", false));
                  menuItem.setNbtString(c.getString(currentPath + "nbt_string", null));
                  menuItem.setNbtInt(c.getString(currentPath + "nbt_int", null));
                  menuItem.setPriority(c.getInt(currentPath + "priority", 1));
                  if (c.contains(currentPath + "data")) {
                     if (c.isInt(currentPath + "data")) {
                        menuItem.setData((short)c.getInt(currentPath + "data"));
                     } else {
                        String dataString = c.getString(currentPath + "data", "");
                        if (dataString.startsWith("placeholder-")) {
                           String[] parts = dataString.split("-");
                           if (parts.length < 2) {
                              this.plugin.getLogger().warning("Placeholder for data in item: " + key + " in menu " + name + " is not the valid format!");
                              this.plugin.getLogger().warning("Valid format: placeholder-<placeholder>");
                              this.plugin.getLogger().warning("Skipping item: " + key);
                              continue;
                           }

                           if (containsPlaceholders(parts[1])) {
                              menuItem.setPlaceholderData(parts[1]);
                           }
                        }
                     }
                  }

                  if (c.contains(currentPath + "banner_meta") && c.isList(currentPath + "banner_meta")) {
                     List<Pattern> bannerMeta = new ArrayList<>();

                     for (String e : c.getStringList(currentPath + "banner_meta")) {
                        try {
                           if (!e.contains(";")) {
                              this.plugin.getLogger().warning("banner meta for item: " + key + ", meta entry: " + e + " is invalid! Skipping this entry!");
                           } else {
                              String[] metaParts = e.split(";");
                              if (metaParts.length != 2) {
                                 this.plugin.getLogger().warning("banner meta for item: " + key + ", meta entry: " + e + " is invalid! Skipping this entry!");
                              } else {
                                 DyeColor color = DyeColor.valueOf(metaParts[0]);
                                 PatternType type = PatternType.valueOf(metaParts[1]);
                                 if (color != null && type != null) {
                                    bannerMeta.add(new Pattern(color, type));
                                 } else {
                                    this.plugin
                                       .getLogger()
                                       .warning(
                                          "banner meta DyeColor or PatternType for item: " + key + ", meta entry: " + e + " is invalid! Skipping this entry!"
                                       );
                                 }
                              }
                           }
                        } catch (Exception ex) {
                           this.plugin
                              .getLogger()
                              .warning("banner meta for item: " + key + ", meta entry: " + e + " is invalid! Skipping loading of this entry!");
                        }
                     }

                     if (!bannerMeta.isEmpty()) {
                        menuItem.setIsBanner(true);
                        menuItem.setBannerMeta(bannerMeta);
                        menuItem.setHidePotionEffects(true);
                     }
                  }

                  if (c.contains(currentPath + "potion_effects") && c.isList(currentPath + "potion_effects")) {
                     List<PotionEffect> potionEffects = new ArrayList<>();

                     for (String e : c.getStringList(currentPath + "potion_effects")) {
                        try {
                           if (!e.contains(";")) {
                              this.plugin.getLogger().warning("potion meta for item: " + key + ", meta entry: " + e + " is invalid! Skipping this entry!");
                           } else {
                              String[] metaParts = e.split(";");
                              if (metaParts.length != 3) {
                                 this.plugin.getLogger().warning("potion meta for item: " + key + ", meta entry: " + e + " is invalid! Skipping this entry!");
                              } else {
                                 PotionEffectType type = PotionEffectType.getByName(metaParts[0]);
                                 int duration = Integer.parseInt(metaParts[1]);
                                 int amplifier = Integer.parseInt(metaParts[2]);
                                 if (type == null) {
                                    this.plugin
                                       .getLogger()
                                       .warning("potion meta Type for item: " + key + ", meta entry: " + e + " is invalid! Skipping this entry!");
                                 } else {
                                    potionEffects.add(type.createEffect(duration, amplifier));
                                 }
                              }
                           }
                        } catch (Exception ex) {
                           this.plugin
                              .getLogger()
                              .warning("banner meta for item: " + key + ", meta entry: " + e + " is invalid! Skipping loading of this entry!");
                        }
                     }

                     if (!potionEffects.isEmpty()) {
                        menuItem.setPotion(true);
                        menuItem.setPotionEffects(potionEffects);
                     }
                  }

                  if (c.contains(currentPath + "enchantments")) {
                     List<String> enchantments = c.getStringList(currentPath + "enchantments");
                     if (enchantments != null && !enchantments.isEmpty()) {
                        Map<Enchantment, Integer> enchants = new HashMap<>();

                        for (String e : enchantments) {
                           if (e.contains(";")) {
                              String[] parts = e.split(";");
                              if (parts.length == 2) {
                                 Enchantment enc = Enchantment.getByName(parts[0].toUpperCase());
                                 int level = 1;
                                 if (enc != null) {
                                    try {
                                       level = Integer.parseInt(parts[1]);
                                    } catch (NumberFormatException ex) {
                                       this.plugin.getLogger().warning("Enchantment level is incorrect for item " + key + " in menu " + name + "!");
                                    }

                                    enchants.put(enc, level);
                                 } else {
                                    this.plugin
                                       .getLogger()
                                       .warning("Enchantment " + parts[0] + " for item " + key + " in menu " + name + " is not a valid enchantment name!");
                                 }
                              } else {
                                 this.plugin.getLogger().warning("Enchantment format is incorrect for item " + key + " in GUI " + name + "!");
                                 this.plugin.getLogger().warning("Correct format: - '<Enchantment name>;<level>");
                              }
                           } else {
                              this.plugin.getLogger().warning("Enchantment format is incorrect for item " + key + " in GUI " + name + "!");
                              this.plugin.getLogger().warning("Correct format: - '<Enchantment name>;<level>");
                           }
                        }

                        if (!enchants.isEmpty()) {
                           menuItem.setEnchantments(enchants);
                        }
                     }
                  }

                  if (c.contains(currentPath + "view_requirement")) {
                     menuItem.setViewRequirements(this.getRequirements(c, currentPath + "view_requirement"));
                  }

                  if (c.contains(currentPath + "click_commands")) {
                     menuItem.setClickHandler(this.getClickHandler(c, currentPath + "click_commands"));
                     if (c.contains(currentPath + "click_requirement")) {
                        menuItem.setClickRequirements(this.getRequirements(c, currentPath + "click_requirement"));
                     }
                  }

                  if (c.contains(currentPath + "left_click_commands")) {
                     menuItem.setLeftClickHandler(this.getClickHandler(c, currentPath + "left_click_commands"));
                     if (c.contains(currentPath + "left_click_requirement")) {
                        menuItem.setLeftClickRequirements(this.getRequirements(c, currentPath + "left_click_requirement"));
                     }
                  }

                  if (c.contains(currentPath + "right_click_commands")) {
                     menuItem.setRightClickHandler(this.getClickHandler(c, currentPath + "right_click_commands"));
                     if (c.contains(currentPath + "right_click_requirement")) {
                        menuItem.setRightClickRequirements(this.getRequirements(c, currentPath + "right_click_requirement"));
                     }
                  }

                  if (c.contains(currentPath + "shift_left_click_commands")) {
                     menuItem.setShiftLeftClickHandler(this.getClickHandler(c, currentPath + "shift_left_click_commands"));
                     if (c.contains(currentPath + "shift_left_click_requirement")) {
                        menuItem.setShiftLeftClickRequirements(this.getRequirements(c, currentPath + "shift_left_click_requirement"));
                     }
                  }

                  if (c.contains(currentPath + "shift_right_click_commands")) {
                     menuItem.setShiftRightClickHandler(this.getClickHandler(c, currentPath + "shift_right_click_commands"));
                     if (c.contains(currentPath + "shift_right_click_requirement")) {
                        menuItem.setShiftRightClickRequirements(this.getRequirements(c, currentPath + "shift_right_click_requirement"));
                     }
                  }

                  if (c.contains(currentPath + "middle_click_commands")) {
                     menuItem.setMiddleClickHandler(this.getClickHandler(c, currentPath + "middle_click_commands"));
                     if (c.contains(currentPath + "middle_click_requirement")) {
                        menuItem.setMiddleClickRequirements(this.getRequirements(c, currentPath + "middle_click_requirement"));
                     }
                  }

                  List<Integer> slots = new ArrayList<>();
                  if (c.contains(currentPath + "slots") && c.isList(currentPath + "slots")) {
                     for (String slot : c.getStringList(currentPath + "slots")) {
                        String[] values = slot.split("-", 2);
                        if (values.length == 2) {
                           for (int i = Integer.parseInt(values[0]); i <= Integer.parseInt(values[1]); i++) {
                              slots.add(i);
                           }
                        } else {
                           slots.add(Integer.parseInt(slot));
                        }
                     }
                  } else {
                     slots.add(c.getInt(currentPath + "slot", 0));
                  }

                  for (int slot : slots) {
                     TreeMap<Integer, MenuItem> slotPriorityMap;
                     if (menuItems.containsKey(slot) && menuItems.get(slot) != null) {
                        slotPriorityMap = menuItems.get(slot);
                     } else {
                        slotPriorityMap = new TreeMap<>();
                        menuItems.put(slot, slotPriorityMap);
                     }

                     MenuItem clone = menuItem.clone();
                     clone.setSlot(slot);
                     slotPriorityMap.put(menuItem.getPriority(), clone);
                  }
               }
            }

            return menuItems;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private RequirementList getRequirements(FileConfiguration c, String path) {
      this.d("requirement path: " + path);
      List<Requirement> requirements = new ArrayList<>();
      if (!c.contains(path + ".requirements")) {
         this.d("requirements list was not found");
         return null;
      }

      this.d("found requirements list");

      for (String key : c.getConfigurationSection(path + ".requirements").getKeys(false)) {
         this.d("requirement: " + key + " from requirements list");
         String rPath = path + ".requirements." + key;
         if (!c.contains(rPath + ".type")) {
            this.plugin.getLogger().warning("No type set for requirement: " + key + " for path: " + rPath);
         } else {
            RequirementType type = RequirementType.getType(c.getString(rPath + ".type"));
            if (type == null) {
               this.plugin.getLogger().warning("Requirement type at path: " + rPath + " is not a valid requirement type!");
            } else {
               this.d("Requirement type: " + type.name());
               Requirement req = null;
               boolean invert = false;
               switch (type) {
                  case HAS_ITEM:
                  case DOES_NOT_HAVE_ITEM:
                     ItemStack item = null;
                     if (c.contains(rPath + ".material")) {
                        try {
                           item = new ItemStack(Material.getMaterial(c.getString(rPath + ".material")));
                        } catch (Exception ex) {
                           this.plugin.getLogger().warning("has item requirement at path: " + rPath + " does not specify a valid Material name");
                           break;
                        }

                        if (c.contains(rPath + ".amount")) {
                           item.setAmount(c.getInt(rPath + ".amount"));
                           if (c.contains(rPath + ".data")) {
                              item.setDurability((short)c.getInt(rPath + ".data"));
                           }

                           ItemMeta meta = item.getItemMeta();
                           if (c.contains(rPath + ".name")) {
                              meta.setDisplayName(c.getString(rPath + ".name"));
                           }

                           if (c.contains(rPath + ".lore")) {
                              meta.setLore(c.getStringList(rPath + ".lore"));
                           }

                           item.setItemMeta(meta);
                           invert = type == RequirementType.DOES_NOT_HAVE_ITEM;
                           req = new HasItemRequirement(item, invert);
                        } else {
                           this.plugin.getLogger().warning("has item requirement at path: " + rPath + " does not contain an amount: entry");
                        }
                     } else {
                        this.plugin.getLogger().warning("has item requirement at path: " + rPath + " does not contain a material: entry");
                     }
                     break;
                  case HAS_PERMISSION:
                  case DOES_NOT_HAVE_PERMISSION:
                     if (c.contains(rPath + ".permission")) {
                        invert = type == RequirementType.DOES_NOT_HAVE_PERMISSION;
                        req = new HasPermissionRequirement(c.getString(rPath + ".permission"), invert);
                     } else {
                        this.plugin.getLogger().warning("has permission requirement at path: " + rPath + " does not contain a permission: entry");
                     }
                     break;
                  case JAVASCRIPT:
                     if (c.contains(rPath + ".expression")) {
                        req = new JavascriptRequirement(c.getString(rPath + ".expression"));
                     } else {
                        this.plugin.getLogger().warning("javascript requirement at path: " + rPath + " does not contain an expression: entry");
                     }
                     break;
                  case EQUAL_TO:
                  case GREATER_THAN:
                  case GREATER_THAN_EQUAL_TO:
                  case LESS_THAN:
                  case LESS_THAN_EQUAL_TO:
                  case STRING_CONTAINS:
                  case STRING_EQUALS:
                  case STRING_EQUALS_IGNORECASE:
                  case STRING_DOES_NOT_CONTAIN:
                  case STRING_DOES_NOT_EQUAL:
                  case STRING_DOES_NOT_EQUAL_IGNORECASE:
                     if (c.contains(rPath + ".input") && c.contains(rPath + ".output")) {
                        req = new InputResultRequirement(type, c.getString(rPath + ".input"), c.getString(rPath + ".output"));
                     } else {
                        this.plugin.getLogger().warning("requirement at path: " + rPath + " does not contain both input: and output: entries");
                     }
                     break;
                  case HAS_MONEY:
                  case DOES_NOT_HAVE_MONEY:
                     if (c.contains(rPath + ".amount")) {
                        invert = type == RequirementType.DOES_NOT_HAVE_MONEY;
                        req = new HasMoneyRequirement(c.getLong(rPath + ".amount"), invert, c.getString("placeholder", null));
                     } else {
                        this.plugin.getLogger().warning("requirement at path: " + rPath + " does not contain an amount: entry");
                     }
                     break;
                  case REGEX_MATCHES:
                  case REGEX_DOES_NOT_MATCH:
                     if (c.contains(rPath + ".input") && c.contains(rPath + ".regex")) {
                        java.util.regex.Pattern p = java.util.regex.Pattern.compile(c.getString(rPath + ".regex"));
                        invert = type == RequirementType.REGEX_DOES_NOT_MATCH;
                        req = new RegexMatchesRequirement(p, c.getString(rPath + ".input"), invert);
                     } else {
                        this.plugin.getLogger().warning("requirement at path: " + rPath + " does not contain a input: or regex: entry");
                     }
                     break;
                  case IS_NEAR:
                  case IS_NOT_NEAR:
                     if (c.contains(rPath + ".location") && c.contains(rPath + ".distance")) {
                        invert = type == RequirementType.IS_NOT_NEAR;
                        Location loc = LocationUtils.deserializeLocation(c.getString(rPath + ".location"));
                        if (loc == null) {
                           this.plugin
                              .getLogger()
                              .warning("requirement at path: " + rPath + " has an invalid location. Format is location: <world>,<x>,<y>,<z>");
                        }

                        req = new IsNearRequirement(loc, c.getInt(rPath + ".distance"), invert);
                     } else {
                        this.plugin.getLogger().warning("requirement at path: " + rPath + " does not contain a location: or distance: entry");
                     }
                     break;
                  case HAS_META:
                  case DOES_NOT_HAVE_META:
                     if (!this.plugin.getNms().hasPersistentMetaAPI()) {
                        this.plugin.getLogger().warning("has meta requirement is not available for your server version!");
                     } else if (c.contains(rPath + ".key") && c.contains(rPath + ".meta_type") && c.contains(rPath + ".value")) {
                        String metaKey = c.getString(rPath + ".key");
                        invert = type == RequirementType.DOES_NOT_HAVE_META;
                        req = new HasMetaRequirement(metaKey, c.getString(rPath + ".meta_type"), c.getString(rPath + ".value"), invert);
                     } else {
                        this.plugin.getLogger().warning("requirement at path: " + rPath + " does not contain a key:, meta_type:, or value: entry");
                     }
               }

               if (req != null) {
                  ClickHandler requirementSuccessHandler = null;
                  ClickHandler requirementDenyHandler = null;
                  if (c.contains(rPath + ".success_commands")) {
                     this.d("Requirement has success commands");
                     requirementSuccessHandler = this.getClickHandler(c, rPath + ".success_commands");
                  }

                  if (c.contains(rPath + ".deny_commands")) {
                     this.d("Requirement has deny commands");
                     requirementDenyHandler = this.getClickHandler(c, rPath + ".deny_commands");
                  }

                  req.setOptional(c.getBoolean(rPath + ".optional", false));
                  req.setSuccessHandler(requirementSuccessHandler);
                  req.setDenyHandler(requirementDenyHandler);
                  requirements.add(req);
               }
            }
         }
      }

      if (requirements.isEmpty()) {
         return null;
      }

      RequirementList list = new RequirementList(requirements);
      if (c.contains(path + ".deny_commands")) {
         this.d("global deny handler found");
         list.setDenyHandler(this.getClickHandler(c, path + ".deny_commands"));
      }

      list.setStopAtSuccess(c.getBoolean(path + ".stop_at_success", false));
      if (c.contains(path + ".minimum_requirements")) {
         list.setMinimumRequirements(c.getInt(path + ".minimum_requirements"));
      } else {
         int required = 0;

         for (Requirement req : requirements) {
            if (!req.isOptional()) {
               required = required++;
            }
         }

         list.setMinimumRequirements(required);
      }

      return list;
   }

   private ClickHandler getClickHandler(FileConfiguration c, String configPath) {
      List<String> commands = c.getStringList(configPath);
      if (commands != null && !commands.isEmpty()) {
         final List<ClickAction> actions = new ArrayList<>();

         for (String command : commands) {
            if (command != null && !command.isEmpty()) {
               ActionType type = ActionType.getType(command);
               if (type != null) {
                  command = command.replace(type.getIdentifier(), "");
                  if (command.startsWith(" ")) {
                     command = command.trim();
                  }

                  ClickAction action = new ClickAction(type, command);
                  Matcher d = DELAY_MATCHER.matcher(command);
                  if (d.find()) {
                     action.setDelay(d.group(3));
                     command = command.replaceAll(d.group(), "");
                  }

                  Matcher ch = CHANCE_MATCHER.matcher(command);
                  if (ch.find()) {
                     action.setChance(ch.group(3));
                     command = command.replaceAll(ch.group(), "");
                  }

                  action.setExecutable(command);
                  actions.add(action);
               }
            }
         }

         ClickHandler handler = null;
         if (!actions.isEmpty()) {
            handler = new ClickHandler() {
               @Override
               public void onClick(MenuHolder holder) {
                  for (ClickAction action : actions) {
                     if (!action.checkChance(holder)) {
                        continue;
                     }

                     String ex = holder.setPlaceholders(action.getExecutable());
                     if (action.hasDelay()) {
                        new ClickActionTask(holder.getViewer().getName(), action.getType(), ex)
                           .runTaskLater(DeluxeMenusConfig.this.plugin, action.getDelay(holder));
                     } else {
                        new ClickActionTask(holder.getViewer().getName(), action.getType(), ex).runTask(DeluxeMenusConfig.this.plugin);
                     }
                  }
               }
            };
         }

         return handler;
      } else {
         return null;
      }
   }

   public void d(String msg) {
      if (DeluxeMenus.isDebug()) {
         this.plugin.getLogger().info(msg);
      }
   }

   public boolean debug() {
      return this.plugin.getConfig().getBoolean("debug", false);
   }
}
