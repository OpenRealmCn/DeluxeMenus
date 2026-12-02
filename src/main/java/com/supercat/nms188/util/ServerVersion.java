package com.supercat.nms188.util;

/**
 * Pure helpers with no Bukkit or NMS dependency, so they can be unit tested
 * without a Minecraft server on the classpath.
 */
public final class ServerVersion {

    private ServerVersion() {
    }

    /**
     * Extracts the NMS version token from a CraftBukkit package name.
     *
     * <p>e.g. {@code org.bukkit.craftbukkit.v1_8_R3} returns {@code v1_8_R3}.
     *
     * @param packageName full package name of the server implementation class
     * @return the NMS version token, or {@code null} if the name has no such token
     */
    public static String nmsVersionOf(String packageName) {
        if (packageName == null) {
            return null;
        }
        String[] parts = packageName.split("\\.");
        // Only a package that actually carries a version token is usable. A plain
        // "org.bukkit.craftbukkit" (unrelocated/modern Paper) has no 4th segment.
        if (parts.length < 4) {
            return null;
        }
        String candidate = parts[3];
        if (!candidate.startsWith("v") || !candidate.contains("_R")) {
            return null;
        }
        return candidate;
    }
}
