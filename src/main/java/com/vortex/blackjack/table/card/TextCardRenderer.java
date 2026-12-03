package com.vortex.blackjack.table.card;

import com.vortex.blackjack.config.ConfigManager;
import com.vortex.blackjack.model.Card;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Draws cards with TextDisplays so no resource pack is needed:
 * <ul>
 *   <li>a body: a single space with an opaque background, stretched to the card's size;</li>
 *   <li>texts with a transparent background lying just above the body: a large suit in
 *       the centre, and the rank over a small suit in the top-left corner and, turned
 *       around, in the bottom-right corner.</li>
 * </ul>
 * Stretching the background of a fixed piece of text makes every card exactly
 * the same size, whatever the width of the rank or suit glyphs.
 */
public final class TextCardRenderer implements CardRenderer {

    // Vanilla TextDisplay geometry: one font pixel is 0.025 blocks at scale 1.
    // The background of a one-line text is (textWidth + 1) x (9 * lines + 1)
    // pixels, grows upwards from the entity position and is centred half a
    // pixel to the right. A space is 4 pixels wide.
    private static final float PIXEL = 0.025f;
    private static final float LINE_HEIGHT_PX = 9.0f;
    private static final float BODY_WIDTH = (4.0f + 1.0f) * PIXEL;
    private static final float BODY_HEIGHT = (LINE_HEIGHT_PX + 1.0f) * PIXEL;
    // How far the face floats above the body, so they do not z-fight.
    private static final float FACE_LIFT = 0.004f;
    private static final Color TRANSPARENT = Color.fromARGB(0, 0, 0, 0);
    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);
    // Approximate advance widths in the default font, used to tuck the corner
    // indices against the card's edge: bold letters and digits are 7 pixels,
    // the suit symbols about 8.
    private static final float RANK_CHAR_WIDTH_PX = 7.0f;
    private static final float SUIT_WIDTH_PX = 8.0f;
    // Gap between a corner index and the card's edge, as a share of the card's short side.
    private static final float CORNER_MARGIN = 0.06f;
    // Minimum gap between neighbouring cards, in blocks.
    private static final double CARD_GAP = 0.02;

    private final ConfigManager config;

    public TextCardRenderer(ConfigManager config) {
        this.config = config;
    }

    @Override
    public List<Display> spawn(Location loc, Card card, boolean isDealer, int seatNumber, Consumer<Display> decorator) {
        float width = (float) config.getVanillaCardWidth();
        float height = (float) config.getVanillaCardHeight();
        Quaternionf leftRotation = new Quaternionf().rotateX((float) (-Math.PI / 2)); // Lay flat, face up
        float cardRotation = textRotation(isDealer, seatNumber);
        Quaternionf cardPlane = new Quaternionf(leftRotation).rotateZ(cardRotation);
        List<Display> spawned = new ArrayList<>();

        // Body
        float scaleX = width / BODY_WIDTH;
        float scaleY = height / BODY_HEIGHT;
        Vector3f bodyCentre = new Vector3f(0.5f * PIXEL * scaleX, height / 2.0f, 0.0f);
        Vector3f bodyTranslation = cardPlane.transform(bodyCentre).negate();
        Color bodyColor = card != null ? config.getVanillaCardFaceColor() : config.getVanillaCardBackColor();
        // The body's scale is not uniform, and Display applies left * scale * right,
        // so its turn within the table goes in the left rotation: in the right one
        // the stretch would come after the turn and shear the card into a parallelogram.
        Quaternionf bodyLeft = new Quaternionf(cardPlane);

        spawned.add(loc.getWorld().spawn(loc, TextDisplay.class, d -> {
            applyCommon(d);
            d.setText(" ");
            d.setBackgroundColor(bodyColor);
            d.setTransformation(new Transformation(
                    bodyTranslation, bodyLeft, new Vector3f(scaleX, scaleY, 1.0f), new Quaternionf()));
            decorator.accept(d);
        }));

        if (card == null) {
            spawned.add(spawnText(loc, color(config.getVanillaCardBackSymbol()), 1, (float) config.getVanillaCardCenterScale(),
                    0.0f, 0.0f, 0.0f, leftRotation, cardRotation, decorator));
            return spawned;
        }

        boolean red = "♥".equals(card.getSuit()) || "♦".equals(card.getSuit());
        String suitColor = color(red ? config.getVanillaCardRedColor() : config.getVanillaCardBlackColor());

        // Centre: a large suit symbol
        spawned.add(spawnText(loc, suitColor + card.getSuit(), 1, (float) config.getVanillaCardCenterScale(),
                0.0f, 0.0f, 0.0f, leftRotation, cardRotation, decorator));

        // Corners: rank over a small suit, top-left upright and bottom-right turned around
        float cornerScale = (float) config.getVanillaCardCornerScale();
        String cornerText = suitColor + ChatColor.BOLD + card.getRank() + "\n" + suitColor + card.getSuit();
        float cornerWidth = Math.max(RANK_CHAR_WIDTH_PX * card.getRank().length(), SUIT_WIDTH_PX) * PIXEL * cornerScale;
        float cornerHeight = (LINE_HEIGHT_PX * 2) * PIXEL * cornerScale;
        float margin = Math.min(width, height) * CORNER_MARGIN;
        // Never past the centre, so the two corners cannot swap sides on a tiny card.
        float cornerU = Math.max(0.0f, width / 2.0f - margin - cornerWidth / 2.0f);
        float cornerV = Math.max(0.0f, height / 2.0f - margin - cornerHeight / 2.0f);
        spawned.add(spawnText(loc, cornerText, 2, cornerScale,
                -cornerU, cornerV, 0.0f, leftRotation, cardRotation, decorator));
        spawned.add(spawnText(loc, cornerText, 2, cornerScale,
                cornerU, -cornerV, (float) Math.PI, leftRotation, cardRotation, decorator));

        return spawned;
    }

    /**
     * Spawns a transparent text lying on the card, its centre at (u, v) in the
     * card's own plane (u to the right, v to the top, origin at the card's centre),
     * turned by {@code turn} radians within the card.
     */
    private TextDisplay spawnText(Location loc, String text, int lines, float scale, float u, float v, float turn,
                                  Quaternionf leftRotation, float cardRotation, Consumer<Display> decorator) {
        float textHeight = (LINE_HEIGHT_PX * lines + 1.0f) * PIXEL * scale;
        Vector3f textCentre = new Vector3f(0.5f * PIXEL * scale, textHeight / 2.0f, 0.0f);
        new Quaternionf().rotateZ(turn).transform(textCentre);
        Vector3f translation = new Quaternionf(leftRotation).rotateZ(cardRotation)
                .transform(new Vector3f(u, v, 0.0f).sub(textCentre))
                .add(0.0f, FACE_LIFT, 0.0f);
        Quaternionf rightRotation = new Quaternionf().rotateZ(cardRotation + turn);

        return loc.getWorld().spawn(loc, TextDisplay.class, d -> {
            applyCommon(d);
            d.setText(text);
            d.setBackgroundColor(TRANSPARENT);
            d.setTransformation(new Transformation(
                    translation, leftRotation, new Vector3f(scale, scale, scale), rightRotation));
            decorator.accept(d);
        });
    }

    private void applyCommon(TextDisplay d) {
        d.setBillboard(Display.Billboard.FIXED);
        d.setAlignment(TextDisplay.TextAlignment.CENTER);
        d.setDefaultBackground(false);
        d.setShadowed(false);
        d.setSeeThrough(false);
        d.setBrightness(FULL_BRIGHT);
    }

    @Override
    public double spreadAngle(boolean isDealer, int seatNumber) {
        // Turning a card by the offset turns its short edge the other way
        // round in table (x, z) terms.
        return CardRenderer.super.spreadAngle(isDealer, seatNumber)
                - Math.toRadians(config.getVanillaCardRotationOffset());
    }

    @Override
    public double feltClearance() {
        // TextDisplays are flat, so the card can lie right on the felt: just
        // high enough not to z-fight with it.
        return 0.005;
    }

    @Override
    public double cardSpacing() {
        return Math.max(CardRenderer.super.cardSpacing(), config.getVanillaCardWidth() + CARD_GAP);
    }

    /**
     * Rotation within the table plane so the top of the card points away from
     * whoever it belongs to, letting its owner read it: the players for the
     * dealer's cards, the seated player for their own.
     */
    private float textRotation(boolean isDealer, int seatNumber) {
        float base;
        if (isDealer) {
            base = 0.0f;
        } else {
            base = switch (seatNumber) {
                case 0 -> (float) Math.toRadians(-45.0);
                case 3 -> (float) Math.toRadians(45.0);
                default -> 0.0f;
            };
        }
        return base + (float) Math.toRadians(config.getVanillaCardRotationOffset());
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
