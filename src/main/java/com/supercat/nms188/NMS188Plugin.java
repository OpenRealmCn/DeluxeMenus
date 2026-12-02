package com.supercat.nms188;

import com.supercat.nms188.nms.NmsAccessor;
import com.supercat.nms188.nms.v1_8_R3.NmsAccessor_v1_8_R3;
import com.supercat.nms188.util.ServerVersion;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class NMS188Plugin extends JavaPlugin {

    private NmsAccessor nms;

    @Override
    public void onEnable() {
        String bukkitVersion = ServerVersion.nmsVersionOf(
                Bukkit.getServer().getClass().getPackage().getName());
        getLogger().info("Server NMS version: " + bukkitVersion);

        if ("v1_8_R3".equals(bukkitVersion)) {
            this.nms = new NmsAccessor_v1_8_R3();
            getLogger().info("NMS accessor bound to v1_8_R3.");
        } else {
            getLogger().warning("No NMS accessor for " + bukkitVersion + ", running without NMS features.");
        }

        getCommand("nms188").setExecutor(this::onCommand);
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Player only.");
            return true;
        }
        if (nms == null) {
            sender.sendMessage("NMS accessor unavailable on this server.");
            return true;
        }

        Player player = (Player) sender;
        String sub = args.length == 0 ? "title" : args[0].toLowerCase();

        switch (sub) {
            case "title":
                nms.sendTitle(player, "&bNMS 1.8.8", "&7v1_8_R3 packet");
                return true;
            case "rename":
                // Demonstrates the NBT path: names set here are invisible to Bukkit API
                // callers that read ItemMeta, because it goes through raw NMS tags.
                ItemStack held = player.getItemInHand();
                if (held == null || held.getType() == Material.AIR) {
                    player.sendMessage("Hold an item first.");
                    return true;
                }
                player.setItemInHand(nms.setDisplayName(held, "&dRenamed via NMS"));
                player.sendMessage("Renamed through NMS NBT.");
                return true;
            case "version":
                player.sendMessage("Server NMS: " + nms.serverVersion());
                return true;
            default:
                player.sendMessage("Usage: /" + label + " <title|rename|version>");
                return true;
        }
    }

    public NmsAccessor nms() {
        return nms;
    }
}
