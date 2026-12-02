package com.supercat.nms188.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonTextTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "plain",
            "with \"quotes\"",
            "back\\slash",
            "new\nline",
            "tab\there",
            "carriage\rreturn",
            "control\u0001char",
            "中文文本",
            "mixed \"quotes\" and \\slashes\\ 中文",
    })
    void escapedTextStaysValidJson(String input) {
        // A broken escape would make ChatSerializer throw at packet-build time.
        JsonObject parsed = JsonParser.parseString(JsonText.chatComponent(input)).getAsJsonObject();
        assertEquals(input, parsed.get("text").getAsString());
    }

    @Test
    void wrapsInTextComponent() {
        assertTrue(JsonText.chatComponent("hi").startsWith("{\"text\":\""));
    }

    @Test
    void escapesBackslashAndQuote() {
        assertEquals("a\\\"b", JsonText.escape("a\"b"));
        assertEquals("a\\\\b", JsonText.escape("a\\b"));
    }

    @Test
    void handlesNull() {
        assertEquals("", JsonText.escape(null));
        assertEquals("{\"text\":\"\"}", JsonText.chatComponent(null));
    }

    @Test
    void escapesControlCharactersAsUnicode() {
        assertEquals("\\u0001", JsonText.escape("\u0001"));
        assertEquals("\\b", JsonText.escape("\b"));
        assertEquals("\\f", JsonText.escape("\f"));
    }
}
