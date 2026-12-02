package com.supercat.nms188.nms;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public interface NmsAccessor {

    void sendTitle(Player player, String title, String subtitle);

    ItemStack setDisplayName(ItemStack item, String name);

    String serverVersion();
}
