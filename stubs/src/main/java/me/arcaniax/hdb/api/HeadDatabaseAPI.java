package me.arcaniax.hdb.api;

import org.bukkit.inventory.ItemStack;

/**
 * Compile-time stand-in for the HeadDatabase API.
 *
 * <p>HeadDatabase is a soft dependency. The real implementation comes from the
 * plugin at runtime; this stub only exists so the hook compiles without pulling a
 * server plugin jar into the build. Never package it.
 */
public class HeadDatabaseAPI {

    public HeadDatabaseAPI() {
    }

    public ItemStack getItemHead(String id) {
        throw new UnsupportedOperationException("stub");
    }
}
