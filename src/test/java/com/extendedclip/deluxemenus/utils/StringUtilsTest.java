package com.extendedclip.deluxemenus.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Covers {@link StringUtils#color}.
 *
 * <p>Menu titles, item names and lore all go through it, and the hex branch has
 * two paths: {@code ChatColor.of} exists on modern BungeeCord and not on older
 * ones, in which case the hex sequence is stripped instead of translated. The
 * tests pin the part that holds either way — ampersand colour codes become
 * section signs, and a hex code never survives as literal text.
 */
class StringUtilsTest {

    @Test
    void translatesStandardColorCodes() {
        String out = StringUtils.color("&aGreen");
        assertEquals('\u00A7', out.charAt(0));
        assertEquals('a', out.charAt(1));
        assertTrue(out.endsWith("Green"));
    }

    @Test
    void leavesPlainTextAlone() {
        assertEquals("no codes here", StringUtils.color("no codes here"));
    }

    @Test
    void handlesMultipleCodes() {
        String out = StringUtils.color("&6&lDeluxe&eMenus");
        assertEquals('\u00A7', out.charAt(0));
        // No ampersand survives a translation it understood.
        assertFalse(out.contains("&6"));
        assertFalse(out.contains("&l"));
    }

    @Test
    void hexCodeNeverSurvivesAsLiteralText() {
        // Either ChatColor.of translates it, or the fallback removes it. Both are
        // acceptable; leaving "&#ffaa00" in the rendered string is not.
        String out = StringUtils.color("&#ffaa00Gold");
        assertFalse(out.contains("&#ffaa00"), "raw hex code should not survive: " + out);
        assertTrue(out.endsWith("Gold"));
    }

    @Test
    void emptyStringIsSafe() {
        assertEquals("", StringUtils.color(""));
    }
}
