package probe;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Observes the loaded DeluxeMenus instance and records what it exposes, so the
 * rebuilt jar can be compared with the original release on the same server.
 *
 * <p>Two halves. The first records plugin metadata: version, commands,
 * permissions, generated files, public API. The second walks the menus the
 * plugin actually loaded and records their structure — size, title, and for each
 * item its slot, priority, material, amount, name and lore. That is what proves
 * the menu model is the same, not just the plugin descriptor.
 *
 * <p>Everything about the menu classes goes through reflection: the probe has to
 * run unchanged against either jar, so it cannot compile against either.
 */
public final class ProbePlugin extends JavaPlugin {

    private final List<String> lines = new ArrayList<>();

    @Override
    public void onEnable() {
        Bukkit.getScheduler().runTask(this, () -> {
            try {
                record();
            } catch (Throwable t) {
                lines.add("EXCEPTION " + t);
                getLogger().severe("Probe failed: " + t);
                t.printStackTrace();
            }
            write();
            Bukkit.shutdown();
        });
    }

    private void record() {
        Plugin dm = Bukkit.getPluginManager().getPlugin("DeluxeMenus");
        lines.add("plugin-present=" + (dm != null));
        if (dm == null) {
            return;
        }
        lines.add("enabled=" + dm.isEnabled());
        lines.add("version=" + dm.getDescription().getVersion());
        lines.add("main=" + dm.getDescription().getMain());
        lines.add("apiVersion=" + dm.getDescription().getAPIVersion());
        lines.add("authors=" + dm.getDescription().getAuthors());
        lines.add("softdepend=" + dm.getDescription().getSoftDepend());
        lines.add("commands=" + dm.getDescription().getCommands().keySet());

        // Permissions, sorted, so a differing set shows up as a diff.
        List<String> perms = new ArrayList<>(dm.getDescription().getPermissions().stream()
                .map(p -> p.getName() + "=" + p.getDefault())
                .sorted()
                .collect(java.util.stream.Collectors.toList()));
        lines.add("permissions=" + perms);

        // Menu files the plugin generated on first run.
        File dataFolder = dm.getDataFolder();
        lines.add("dataFolder-exists=" + dataFolder.isDirectory());
        File[] yml = dataFolder.listFiles((d, n) -> n.endsWith(".yml"));
        List<String> names = new ArrayList<>();
        if (yml != null) {
            for (File f : yml) {
                names.add(f.getName() + ":" + f.length());
            }
        }
        names.sort(String::compareTo);
        lines.add("dataFiles=" + names);

        File menus = new File(dataFolder, "gui_menus");
        lines.add("gui_menus-dir=" + menus.isDirectory());
        File[] menuFiles = menus.listFiles((d, n) -> n.endsWith(".yml"));
        List<String> menuNames = new ArrayList<>();
        if (menuFiles != null) {
            for (File f : menuFiles) {
                menuNames.add(f.getName());
            }
        }
        menuNames.sort(String::compareTo);
        lines.add("gui_menus=" + menuNames);

        // Public API surface that other plugins rely on.
        Class<?> type = dm.getClass();
        List<String> methods = new ArrayList<>();
        for (Method m : type.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                methods.add(m.getName() + "/" + m.getParameterCount());
            }
        }
        methods.sort(String::compareTo);
        lines.add("publicMethods=" + methods);

        recordMenus();
    }

    /** Dumps every loaded menu's structure through reflection. */
    private void recordMenus() {
        try {
            Class<?> menuType = Class.forName("com.extendedclip.deluxemenus.menu.Menu");
            Object all = menuType.getMethod("getAllMenus").invoke(null);
            if (!(all instanceof java.util.Collection)) {
                lines.add("menus=<not a collection>");
                return;
            }
            java.util.Collection<?> loaded = (java.util.Collection<?>) all;
            lines.add("menus-loaded=" + loaded.size());

            List<String> summaries = new ArrayList<>();
            List<Object> ordered = new ArrayList<>(loaded);
            for (Object menu : ordered) {
                try {
                    summaries.add(summariseMenu(menuType, menu));
                } catch (Throwable t) {
                    summaries.add("menu-error " + t);
                }
            }
            summaries.sort(String::compareTo);
            for (String s : summaries) {
                lines.add("menu " + s);
            }
        } catch (Throwable t) {
            lines.add("menus-error=" + t);
        }
    }

    private String summariseMenu(Class<?> menuType, Object menu) throws Exception {
        String name = String.valueOf(menuType.getMethod("getName").invoke(menu));
        Object size = menuType.getMethod("getSize").invoke(menu);
        Object items = menuType.getMethod("getMenuItems").invoke(menu);

        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" size=").append(size).append(" items=");
        if (!(items instanceof Map)) {
            sb.append("<not a map>");
            return sb.toString();
        }
        // Map<Integer, TreeMap<Integer, MenuItem>>: slot -> priority -> item.
        Map<?, ?> bySlot = (Map<?, ?>) items;
        List<String> slots = new ArrayList<>();
        for (Map.Entry<?, ?> slotEntry : bySlot.entrySet()) {
            Object value = slotEntry.getValue();
            List<String> priorities = new ArrayList<>();
            if (value instanceof TreeMap) {
                for (Map.Entry<?, ?> p : ((Map<?, ?>) value).entrySet()) {
                    priorities.add(p.getKey() + ":" + describeItem(p.getValue()));
                }
            } else if (value != null) {
                priorities.add(describeItem(value));
            }
            priorities.sort(String::compareTo);
            slots.add(slotEntry.getKey() + "->" + priorities);
        }
        slots.sort(String::compareTo);
        sb.append(slots);
        return sb.toString();
    }

    private String describeItem(Object item) {
        if (item == null) {
            return "null";
        }
        try {
            Class<?> c = item.getClass();
            return "mat=" + c.getMethod("getMaterial").invoke(item)
                    + "amt=" + c.getMethod("getAmount").invoke(item)
                    + "slot=" + c.getMethod("getSlot").invoke(item)
                    + "prio=" + c.getMethod("getPriority").invoke(item)
                    + "name=" + c.getMethod("getDisplayName").invoke(item)
                    + "lore=" + c.getMethod("getLore").invoke(item);
        } catch (Throwable t) {
            return "item-error " + t;
        }
    }

    private void write() {
        try {
            Files.write(new File("probe-result.txt").toPath(),
                    String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            getLogger().warning("Could not write probe-result.txt: " + e);
        }
    }
}
