package com.vortex.blackjack.table.card;

import java.util.Locale;

/**
 * How cards on the table are drawn.
 */
public enum CardStyle {
    /** ItemDisplay cards using the playing_cards resource pack models. */
    RESOURCEPACK,
    /** TextDisplay cards that need no resource pack. */
    VANILLA;

    public static CardStyle fromString(String value, CardStyle fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return CardStyle.valueOf(value.trim().toUpperCase(Locale.ROOT).replace("-", "").replace("_", ""));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
