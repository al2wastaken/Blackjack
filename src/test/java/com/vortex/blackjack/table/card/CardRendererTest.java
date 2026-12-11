package com.vortex.blackjack.table.card;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The resource pack renderer keeps the exact layout cards had before renderers existed. */
class CardRendererTest {

    private static final CardRenderer ITEM_MODEL = new ItemModelCardRenderer();

    @ParameterizedTest
    @CsvSource({"0, 225", "1, 180", "2, 180", "3, 135", "7, 180"})
    void playerCardRotationPerSeat(int seat, double degrees) {
        assertEquals(Math.toRadians(degrees), CardRenderer.itemModelRotation(false, seat), 1e-6);
    }

    @Test
    void dealerCardsFaceThePlayers() {
        assertEquals(0.0f, CardRenderer.itemModelRotation(true, 2));
        assertEquals(0.0, ITEM_MODEL.spreadAngle(true, 2));
    }

    @ParameterizedTest
    @CsvSource({"0", "1", "2", "3"})
    void playerCardsSpreadAlongTheirShortEdge(int seat) {
        assertEquals(CardRenderer.itemModelRotation(false, seat), ITEM_MODEL.spreadAngle(false, seat), 1e-6);
    }

    @Test
    void keepsTheOldHeightAndSpacing() {
        // Cards used to sit 1.00 above the table centre; the felt top is at 0.90.
        assertEquals(1.00, 0.90 + ITEM_MODEL.feltClearance(), 1e-9);
        assertEquals(0.30, ITEM_MODEL.cardSpacing());
    }
}
