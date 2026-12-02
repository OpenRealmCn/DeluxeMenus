package harness;

import com.supercat.nms188.nms.NmsAccessor;
import com.supercat.nms188.nms.v1_8_R3.NmsAccessor_v1_8_R3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Integration harness for the NMS188 plugin's NMS paths.
 *
 * <p>Runs on a real 1.8.8 server and asserts the parts that need live server
 * objects (CraftItemStack conversion, NBT tags). Writes a result file and
 * shuts the server down so the run can be scripted.
 *
 * <p>Not shipped with the plugin; only used by the {@code verify} subproject.
 */
public final class HarnessPlugin extends JavaPlugin {

    private int passes;
    private int failures;

    @Override
    public void onEnable() {
        // Defer one tick so the server is fully up before we touch NMS.
        Bukkit.getScheduler().runTask(this, () -> {
            try {
                runChecks();
            } catch (Throwable t) {
                failures++;
                getLogger().severe("HARNESS EXCEPTION: " + t);
                t.printStackTrace();
            }
            finish();
        });
    }

    private void runChecks() {
        NmsAccessor nms = new NmsAccessor_v1_8_R3();

        // serverVersion() reads the running server's package name.
        String version = nms.serverVersion();
        check("serverVersion returns the running NMS version",
                "v1_8_R3".equals(version), "got " + version);

        // setDisplayName() round-trips through CraftItemStack <-> NMS.
        ItemStack input = new ItemStack(Material.DIAMOND_SWORD, 1);
        ItemStack output = nms.setDisplayName(input, "&dHarness Blade");
        check("setDisplayName returns a usable item",
                output != null && output.getType() == Material.DIAMOND_SWORD,
                String.valueOf(output));

        net.minecraft.server.v1_8_R3.ItemStack nmsOut =
                org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack.asNMSCopy(output);
        boolean hasTag = nmsOut != null && nmsOut.hasTag() && nmsOut.getTag().hasKey("display");
        check("NBT display tag written", hasTag, "");

        String name = hasTag ? nmsOut.getTag().getCompound("display").getString("Name") : "";
        check("legacy colour codes translated in NBT Name",
                name.contains("Harness Blade") && name.indexOf('&') < 0, name);

        boolean hasLore = hasTag && nmsOut.getTag().getCompound("display").hasKey("Lore");
        check("NBT Lore written", hasLore, "");
    }

    private void check(String what, boolean ok, String detail) {
        if (ok) {
            passes++;
            getLogger().info("HARNESS PASS: " + what + (detail.isEmpty() ? "" : " (" + detail + ")"));
        } else {
            failures++;
            getLogger().severe("HARNESS FAIL: " + what + (detail.isEmpty() ? "" : " (" + detail + ")"));
        }
    }

    private void finish() {
        String summary = "passes=" + passes + " failures=" + failures;
        getLogger().info("HARNESS SUMMARY: " + summary);

        // Mirror the result to a file so a script can read it after the JVM exits.
        try {
            File out = new File("harness-result.txt");
            Files.write(out.toPath(), summary.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            getLogger().warning("Could not write harness-result.txt: " + e);
        }

        Bukkit.shutdown();
    }
}
