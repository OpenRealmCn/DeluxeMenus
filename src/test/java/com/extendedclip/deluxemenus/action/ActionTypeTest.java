package com.extendedclip.deluxemenus.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Covers {@link ActionType#getType}, which every action line in every menu goes
 * through.
 *
 * <p>The lookup is a prefix match over the declared order, so identifier overlap
 * is a real hazard: "[meta]" and "[message]" share the first two characters, and
 * "[openmenu]" is a prefix of nothing but "[openguimenu]" is longer than it. A
 * reordering of the enum constants would silently change which action wins, so
 * the ambiguous pairs are asserted explicitly.
 */
class ActionTypeTest {

    @Test
    void parsesEachIdentifier() {
        for (ActionType type : ActionType.values()) {
            assertEquals(type, ActionType.getType(type.getIdentifier()),
                    "identifier should round-trip: " + type.getIdentifier());
        }
    }

    @Test
    void parsesWithTrailingArguments() {
        assertEquals(ActionType.MESSAGE, ActionType.getType("[message] hello"));
        assertEquals(ActionType.CONSOLE, ActionType.getType("[console] say hi"));
        assertEquals(ActionType.OPEN_GUI_MENU, ActionType.getType("[openguimenu] shop"));
    }

    @Test
    void metaIsNotConfusedWithMessage() {
        // Both start with "[m"; "[meta]" is declared first, so it wins on a
        // string that begins with it.
        assertEquals(ActionType.META, ActionType.getType("[meta] set key value"));
        assertEquals(ActionType.MESSAGE, ActionType.getType("[message] hi"));
    }

    @Test
    void openMenusAreNotConfused() {
        assertEquals(ActionType.OPEN_GUI_MENU, ActionType.getType("[openguimenu] a"));
        assertEquals(ActionType.OPEN_MENU, ActionType.getType("[openmenu] b"));
    }

    @Test
    void unknownPrefixReturnsNull() {
        assertNull(ActionType.getType("not an action"));
        assertNull(ActionType.getType(""));
    }

    @Test
    void requiresTheBracketedForm() {
        // Without brackets nothing matches, which is why the config files always
        // write "[console] ...".
        assertNull(ActionType.getType("console say hi"));
    }

    @Test
    void helpTextMentionsEveryIdentifier() {
        String all = ActionType.getAllClickTypes();
        for (ActionType type : ActionType.values()) {
            assertTrue(all.contains(type.getIdentifier()),
                    "help text should list " + type.getIdentifier());
        }
    }
}
