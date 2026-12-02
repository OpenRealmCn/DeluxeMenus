package net.sothatsit.heads.api;

import org.bukkit.inventory.ItemStack;

/**
 * Compile-time stand-in for the Heads plugin API.
 *
 * <p>Heads is a soft dependency: the real classes come from the Heads plugin at
 * runtime and the jar is not published to any public Maven repository. This stub
 * only supplies the signatures the hook compiles against and must never be
 * packaged. Only the members DeluxeMenus actually calls are declared.
 */
public final class HeadsAPI {

    private HeadsAPI() {
    }

    public static Head getHead(int id) {
        throw new UnsupportedOperationException("stub");
    }

    public static final class Head {
        public ItemStack getItem() {
            throw new UnsupportedOperationException("stub");
        }
    }
}
