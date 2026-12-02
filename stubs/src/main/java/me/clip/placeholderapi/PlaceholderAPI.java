package me.clip.placeholderapi;

import java.util.List;
import org.bukkit.OfflinePlayer;

/**
 * Compile-time stand-in for PlaceholderAPI.
 *
 * <p>The upstream jar was built against a PlaceholderAPI that declared only the
 * {@code OfflinePlayer} overloads of {@code setPlaceholders}. Modern releases
 * also declare {@code setPlaceholders(Player, String)}, and javac then picks the
 * more specific one at every call site, which changes the constant pool entry
 * our class records — a 26-byte difference in {@code DeluxeMenusCommands}.
 *
 * <p>Declaring only the {@code OfflinePlayer} forms here makes javac resolve
 * exactly as it did for the original build. This class is never packaged: it
 * lives in the compile-only {@code stubs} source set, and the plugin links
 * against the real PlaceholderAPI at runtime.
 */
public final class PlaceholderAPI {

    private PlaceholderAPI() {
    }

    public static String setPlaceholders(OfflinePlayer player, String text) {
        throw new UnsupportedOperationException("compile-time stub");
    }

    public static List<String> setPlaceholders(OfflinePlayer player, List<String> text) {
        throw new UnsupportedOperationException("compile-time stub");
    }

    public static String setBracketPlaceholders(OfflinePlayer player, String text) {
        throw new UnsupportedOperationException("compile-time stub");
    }

    public static List<String> setBracketPlaceholders(OfflinePlayer player, List<String> text) {
        throw new UnsupportedOperationException("compile-time stub");
    }
}
