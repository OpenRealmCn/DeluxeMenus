package com.supercat.nms188.nms.v1_8_R3;

import com.supercat.nms188.nms.NmsAccessor;
import net.minecraft.server.v1_8_R3.IChatBaseComponent;
import net.minecraft.server.v1_8_R3.NBTTagCompound;
import net.minecraft.server.v1_8_R3.NBTTagList;
import net.minecraft.server.v1_8_R3.NBTTagString;
import net.minecraft.server.v1_8_R3.PacketPlayOutTitle;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class NmsAccessor_v1_8_R3 implements NmsAccessor {

    private static final int FADE_IN = 10;
    private static final int STAY = 40;
    private static final int FADE_OUT = 10;

    @Override
    public void sendTitle(Player player, String title, String subtitle) {
        Object handle = ((CraftPlayer) player).getHandle();
        net.minecraft.server.v1_8_R3.PlayerConnection connection =
                ((net.minecraft.server.v1_8_R3.EntityPlayer) handle).playerConnection;

        connection.sendPacket(new PacketPlayOutTitle(
                PacketPlayOutTitle.EnumTitleAction.TIMES, null, FADE_IN, STAY, FADE_OUT));
        connection.sendPacket(new PacketPlayOutTitle(
                PacketPlayOutTitle.EnumTitleAction.TITLE, component(title)));
        connection.sendPacket(new PacketPlayOutTitle(
                PacketPlayOutTitle.EnumTitleAction.SUBTITLE, component(subtitle)));
    }

    @Override
    public ItemStack setDisplayName(ItemStack item, String name) {
        net.minecraft.server.v1_8_R3.ItemStack nmsItem = CraftItemStack.asNMSCopy(item);
        if (nmsItem == null) {
            return item;
        }

        NBTTagCompound tag = nmsItem.hasTag() ? nmsItem.getTag() : new NBTTagCompound();
        NBTTagCompound display = tag.hasKey("display") ? tag.getCompound("display") : new NBTTagCompound();

        display.setString("Name", ChatColor.translateAlternateColorCodes('&', name));

        NBTTagList lore = new NBTTagList();
        lore.add(new NBTTagString(ChatColor.GRAY + "Created with NMS 1.8.8"));
        display.set("Lore", lore);

        tag.set("display", display);
        nmsItem.setTag(tag);

        return CraftItemStack.asBukkitCopy(nmsItem);
    }

    @Override
    public String serverVersion() {
        return Bukkit.getServer().getClass().getPackage().getName().split("\\.")[3];
    }

    private static IChatBaseComponent component(String legacyText) {
        String plain = ChatColor.translateAlternateColorCodes('&', legacyText);
        return IChatBaseComponent.ChatSerializer.a("{\"text\":\"" + escapeJson(plain) + "\"}");
    }

    private static String escapeJson(String input) {
        StringBuilder out = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '"':
                    out.append("\\\"");
                    break;
                case '\\':
                    out.append("\\\\");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
            }
        }
        return out.toString();
    }
}
