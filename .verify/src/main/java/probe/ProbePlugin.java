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

/**
 * Observes the loaded DeluxeMenus instance and records what it exposes, so the
 * rebuilt jar can be compared with the original release on the same server.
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
