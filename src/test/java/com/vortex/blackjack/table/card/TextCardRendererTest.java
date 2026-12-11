package com.vortex.blackjack.table.card;

import com.vortex.blackjack.config.ConfigManager;
import com.vortex.blackjack.model.Card;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks the geometry of vanilla TextDisplay cards against the TextDisplay
 * background model the renderer is built on: a one-line text's background is
 * (textWidth + 1) x (9 * lines + 1) pixels of 0.025 blocks, grows upwards from
 * the entity and is centred half a pixel to the right; a space is 4 pixels wide.
 */
class TextCardRendererTest {

    private static final float PIXEL = 0.025f;
    private static final double EPS = 1e-4;

    /** What the renderer set on one spawned TextDisplay. */
    private static final class Spawned {
        Transformation transformation;
        String text;
        Color background;
    }

    private final List<Spawned> spawned = new ArrayList<>();
    private final World world = recordingWorld();
    private final Location loc = new Location(world, 0, 0, 0);

    @SuppressWarnings({"unchecked", "rawtypes"})
    private World recordingWorld() {
        World w = mock(World.class);
        when(w.spawn(any(Location.class), eq(TextDisplay.class), any(Consumer.class))).thenAnswer(inv -> {
            Spawned record = new Spawned();
            TextDisplay display = mock(TextDisplay.class);
            doAnswer(i -> { record.transformation = i.getArgument(0); return null; })
                    .when(display).setTransformation(any());
            doAnswer(i -> { record.text = i.getArgument(0); return null; }).when(display).setText(any());
            doAnswer(i -> { record.background = i.getArgument(0); return null; })
                    .when(display).setBackgroundColor(any());
            ((Consumer) inv.getArgument(2)).accept(display);
            spawned.add(record);
            return display;
        });
        return w;
    }

    private static TextCardRenderer renderer(String yaml) {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new StringReader(yaml));
        return new TextCardRenderer(new ConfigManager(config, new YamlConfiguration()));
    }

    private static Vector3f apply(Transformation t, Vector3f local) {
        Vector3f v = new Vector3f(local);
        t.getRightRotation().transform(v);
        v.mul(t.getScale());
        t.getLeftRotation().transform(v);
        return v.add(t.getTranslation());
    }

    /** Body corners in world space (relative to the entity): bottom-left, bottom-right, top-left. */
    private static Vector3f[] bodyCorners(Transformation body) {
        float left = 0.5f * PIXEL - 2.5f * PIXEL;
        float right = 0.5f * PIXEL + 2.5f * PIXEL;
        float top = 10 * PIXEL;
        return new Vector3f[]{
                apply(body, new Vector3f(left, 0, 0)),
                apply(body, new Vector3f(right, 0, 0)),
                apply(body, new Vector3f(left, top, 0)),
                apply(body, new Vector3f(right, top, 0)),
        };
    }

    private static Vector3f textCentre(Transformation t, int lines) {
        return apply(t, new Vector3f(0.5f * PIXEL, (9 * lines + 1) * PIXEL / 2.0f, 0));
    }

    private static Vector3f normal(Transformation t) {
        return apply(t, new Vector3f(0, 0, 1)).sub(apply(t, new Vector3f()));
    }

    private static void assertUp(Transformation t) {
        Vector3f n = normal(t).normalize();
        assertEquals(1.0, n.y, EPS, "display must lie flat with its face up, normal was " + n);
    }

    @Test
    void faceUpCardIsBodyCentreAndTwoCorners() {
        AtomicInteger decorated = new AtomicInteger();
        List<Display> result = renderer("").spawn(loc, new Card("♥", "A"), false, 1, d -> decorated.incrementAndGet());

        assertEquals(4, result.size());
        assertEquals(4, spawned.size());
        assertEquals(4, decorated.get(), "the decorator tags every entity of the card");
        assertEquals(" ", spawned.get(0).text);
        assertEquals(Color.fromARGB(255, 255, 255, 255), spawned.get(0).background);
        assertTrue(spawned.get(1).text.endsWith("♥"));
        assertTrue(spawned.get(2).text.contains("A") && spawned.get(2).text.contains("♥"));
        assertEquals(spawned.get(2).text, spawned.get(3).text);
        for (int i = 1; i < 4; i++) {
            assertEquals(0, spawned.get(i).background.getAlpha(), "face text has no background");
        }
    }

    @Test
    void redAndBlackSuitsUseTheirColours() {
        TextCardRenderer r = renderer("display: {card: {vanilla: {red-suit-color: '&c', black-suit-color: '&8'}}}");
        r.spawn(loc, new Card("♦", "7"), false, 1, d -> { });
        r.spawn(loc, new Card("♣", "7"), false, 1, d -> { });
        assertTrue(spawned.get(1).text.startsWith("§c"), spawned.get(1).text);
        assertTrue(spawned.get(5).text.startsWith("§8"), spawned.get(5).text);
    }

    @Test
    void faceDownCardIsBodyAndBackSymbol() {
        List<Display> result = renderer("display: {card: {vanilla: {back-symbol: '&eX'}}}")
                .spawn(loc, null, true, 2, d -> { });

        assertEquals(2, result.size());
        assertEquals(Color.fromARGB(255, 0xA0, 0x1E, 0x28), spawned.get(0).background);
        assertEquals("§eX", spawned.get(1).text);
    }

    @ParameterizedTest
    @CsvSource({
            "false, 0, 0", "false, 1, 0", "false, 2, 0", "false, 3, 0", "true, 2, 0",
            "false, 0, 37", "false, 3, 90", "true, 2, 180",
    })
    void bodyIsAFlatUnshearedRectangleOfTheConfiguredSize(boolean dealer, int seat, double offset) {
        renderer("display: {card: {vanilla: {width: 0.3, height: 0.42, rotation-offset: " + offset + "}}}")
                .spawn(loc, new Card("♠", "10"), dealer, seat, d -> { });
        Transformation body = spawned.get(0).transformation;
        Vector3f[] c = bodyCorners(body);

        for (Vector3f corner : c) {
            assertEquals(0.0, corner.y, EPS, "body must lie flat at the entity's height");
        }
        Vector3f centre = new Vector3f(c[0]).add(c[3]).mul(0.5f);
        assertEquals(0.0, centre.x, EPS, "body is centred on the entity");
        assertEquals(0.0, centre.z, EPS, "body is centred on the entity");

        Vector3f widthEdge = new Vector3f(c[1]).sub(c[0]);
        Vector3f heightEdge = new Vector3f(c[2]).sub(c[0]);
        assertEquals(0.3, widthEdge.length(), EPS);
        assertEquals(0.42, heightEdge.length(), EPS);
        assertEquals(0.0, widthEdge.dot(heightEdge), EPS, "card must not be sheared into a parallelogram");
        assertUp(body);
    }

    @ParameterizedTest
    @CsvSource({
            "false, 0, 0", "false, 1, 0", "false, 2, 0", "false, 3, 0", "true, 2, 0",
            "false, 0, 37", "false, 1, 90", "false, 3, 180", "true, 2, 45",
    })
    void handIsSpreadAlongTheCardsShortEdge(boolean dealer, int seat, double offset) {
        TextCardRenderer r = renderer("display: {card: {vanilla: {rotation-offset: " + offset + "}}}");
        r.spawn(loc, new Card("♠", "K"), dealer, seat, d -> { });
        Vector3f[] c = bodyCorners(spawned.get(0).transformation);
        Vector3f shortEdge = new Vector3f(c[1]).sub(c[0]).normalize();

        double a = r.spreadAngle(dealer, seat);
        // Parallel when the 2D cross product of (cos a, sin a) and the edge is zero.
        assertEquals(0.0, Math.cos(a) * shortEdge.z - Math.sin(a) * shortEdge.x, EPS,
                "cards would overlap: spread direction is not along the short edge");
    }

    @Test
    void topOfDealerAndCentreSeatCardsPointsAwayFromThePlayers() {
        TextCardRenderer r = renderer("");
        r.spawn(loc, new Card("♠", "K"), true, 2, d -> { });
        r.spawn(loc, new Card("♠", "K"), false, 1, d -> { });
        for (int body : new int[]{0, 4}) {
            Vector3f[] c = bodyCorners(spawned.get(body).transformation);
            Vector3f up = new Vector3f(c[2]).sub(c[0]).normalize();
            assertEquals(-1.0, up.z, EPS, "card top should point to -Z, away from the players");
        }
    }

    @Test
    void rotationOffsetOf180TurnsTheCardAround() {
        renderer("display: {card: {vanilla: {rotation-offset: 180}}}")
                .spawn(loc, new Card("♠", "K"), true, 2, d -> { });
        Vector3f[] c = bodyCorners(spawned.get(0).transformation);
        Vector3f up = new Vector3f(c[2]).sub(c[0]).normalize();
        assertEquals(1.0, up.z, EPS);
    }

    @ParameterizedTest
    @CsvSource({"false, 0", "false, 1", "false, 3", "true, 2"})
    void faceTextLiesOnTheCardJustAboveTheBody(boolean dealer, int seat) {
        float width = 0.28f;
        float height = 0.39f;
        renderer("").spawn(loc, new Card("♥", "10"), dealer, seat, d -> { });
        Vector3f[] c = bodyCorners(spawned.get(0).transformation);
        Vector3f across = new Vector3f(c[1]).sub(c[0]).normalize();
        Vector3f up = new Vector3f(c[2]).sub(c[0]).normalize();

        Vector3f centre = textCentre(spawned.get(1).transformation, 1);
        assertEquals(0.0, centre.dot(across), EPS, "centre suit is centred on the card");
        assertEquals(0.0, centre.dot(up), EPS, "centre suit is centred on the card");

        Vector3f topLeft = textCentre(spawned.get(2).transformation, 2);
        Vector3f bottomRight = textCentre(spawned.get(3).transformation, 2);
        assertTrue(topLeft.dot(across) < 0 && topLeft.dot(up) > 0, "first index sits in the top-left corner");
        assertTrue(bottomRight.dot(across) > 0 && bottomRight.dot(up) < 0, "second index sits in the bottom-right corner");
        for (Vector3f corner : new Vector3f[]{topLeft, bottomRight}) {
            assertTrue(Math.abs(corner.dot(across)) < width / 2, "corner index stays on the card");
            assertTrue(Math.abs(corner.dot(up)) < height / 2, "corner index stays on the card");
        }
        assertEquals(-1.0, bottomRight.dot(across) / topLeft.dot(across), EPS, "corners are point-symmetric");

        for (int i = 1; i < 4; i++) {
            Transformation t = spawned.get(i).transformation;
            float lift = textCentre(t, i == 1 ? 1 : 2).y;
            assertTrue(lift > 0 && lift < 0.01, "face text floats just above the body, was " + lift);
            assertUp(t);
        }
    }

    @Test
    void cornerIndexOfBottomRightIsTurnedAround() {
        renderer("").spawn(loc, new Card("♥", "Q"), true, 2, d -> { });
        Vector3f readUpTopLeft = apply(spawned.get(2).transformation, new Vector3f(0, 1, 0))
                .sub(apply(spawned.get(2).transformation, new Vector3f()));
        Vector3f readUpBottomRight = apply(spawned.get(3).transformation, new Vector3f(0, 1, 0))
                .sub(apply(spawned.get(3).transformation, new Vector3f()));
        assertEquals(-1.0, readUpTopLeft.normalize().dot(readUpBottomRight.normalize()), EPS);
    }

    @Test
    void cardsLieRightOnTheFelt() {
        assertTrue(renderer("").feltClearance() > 0 && renderer("").feltClearance() < 0.01);
    }

    @Test
    void spacingKeepsAGapBetweenWideCards() {
        assertEquals(0.30, renderer("").cardSpacing(), EPS, "default width keeps the old spacing");
        assertEquals(0.52, renderer("display: {card: {vanilla: {width: 0.5}}}").cardSpacing(), EPS);
    }

    @Test
    void rotationOffsetIsSubtractedFromTheSpreadAngle() {
        TextCardRenderer r = renderer("display: {card: {vanilla: {rotation-offset: 30}}}");
        assertEquals(Math.toRadians(225 - 30), r.spreadAngle(false, 0), 1e-6);
        assertEquals(Math.toRadians(-30), r.spreadAngle(true, 2), 1e-6);
    }
}
