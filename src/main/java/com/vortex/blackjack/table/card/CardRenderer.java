package com.vortex.blackjack.table.card;

import com.vortex.blackjack.model.Card;
import org.bukkit.Location;
import org.bukkit.entity.Display;

import java.util.List;
import java.util.function.Consumer;

/**
 * Spawns the display entities that make up one card lying flat on the table.
 */
public interface CardRenderer {

    /**
     * @param loc       centre of the card on the table surface; its yaw is the table yaw
     * @param card      the card to show face up, or {@code null} for a face-down card
     * @param isDealer  whether the card belongs to the dealer
     * @param seatNumber the player's seat (ignored for the dealer)
     * @param decorator applied to every spawned entity (tags, persistence)
     * @return every entity spawned for this card
     */
    List<Display> spawn(Location loc, Card card, boolean isDealer, int seatNumber, Consumer<Display> decorator);

    /**
     * Direction, in the table's local (x, z) plane, along which a hand's cards
     * are laid side by side: the angle of the vector (cos a, sin a). It follows
     * the cards' short edge so neighbouring cards do not overlap.
     */
    default double spreadAngle(boolean isDealer, int seatNumber) {
        return isDealer ? 0.0 : itemModelRotation(false, seatNumber);
    }

    /**
     * Height of the card's centre above the top of the table felt, in blocks.
     * The resource pack models are solid items centred on their entity, so they
     * need clear air above the felt to avoid being clipped by it or the rim.
     */
    default double feltClearance() {
        return 0.10;
    }

    /**
     * Distance between the centres of neighbouring cards in a hand, in blocks.
     */
    default double cardSpacing() {
        return 0.30;
    }

    /**
     * Rotation of the card within the table plane, in radians, for the
     * resource pack card model. The table also uses it to spread a player's
     * cards along the card's short edge.
     */
    static float itemModelRotation(boolean isDealer, int seatNumber) {
        if (isDealer) {
            return 0.0f; // Facing players (+Z)
        }
        return switch (seatNumber) {
            // Corner players face the table from the opposite direction, so
            // their cards need the diagonal angle plus 180 degrees.
            case 0 -> (float) Math.toRadians(225.0);
            case 1, 2 -> (float) Math.PI;
            case 3 -> (float) Math.toRadians(135.0);
            default -> (float) Math.PI;
        };
    }
}
