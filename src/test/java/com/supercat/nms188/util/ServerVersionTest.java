package com.supercat.nms188.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ServerVersionTest {

    @ParameterizedTest
    @CsvSource({
            "org.bukkit.craftbukkit.v1_8_R3, v1_8_R3",
            "org.bukkit.craftbukkit.v1_12_R1, v1_12_R1",
            "org.bukkit.craftbukkit.v1_16_R3, v1_16_R3",
            "org.bukkit.craftbukkit.v1_21_R2, v1_21_R2",
    })
    void extractsVersionToken(String packageName, String expected) {
        assertEquals(expected, ServerVersion.nmsVersionOf(packageName));
    }

    @Test
    void returnsNullForRelocatedPackageWithoutVersionToken() {
        // Modern Paper no longer relocates to a versioned package.
        assertNull(ServerVersion.nmsVersionOf("org.bukkit.craftbukkit"));
        assertNull(ServerVersion.nmsVersionOf("io.papermc.paper"));
    }

    @Test
    void returnsNullForNull() {
        assertNull(ServerVersion.nmsVersionOf(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "v1_8_R3",
            "org.bukkit.craftbukkit.notaversion",
            "org.v1_8_R3",
    })
    void returnsNullForNamesWithoutVersionSegment(String input) {
        assertNull(ServerVersion.nmsVersionOf(input));
    }
}
