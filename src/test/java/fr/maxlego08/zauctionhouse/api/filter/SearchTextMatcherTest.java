package fr.maxlego08.zauctionhouse.api.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de {@link SearchTextMatcher#matches} pour chaque {@link SearchFilterType}.
 */
class SearchTextMatcherTest {

    @Test
    @DisplayName("une valeur de champ nulle ne matche jamais")
    void matches_nullField_isFalse() {
        for (SearchFilterType type : SearchFilterType.values()) {
            assertFalse(SearchTextMatcher.matches(null, type, "x"));
        }
    }

    @Test
    @DisplayName("CONTAINS reste sensible a la casse et non normalise (ancien comportement)")
    void contains_isCaseSensitive() {
        assertTrue(SearchTextMatcher.matches("Epic Sword", SearchFilterType.CONTAINS, "Epic"));
        assertFalse(SearchTextMatcher.matches("Epic Sword", SearchFilterType.CONTAINS, "epic"));
        assertFalse(SearchTextMatcher.matches("Sᴀɴᴅᴀʟʏ", SearchFilterType.CONTAINS, "and"));
    }

    @Test
    @DisplayName("EQUALS reste strict : les petites capitales ne sont pas normalisees")
    void equals_isStrict() {
        assertTrue(SearchTextMatcher.matches("Notch", SearchFilterType.EQUALS, "Notch"));
        assertFalse(SearchTextMatcher.matches("Notch", SearchFilterType.EQUALS, "notch"));
        assertFalse(SearchTextMatcher.matches("Sᴀɴᴅᴀʟʏ", SearchFilterType.EQUALS, "Sandaly"));
    }

    @Test
    @DisplayName("CONTAINS_IGNORE_CASE compare les deux cotes normalises")
    void containsIgnoreCase_normalizes() {
        assertTrue(SearchTextMatcher.matches("Sᴀɴᴅᴀʟʏ Pᴏsʟᴀɴᴄᴀ", SearchFilterType.CONTAINS_IGNORE_CASE, "sandaly"));
        assertTrue(SearchTextMatcher.matches("Epic Sword", SearchFilterType.CONTAINS_IGNORE_CASE, "EPIC"));
        assertTrue(SearchTextMatcher.matches("sandaly", SearchFilterType.CONTAINS_IGNORE_CASE, "ᴀɴᴅ"));
        assertFalse(SearchTextMatcher.matches("Epic Sword", SearchFilterType.CONTAINS_IGNORE_CASE, "axe"));
    }

    @Test
    @DisplayName("EQUALS_IGNORE_CASE compare les deux cotes normalises en egalite")
    void equalsIgnoreCase_normalizes() {
        assertTrue(SearchTextMatcher.matches("Sᴀɴᴅᴀʟʏ", SearchFilterType.EQUALS_IGNORE_CASE, "sandaly"));
        assertTrue(SearchTextMatcher.matches("Notch", SearchFilterType.EQUALS_IGNORE_CASE, "NOTCH"));
        assertFalse(SearchTextMatcher.matches("Sᴀɴᴅᴀʟʏ Pᴏsʟᴀɴᴄᴀ", SearchFilterType.EQUALS_IGNORE_CASE, "sandaly"));
    }
}
