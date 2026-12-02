package com.supercat.nms188;

import com.supercat.nms188.nms.NmsAccessor;
import com.supercat.nms188.nms.v1_8_R3.NmsAccessor_v1_8_R3;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class NMS188Plugin extends JavaPlugin {

    private NmsAccessor nms;

    @Override
    public void onEnable() {
        String bukkitVersion = Bukkit.getServer().getClass().getPackage().getName().split("\\.")[3];
        getLogger().info("Server NMS version: " + bukkitVersion);

        if ("v1_8_R3".equals(bukkitVersion)) {
            this.nms = new NmsAccessor_v1_8_R3();
            getLogger().info("NMS accessor bound to v1_8_R3.");
        } else {
            getLogger().warning("No NMS accessor for " + bukkitVersion + ", running without NMS features.");
        }

        getCommand("nms188").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Player only.");
                return true;
            }
            if (nms == null) {
                sender.sendMessage("NMS accessor unavailable on this server.");
                return true;
            }
            nms.sendTitle((Player) sender, "&bNMS 1.8.8", "&7v1_8_R3 packet");
            return true;
        });
    }

    public NmsAccessor nms() {
        return nms;
    }
}
