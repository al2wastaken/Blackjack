package com.vortex.blackjack.table.card;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CardStyleTest {

    @ParameterizedTest
    @ValueSource(strings = {"VANILLA", "vanilla", "  Vanilla  ", "VANIL-LA", "vanil_la"})
    void parsesVanillaIgnoringCaseSpacesAndSeparators(String value) {
        assertEquals(CardStyle.VANILLA, CardStyle.fromString(value, CardStyle.RESOURCEPACK));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RESOURCEPACK", "resourcepack", "RESOURCE_PACK", "resource-pack"})
    void parsesResourcePackSpellings(String value) {
        assertEquals(CardStyle.RESOURCEPACK, CardStyle.fromString(value, CardStyle.VANILLA));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "paper", "TEXT"})
    void unknownValueFallsBack(String value) {
        assertEquals(CardStyle.VANILLA, CardStyle.fromString(value, CardStyle.VANILLA));
        assertEquals(CardStyle.RESOURCEPACK, CardStyle.fromString(value, CardStyle.RESOURCEPACK));
    }

    @Test
    void nullFallsBack() {
        assertEquals(CardStyle.RESOURCEPACK, CardStyle.fromString(null, CardStyle.RESOURCEPACK));
    }
}
