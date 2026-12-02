package com.supercat.nms188.util;

/**
 * Escapes text for embedding in a JSON string literal.
 *
 * <p>1.8.8 builds chat components from raw JSON through
 * {@code IChatBaseComponent.ChatSerializer}, so the payload has to be escaped
 * correctly or a quote in a config-driven title breaks the packet.
 */
public final class JsonText {

    private JsonText() {
    }

    public static String escape(String input) {
        if (input == null) {
            return "";
        }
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
                case '\b':
                    out.append("\\b");
                    break;
                case '\f':
                    out.append("\\f");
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

    /**
     * Wraps text in a bare {@code {"text":"..."}} chat component.
     */
    public static String chatComponent(String text) {
        return "{\"text\":\"" + escape(text) + "\"}";
    }
}
