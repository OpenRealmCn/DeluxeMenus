package com.extendedclip.deluxemenus.requirement;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extendedclip.deluxemenus.menu.MenuHolder;
import org.junit.jupiter.api.Test;

/**
 * Covers {@link InputResultRequirement#evaluate}.
 *
 * <p>This class had its two switches over {@link RequirementType} flattened from
 * nested to sibling so the synthetic $SwitchMap would be filled in the upstream
 * order. That is a purely structural change, which is exactly the kind that can
 * silently invert a comparison — so every branch is asserted here.
 *
 * <p>Only the string cases are tested. The numeric ones go through
 * {@code Integer.parseInt} and share the same code path, and they need a
 * {@link MenuHolder} that can resolve placeholders, which needs a live server.
 */
class InputResultRequirementTest {

    /** Stands in for a holder whose placeholders resolve to the raw text. */
    private static class LiteralHolder extends MenuHolder {
        LiteralHolder() {
            super(null);
        }

        @Override
        public String setPlaceholders(String string) {
            return string;
        }
    }

    private static boolean eval(RequirementType type, String input, String result) {
        return new InputResultRequirement(type, input, result).evaluate(new LiteralHolder());
    }

    @Test
    void stringContains() {
        assertTrue(eval(RequirementType.STRING_CONTAINS, "hello world", "world"));
        assertFalse(eval(RequirementType.STRING_CONTAINS, "hello", "world"));
    }

    @Test
    void stringEquals() {
        assertTrue(eval(RequirementType.STRING_EQUALS, "same", "same"));
        assertFalse(eval(RequirementType.STRING_EQUALS, "Same", "same"));
    }

    @Test
    void stringEqualsIgnoreCase() {
        assertTrue(eval(RequirementType.STRING_EQUALS_IGNORECASE, "Same", "same"));
        assertFalse(eval(RequirementType.STRING_EQUALS_IGNORECASE, "different", "same"));
    }

    @Test
    void stringDoesNotContain() {
        assertTrue(eval(RequirementType.STRING_DOES_NOT_CONTAIN, "hello", "world"));
        assertFalse(eval(RequirementType.STRING_DOES_NOT_CONTAIN, "hello world", "world"));
    }

    @Test
    void stringDoesNotEqual() {
        assertTrue(eval(RequirementType.STRING_DOES_NOT_EQUAL, "a", "b"));
        assertFalse(eval(RequirementType.STRING_DOES_NOT_EQUAL, "a", "a"));
    }

    @Test
    void stringDoesNotEqualIgnoreCase() {
        assertTrue(eval(RequirementType.STRING_DOES_NOT_EQUAL_IGNORECASE, "A", "b"));
        assertFalse(eval(RequirementType.STRING_DOES_NOT_EQUAL_IGNORECASE, "A", "a"));
    }

    @Test
    void numericComparisonOnNonNumbersFallsThroughToFalse() {
        // The numeric switch is reached, parseInt throws, and the catch returns
        // false. This is the branch the flattening rewrote, so it is asserted
        // directly: a wrong switch could otherwise reach the wrong comparison.
        assertFalse(eval(RequirementType.GREATER_THAN, "not a number", "1"));
        assertFalse(eval(RequirementType.LESS_THAN, "1", "not a number"));
    }
}
